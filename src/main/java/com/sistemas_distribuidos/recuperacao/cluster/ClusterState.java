package com.sistemas_distribuidos.recuperacao.cluster;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
public class ClusterState {

    @Value("${cluster.node-id:1}")
    @Getter
    private int nodeId;

    @Value("${cluster.peers:1=http://localhost:8080}")
    private String peersBruto;

    private final Map<Integer, String> peers = new TreeMap<>();
    private final AtomicInteger liderAtualId = new AtomicInteger(-1);
    private final AtomicLong ultimoHeartbeatRecebido = new AtomicLong(System.currentTimeMillis());
    private final AtomicBoolean eleicaoEmAndamento = new AtomicBoolean(false);
    private final AtomicBoolean sincronizando = new AtomicBoolean(false);

    @PostConstruct
    public void init() {
        for (String entrada : peersBruto.split(",")) {
            String[] partes = entrada.trim().split("=");
            if (partes.length == 2) {
                peers.put(Integer.parseInt(partes[0].trim()), partes[1].trim());
            }
        }
        log.info("[ClusterState] Node {} inicializado com peers {}", nodeId, peers);
    }

    public Map<Integer, String> getPeers() {
        return Collections.unmodifiableMap(peers);
    }

    public int getLiderAtualId() {
        return liderAtualId.get();
    }

    public void definirLider(int novoLiderId) {
        int anterior = liderAtualId.getAndSet(novoLiderId);
        ultimoHeartbeatRecebido.set(System.currentTimeMillis());
        if (anterior != novoLiderId) {
            log.info("[ClusterState]: Novo lider definido - Node {} (meu nodeId={})", novoLiderId, nodeId);
        }

    }

    public boolean isLider() {
        return liderAtualId.get() == nodeId;
    }

    public String getUrlLider() {
        return peers.get(liderAtualId.get());
    }

    public void beatTheHeart(int liderId) {
        if (liderId >= liderAtualId.get() || liderAtualId.get() == -1) {
            definirLider(liderId);
        }
        ultimoHeartbeatRecebido.set(System.currentTimeMillis());
        log.info("\n\n[ClusterState]: **** HEARTBEAT (Lider: {}) ****\n\n", liderAtualId.get());
    }

    public long getTempoDesdeUltimoHeartbeat() {
        return System.currentTimeMillis() - ultimoHeartbeatRecebido.get();
    }

    public boolean iniciarFlagEleicao() {
        return eleicaoEmAndamento.compareAndSet(false, true);
    }

    public void finalizarFlagEleicao() {
        eleicaoEmAndamento.set(false);
    }

    public boolean iniciarSincronizacao() {
        return sincronizando.compareAndSet(false, true);
    }

    public void finalizarSincronizacao() {
        sincronizando.set(false);
    }

}
