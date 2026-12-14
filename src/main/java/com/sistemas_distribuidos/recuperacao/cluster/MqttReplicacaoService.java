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
                        clusterState.getNodeId(), serverURI, reconnect
                    );
                    inscreverTopico();
                }
                
                @Override
                public void connectionLost(Throwable cause) {
                    log.warn("[MQTT]: conexão perdida no node {}: {}",
                        clusterState.getNodeId(), cause.getMessage()
                    );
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
                brokerUrl, e.getMessage()
            );
        }
    }

    private void inscreverTopico() {
        try {
            mqttClient.subscribe(TOPICO_REPLICACAO, 1);
            log.info("[MQTT]: inscrito no tópico {}", TOPICO_REPLICACAO);
        } catch (MqttException e) {
            log.error("[MQTT]: Falha ao inscrever no tópico: {}", e.getMessage());
        }
    }

    public void publicarReplicacao(Pedido pedido) {
        if (!clusterState.isLider()) return;
        try {

            String json = objectMapper.writeValueAsString(pedido);
            MqttMessage msg = new MqttMessage(json.getBytes(StandardCharsets.UTF_8));
            
            msg.setQos(1);
            mqttClient.publish(TOPICO_REPLICACAO, msg);
            log.info("[MQTT]: Líder {} replicou Pedido id={} (logSequencia={})",
                clusterState.getNodeId(), pedido.getId(), pedido.getLogSequencia()
            );

        } catch (Exception e) {
            log.error("[MQTT]: Erro ao publicar replicação: {}", e.getMessage());
        }
    }

    private void processarMensagemRecebida(String payloadJson) {
        if (clusterState.isLider()) return;

        try {
            
            Pedido pedidoRecebido = objectMapper.readValue(payloadJson, Pedido.class);
            long meuUltimoLog = pedidoRepository.findMaxLogSequencia();

            if (pedidoRecebido.getLogSequencia() > meuUltimoLog + 1) {
                log.warn("[Sync]: Lacuna detectada (local={}, recebido={}). Puxando delta do líder...",
                    meuUltimoLog, pedidoRecebido.getLogSequencia()
                );
                sincronizarComLider(pedidoRecebido.getLogSequencia());
                return;
            }

            if(pedidoRecebido.getLogSequencia() > meuUltimoLog) {
                pedidoService.aplicarReplicacao(pedidoRecebido);
                log.info("[MQTT]: Seguidor {} aplicou pedido id={} (logSequencia={})",
                    clusterState.getNodeId(), pedidoRecebido.getId(), pedidoRecebido.getLogSequencia()
                );
            }

        } catch(Exception e) {
            log.error("[MQTT]: Erro ao processar replicação no seguidor: {}", e.getMessage(), e);
        }
    }

    public void sincronizarComLider(long logAlvoLider) {
        if(clusterState.isLider()) return;
        long meuUltimoLog = pedidoRepository.findMaxLogSequencia();
        if (meuUltimoLog >= logAlvoLider) return;

        String urlLider = clusterState.getUrlLider();
        if (urlLider == null || !clusterState.iniciarSincronizacao()) return;

        try {
            log.info("[Sync] Nó {} sincronizando delta desde log {} até {} com lider {}",
                clusterState.getNodeId(), meuUltimoLog, logAlvoLider, urlLider
            );

            List<Pedido> pendentes = restClient.get()
                .uri(urlLider + "/cluster/sync?desde=" + meuUltimoLog)
                .retrieve()
                .body(new ParameterizedTypeReference<List<Pedido>>() {});

            if (pendentes != null) {
                for (Pedido p: pendentes) {
                    pedidoService.aplicarReplicacao(p);
                }
                log.info("[Sync]: Node {} sincronizou {} operações com sucesso!",
                    clusterState.getNodeId(), pendentes.size()
                );
            }

        } catch (Exception e) {
            log.error("[Sync]: Falha na sincronização com o lider {}: {}",
                urlLider, e.getMessage()
            );
        } finally {
            clusterState.finalizarSincronizacao();
        }
    }

    @PreDestroy
    public void desconectar() {
        try {
            if (mqttClient != null && mqttClient.isConnected()) {
                mqttClient.disconnect();
            }
        } catch(Exception ignored){
        }
    }


}
