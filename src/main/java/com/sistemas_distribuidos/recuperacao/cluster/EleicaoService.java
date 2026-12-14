package com.sistemas_distribuidos.recuperacao.cluster;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import com.sistemas_distribuidos.recuperacao.repository.PedidoRepository;
import com.sistemas_distribuidos.recuperacao.service.PedidoService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class EleicaoService {
    
    private final ClusterState clusterState;
    private final PedidoService pedidoService;
    private final PedidoRepository pedidoRepository;

    private final RestClient restClient = RestClient.builder()
        .requestFactory(new JdkClientHttpRequestFactory(
            HttpClient.newBuilder().connectTimeout(Duration.ofMillis(1200)).build()
        ))
        .build();

    @EventListener(ApplicationReadyEvent.class)
    public void aoIniciar() {
        iniciarEleicao();
    }

    @Scheduled(fixedDelay = 2000)
    public void cicloHeartbeat () {
        if (clusterState.isLider()) {
            long ultimoLog = pedidoRepository.findMaxLogSequencia();
            for (Map.Entry<Integer, String> peer: clusterState.getPeers().entrySet()) {
                if (peer.getKey() == clusterState.getNodeId()) continue;
                try {
                    restClient.post()
                        .uri(peer.getValue() + "/cluster/heartbeat?liderId=" + clusterState.getNodeId() + "&ultimoLog=" + ultimoLog)
                        .retrieve()
                        .toBodilessEntity();
                } catch (Exception ignored) {}
            }
        } else if (clusterState.getTempoDesdeUltimoHeartbeat() > 5000) {
            log.warn("[EleicaoService]: Timeout do lider ({}ms sem heartbeat). Iniciando nova eleição com método bully", 
                clusterState.getTempoDesdeUltimoHeartbeat()
            );
            iniciarEleicao();
        }
    }
 
    public void iniciarEleicao() {
        if (!clusterState.iniciarFlagEleicao()) {
            return;
        }

        try {
            int meuId = clusterState.getNodeId();
            boolean nodeMaiorRespondeu = false;

            for (Map.Entry<Integer, String> peer: clusterState.getPeers().entrySet()) {
                if(peer.getKey() > meuId) {
                    try {
                        restClient.post()
                            .uri(peer.getValue() + "/cluster/eleicao")
                            .retrieve()
                            .toBodilessEntity();
                        nodeMaiorRespondeu = true;
                        log.info("[EleicaoService]: Nó {} respondeu OK à eleição. Aguardando coordenador... ", peer.getKey());
                    } catch (Exception e) {
                        log.debug("[EleicaoService]: Nó {} (maior) não respondeu.", peer.getKey());
                    }
                }
            }

            if (!nodeMaiorRespondeu) {
                assumirLideranca();
            }

        } finally {
            clusterState.finalizarFlagEleicao();
        }


    }

    public void assumirLideranca() {
        int meuId = clusterState.getNodeId();
        clusterState.definirLider(meuId);
        pedidoService.sincronizarContadoresBanco();
        log.info("[EleicaoService]: *** NODE {} ASSUMIU LIDERANÇA ***", meuId);

        for (Map.Entry<Integer, String> peer: clusterState.getPeers().entrySet()) {
            if (peer.getKey() == meuId) continue;
            try {
                restClient.post()
                    .uri(peer.getValue() + "/cluster/coordenador?liderId=" + meuId)
                    .retrieve()
                    .toBodilessEntity();
            } catch (Exception ignored) {

            }
        }
    }

}
