package com.sistemas_distribuidos.recuperacao.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.sistemas_distribuidos.recuperacao.cluster.MqttReplicacaoService;
import com.sistemas_distribuidos.recuperacao.dto.create.ItemPedidoCreateDTO;
import com.sistemas_distribuidos.recuperacao.dto.create.PedidoCreateDTO;
import com.sistemas_distribuidos.recuperacao.dto.read.PedidoReadDTO;
import com.sistemas_distribuidos.recuperacao.dto.update.PedidoUpdateDTO;
import com.sistemas_distribuidos.recuperacao.model.Cliente;
import com.sistemas_distribuidos.recuperacao.model.Item;
import com.sistemas_distribuidos.recuperacao.model.ItemPedido;
import com.sistemas_distribuidos.recuperacao.model.Pedido;
import com.sistemas_distribuidos.recuperacao.repository.ClienteRepository;
import com.sistemas_distribuidos.recuperacao.repository.ItemRepository;
import com.sistemas_distribuidos.recuperacao.repository.PedidoRepository;

import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class PedidoService {

    private final PedidoRepository pedidoRepository;
    private final ItemRepository itemRepository;
    private final ClienteRepository clienteRepository;
    private final MqttReplicacaoService mqttReplicacaoService;

    private final AtomicInteger geradorIdPedido = new AtomicInteger(0);
    private final AtomicLong geradorLogSequencia = new AtomicLong(0);

    public PedidoService(
            PedidoRepository pedidoRepository,
            ItemRepository itemRepository,
            ClienteRepository clienteRepository,
            @Lazy MqttReplicacaoService mqttReplicacaoService) {
        this.pedidoRepository = pedidoRepository;
        this.itemRepository = itemRepository;
        this.clienteRepository = clienteRepository;
        this.mqttReplicacaoService = mqttReplicacaoService;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void inicializaContadores() {
        sincronizarContadoresBanco();
    }

    public void sincronizarContadoresBanco() {
        try {
            int maxId = pedidoRepository.findMaxId();
            long maxLog = pedidoRepository.findMaxLogSequencia();
            geradorIdPedido.set(maxId);
            geradorLogSequencia.set(maxLog);
            log.info("[PedidoService] Contadores inicializados -> maxId={}, maxLog={}", maxId, maxLog);
        } catch (Exception e) {
            log.warn("[PedidoService] Tabela pedidos ainda não populada, iniciando contadores em 0.");
        }
    }

    // CREATE
    @Transactional
    public synchronized PedidoReadDTO criarPedido(PedidoCreateDTO request) {
        Cliente cliente = clienteRepository.findById(request.clienteId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Cliente id " + request.clienteId() + " não encontrado"));

        Pedido pedido = Pedido.builder()
                .id(geradorIdPedido.incrementAndGet())
                .cliente(cliente)
                .ativo(true)
                .entregue(false)
                .createdAt(LocalDateTime.now())
                .logSequencia(geradorLogSequencia.incrementAndGet())
                .itensPedido(new ArrayList<>())
                .build();

        vincularItensEBaixarEstoque(pedido, request.itensPedido());

        Pedido salvo = pedidoRepository.save(pedido);
        mqttReplicacaoService.publicarReplicacao(salvo);

        return PedidoReadDTO.fromEntity(salvo);

    }

    // READ
    public List<PedidoReadDTO> listarAtivos() {
        List<Pedido> resultadoBusca = pedidoRepository.findByAtivoTrue();
        List<PedidoReadDTO> buscaConvertida = new ArrayList<>();
        for (Pedido pedido : resultadoBusca) {
            buscaConvertida.add(PedidoReadDTO.fromEntity(pedido));
        }
        return buscaConvertida;
    }

    public PedidoReadDTO buscarPorId(Integer id) {
        return PedidoReadDTO.fromEntity(pedidoRepository.findByIdAndAtivoTrue(id)
                .orElseThrow(
                        () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido " + id + " não encontrado")));
    }

    // UPDATE
    @Transactional
    public synchronized PedidoReadDTO alterarPedido(Integer pedidoId, PedidoUpdateDTO request) {
        Pedido pedido = pedidoRepository.findByIdAndAtivoTrue(pedidoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Pedido com id " + pedidoId + " não foi encontrado"));

        if (request.clienteId() != null) {
            Cliente cliente = clienteRepository.findById(request.clienteId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                            "Cliente de id " + request.clienteId() + " não foi encontrado"));

            pedido.setCliente(cliente);
        }

        if (request.itensPedido() != null && !request.itensPedido().isEmpty()) {
            devolverEstoque(pedido);
            pedido.getItensPedido().clear();
            vincularItensEBaixarEstoque(pedido, request.itensPedido());
        }

        pedido.setUpdatedAt(LocalDateTime.now());
        pedido.setLogSequencia(geradorLogSequencia.incrementAndGet());

        Pedido atualizado = pedidoRepository.save(pedido);
        mqttReplicacaoService.publicarReplicacao(atualizado);

        return PedidoReadDTO.fromEntity(atualizado);

    }

    @Transactional
    public synchronized PedidoReadDTO acusarEntregaPedido(Integer pedidoId) {
        Pedido pedido = pedidoRepository.findByIdAndAtivoTrue(pedidoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Pedido com id " + pedidoId + " não foi encontrado"));

        pedido.setEntregue(true);
        pedido.setUpdatedAt(LocalDateTime.now());
        pedido.setLogSequencia(geradorLogSequencia.incrementAndGet());
        Pedido entregue = pedidoRepository.save(pedido);
        mqttReplicacaoService.publicarReplicacao(entregue);

        return PedidoReadDTO.fromEntity(entregue);
    }

    // SOFT DELETE (Decisão tomada para manter consistência entre bancos)
    @Transactional
    public synchronized void deletarPedido(Integer pedidoId) {
        Pedido pedido = pedidoRepository.findByIdAndAtivoTrue(pedidoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Pedido com id " + pedidoId + " não foi encontrado"));

        devolverEstoque(pedido);

        pedido.setAtivo(false);
        pedido.setUpdatedAt(LocalDateTime.now());
        pedido.setLogSequencia(geradorLogSequencia.incrementAndGet());

        Pedido deletado = pedidoRepository.save(pedido);
        mqttReplicacaoService.publicarReplicacao(deletado);

    }

    // Método que seguidores vão usar para processar mensagem de replicação vinda do
    // lider
    @Transactional
    public synchronized void aplicarReplicacao(Pedido pedidoRecebido) {
        // Busca o registro local no banco do seguidor (se já existir)
        Pedido pedidoLocal = pedidoRepository.findById(pedidoRecebido.getId()).orElse(null);

        // Se o pedido já existia e estava ativo, devolve o estoque antigo localmente
        if (pedidoLocal != null && pedidoLocal.getAtivo()) {
            devolverEstoque(pedidoLocal);
        }

        Pedido alvo;
        if (pedidoLocal != null) {
            pedidoLocal.setCliente(pedidoRecebido.getCliente());
            pedidoLocal.setAtivo(pedidoRecebido.getAtivo());
            pedidoLocal.setEntregue(pedidoRecebido.getEntregue());
            pedidoLocal.setCreatedAt(pedidoRecebido.getCreatedAt());
            pedidoLocal.setUpdatedAt(pedidoRecebido.getUpdatedAt());
            pedidoLocal.setLogSequencia(pedidoRecebido.getLogSequencia());
            pedidoLocal.getItensPedido().clear();
            alvo = pedidoLocal;
        } else {
            // Pedido novo neste Node: zera a versão para o Hibernate inserir limpo (versão
            // 0)
            pedidoRecebido.setVersao(null);
            alvo = pedidoRecebido;
        }

        // Vincula os itens usando as entidades gerenciadas locais
        if (pedidoRecebido.getItensPedido() != null) {
            List<ItemPedido> novosItens = new ArrayList<>();
            for (ItemPedido ip : pedidoRecebido.getItensPedido()) {
                Item itemLocal = itemRepository.findById(ip.getItem().getId())
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND, "Item não encontrado na replicação: " + ip.getItem().getId()));

                // Se o pedido replicado está ativo, baixa o estoque na instância local
                if (Boolean.TRUE.equals(pedidoRecebido.getAtivo())) {
                    itemLocal.setEstoque(itemLocal.getEstoque() - ip.getQuantidade());
                    itemRepository.save(itemLocal);
                }

                novosItens.add(ItemPedido.builder()
                        .pedido(alvo)
                        .item(itemLocal)
                        .quantidade(ip.getQuantidade())
                        .build());
            }

            if (pedidoLocal != null) {
                pedidoLocal.getItensPedido().addAll(novosItens);
            } else {
                alvo.setItensPedido(novosItens);
            }
        }

        // Salva o pedido replicado e atualiza os contadores locais caso este Node vire
        // lider no futuro
        pedidoRepository.save(alvo);
        sincronizarContadoresBanco();
    }

    // Usado para recuperação de Node offline (pede o delta ao lider)
    public List<Pedido> buscarDeltaDesde(Long ultimoLogConhecido) {
        return pedidoRepository.findByLogSequenciaGreaterThanOrderByLogSequenciaAsc(ultimoLogConhecido);
    }

    // PRIVATE
    private void vincularItensEBaixarEstoque(Pedido pedido, List<ItemPedidoCreateDTO> itens) {

        for (ItemPedidoCreateDTO itemDTO : itens) {

            Item item = itemRepository.findById(itemDTO.itemId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                            "Item com id " + itemDTO.itemId() + " não foi encontrado"));

            if (item.getEstoque() < itemDTO.quantidade()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Estoque insuficiente para item com id " + itemDTO.itemId());
            }

            item.setEstoque(item.getEstoque() - itemDTO.quantidade());
            itemRepository.save(item);

            ItemPedido itemPedido = ItemPedido.builder()
                    .pedido(pedido)
                    .item(item)
                    .quantidade(itemDTO.quantidade())
                    .build();

            pedido.getItensPedido().add(itemPedido);

        }

    }

    // Devolve estoque quando update altera itens do pedido, a fim de manter
    // consistência
    private void devolverEstoque(Pedido pedido) {
        for (ItemPedido itemPedido : pedido.getItensPedido()) {
            Item item = itemRepository.findById(itemPedido.getItem().getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                            "Item com id " + itemPedido.getItem().getId() + " não foi encontrado"));

            if (item != null) {
                item.setEstoque(item.getEstoque() + itemPedido.getQuantidade());
                itemRepository.save(item);
            }
        }
    }

}
