package com.sistemas_distribuidos.recuperacao.cluster;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.sistemas_distribuidos.recuperacao.model.Pedido;
import com.sistemas_distribuidos.recuperacao.repository.PedidoRepository;
import com.sistemas_distribuidos.recuperacao.service.PedidoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/cluster")
@RequiredArgsConstructor
@Tag(name = "Cluster", description = "Endpoints internos de eleicao heartbeat e ressincronização (comunicação entre servidores)")
public class ClusterController {

    private final ClusterState clusterState;
    private final EleicaoService eleicaoService;
    private final MqttReplicacaoService mqttReplicacaoService;
    private final PedidoService pedidoService;
    private final PedidoRepository pedidoRepository;

    @GetMapping("/status")
    @Operation(summary = "Exibe o papel atual do Node (lider/Seguidor) e seu último log")
    public ResponseEntity<?> status() {
        return ResponseEntity.ok(Map.of(
                "nodeId", clusterState.getNodeId(),
                "papel", clusterState.isLider() ? "LIDER" : "SEGUIDOR",
                "liderAtualId", clusterState.getLiderAtualId(),
                "ultimoLogSequencia", pedidoRepository.findMaxLogSequencia()));
    }

    @PostMapping("/eleicao")
    public ResponseEntity<Void> iniciarEleicao() {
        new Thread(eleicaoService::iniciarEleicao).start();
        return ResponseEntity.ok().build();
    }

    @PostMapping("/coordenador")
    public ResponseEntity<Void> receberCoordenador(@RequestParam("liderId") int liderId) {
        clusterState.definirLider(liderId);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/heartbeat")
    public ResponseEntity<Void> beatTheHeart(@RequestParam("liderId") int liderId,
            @RequestParam("ultimoLog") long ultimoLog) {
        clusterState.beatTheHeart(liderId);
        if (pedidoRepository.findMaxLogSequencia() < ultimoLog) {
            mqttReplicacaoService.sincronizarComLider(ultimoLog);
        }
        return ResponseEntity.ok().build();
    }

    @GetMapping("/sync")
    public ResponseEntity<List<Pedido>> buscarDelta(@RequestParam("desde") long desde) {
        return ResponseEntity.ok(pedidoService.buscarDeltaDesde(desde));
    }
}
