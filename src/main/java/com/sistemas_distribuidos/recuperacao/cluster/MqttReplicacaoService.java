package com.sistemas_distribuidos.recuperacao.cluster;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.eclipse.paho.client.mqttv3.IMqttDeliveryToken;
import org.eclipse.paho.client.mqttv3.MqttCallbackExtended;
import org.eclipse.paho.client.mqttv3.MqttClient;
import org.eclipse.paho.client.mqttv3.MqttConnectOptions;
import org.eclipse.paho.client.mqttv3.MqttException;
import org.eclipse.paho.client.mqttv3.MqttMessage;
import org.eclipse.paho.client.mqttv3.persist.MemoryPersistence;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import com.sistemas_distribuidos.recuperacao.model.Pedido;
import com.sistemas_distribuidos.recuperacao.repository.PedidoRepository;
import com.sistemas_distribuidos.recuperacao.service.PedidoService;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Service
@RequiredArgsConstructor
public class MqttReplicacaoService {

    private static final String TOPICO_REPLICACAO = "pedidos/replicacao";

    @Value("${mqtt.broker-url:tcp://localhost:1883}")
    private String brokerUrl;

    private final ClusterState clusterState;
    private final PedidoService pedidoService;
    private final PedidoRepository pedidoRepository;
    private final ObjectMapper objectMapper;

    private final RestClient restClient = RestClient.create();
    private MqttClient mqttClient;

    @PostConstruct
    public void conectar() {
        try {
            String clientId = "pedido-node-" + clusterState.getNodeId();
            mqttClient = new MqttClient(brokerUrl, clientId, new MemoryPersistence());

            MqttConnectOptions options = new MqttConnectOptions();
            options.setAutomaticReconnect(true);
            options.setCleanSession(true);
            options.setConnectionTimeout(5);

            mqttClient.setCallback(new MqttCallbackExtended() {
                @Override
                public void connectComplete(boolean reconnect, String serverURI) {
                    log.info("[MQTT]: Node {} conectado ao broker {} (reconnect={})",
                            clusterState.getNodeId(), serverURI, reconnect);
                    inscreverTopico();
                }

                @Override
                public void connectionLost(Throwable cause) {
                    log.warn("[MQTT]: conexão perdida no node {}: {}",
                            clusterState.getNodeId(), cause.getMessage());
                }

                @Override
                public void messageArrived(String topic, MqttMessage message) {
                    processarMensagemRecebida(new String(message.getPayload(), StandardCharsets.UTF_8));
                }

                @Override
                public void deliveryComplete(IMqttDeliveryToken token) {
                }
            });

            mqttClient.connect(options);

        } catch (Exception e) {
            log.error("[MQTT]: Erro ao conectar ao broker {}: {}",
                    brokerUrl, e.getMessage());
        }
    }

    private void inscreverTopico() {
        try {
            mqttClient.subscribe(TOPICO_REPLICACAO, 1);
            log.info("[MQTT]: inscrito no topico {}", TOPICO_REPLICACAO);
        } catch (MqttException e) {
            log.error("[MQTT]: Falha ao inscrever no topico: {}", e.getMessage());
        }
    }

    public void publicarReplicacao(Pedido pedido) {
        if (!clusterState.isLider())
            return;
        try {

            String json = objectMapper.writeValueAsString(pedido);
            MqttMessage msg = new MqttMessage(json.getBytes(StandardCharsets.UTF_8));

            msg.setQos(1);
            mqttClient.publish(TOPICO_REPLICACAO, msg);
            log.info("[MQTT]: lider {} replicou Pedido id={} (logSequencia={})",
                    clusterState.getNodeId(), pedido.getId(), pedido.getLogSequencia());

        } catch (Exception e) {
            log.error("[MQTT]: Erro ao publicar replicação: {}", e.getMessage());
        }
    }

    private synchronized void processarMensagemRecebida(String payloadJson) {
        if (clusterState.isLider())
            return;

        try {

            Pedido pedidoRecebido = objectMapper.readValue(payloadJson, Pedido.class);
            long meuUltimoLog = pedidoRepository.findMaxLogSequencia();

            if (pedidoRecebido.getLogSequencia() > meuUltimoLog + 1) {
                log.warn("[Sync]: Lacuna detectada (local={}, recebido={}). Puxando delta do lider...",
                        meuUltimoLog, pedidoRecebido.getLogSequencia());
                sincronizarComLider(pedidoRecebido.getLogSequencia());
                return;
            }

            if (pedidoRecebido.getLogSequencia() > meuUltimoLog) {
                pedidoService.aplicarReplicacao(pedidoRecebido);
                log.info("[MQTT]: Seguidor {} aplicou pedido id={} (logSequencia={})",
                        clusterState.getNodeId(), pedidoRecebido.getId(), pedidoRecebido.getLogSequencia());
            }

        } catch (Exception e) {
            log.error("[MQTT]: Erro ao processar replicação no seguidor: {}", e.getMessage(), e);
        }
    }

    public void sincronizarComLider(long logAlvoLider) {
        if (clusterState.isLider())
            return;
        long meuUltimoLog = pedidoRepository.findMaxLogSequencia();
        if (meuUltimoLog >= logAlvoLider)
            return;

        String urlLider = clusterState.getUrlLider();
        if (urlLider == null || !clusterState.iniciarSincronizacao())
            return;

        try {
            log.info("[Sync] Node {} sincronizando delta desde log {} até {} com lider {}",
                    clusterState.getNodeId(), meuUltimoLog, logAlvoLider, urlLider);

            List<Pedido> pendentes = restClient.get()
                    .uri(urlLider + "/cluster/sync?desde=" + meuUltimoLog)
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<Pedido>>() {
                    });

            if (pendentes != null) {
                for (Pedido p : pendentes) {
                    pedidoService.aplicarReplicacao(p);
                }
                log.info("[Sync]: Node {} sincronizou {} operações com sucesso!",
                        clusterState.getNodeId(), pendentes.size());
            }

        } catch (Exception e) {
            log.error("[Sync]: Falha na sincronização com o lider {}: {}",
                    urlLider, e.getMessage());
        } finally {
            clusterState.finalizarSincronizacao();
        }
    }

    public void sincronizarComPeersAntesDeLiderar() {
        long meuUltimoLog = pedidoRepository.findMaxLogSequencia();

        for (java.util.Map.Entry<Integer, String> peer : clusterState.getPeers().entrySet()) {
            if (peer.getKey() == clusterState.getNodeId())
                continue;
            try {
                @SuppressWarnings("unchecked")
                java.util.Map<String, Object> status = restClient.get()
                        .uri(peer.getValue() + "/cluster/status")
                        .retrieve()
                        .body(java.util.Map.class);

                if (status != null && status.get("ultimoLogSequencia") != null) {
                    long logPeer = ((Number) status.get("ultimoLogSequencia")).longValue();
                    if (logPeer > meuUltimoLog) {
                        log.info(
                                "[Sync] Nó {} encontrou peer {} mais atualizado (local={}, peer={}). Sincronizando antes de assumir liderança...",
                                clusterState.getNodeId(), peer.getKey(), meuUltimoLog, logPeer);

                        List<Pedido> pendentes = restClient.get()
                                .uri(peer.getValue() + "/cluster/sync?desde=" + meuUltimoLog)
                                .retrieve()
                                .body(new ParameterizedTypeReference<List<Pedido>>() {
                                });

                        if (pendentes != null) {
                            for (Pedido p : pendentes) {
                                pedidoService.aplicarReplicacao(p);
                            }
                            meuUltimoLog = pedidoRepository.findMaxLogSequencia();
                            log.info("[Sync] Nó {} sincronizou {} operações com o peer {}!",
                                    clusterState.getNodeId(), pendentes.size(), peer.getKey());
                        }
                    }
                }
            } catch (Exception e) {
                log.debug("[Sync] Peer {} indisponível durante pré-sincronização.", peer.getKey());
            }
        }
    }

    @PreDestroy
    public void desconectar() {
        try {
            if (mqttClient != null && mqttClient.isConnected()) {
                mqttClient.disconnect();
            }
        } catch (Exception ignored) {
        }
    }

}
