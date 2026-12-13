package com.sistemas_distribuidos.recuperacao.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.sistemas_distribuidos.recuperacao.dto.create.ItemPedidoCreateDTO;
import com.sistemas_distribuidos.recuperacao.dto.create.PedidoCreateDTO;
import com.sistemas_distribuidos.recuperacao.dto.read.PedidoReadDTO;
import com.sistemas_distribuidos.recuperacao.model.Cliente;
import com.sistemas_distribuidos.recuperacao.model.Item;
import com.sistemas_distribuidos.recuperacao.model.ItemPedido;
import com.sistemas_distribuidos.recuperacao.model.Pedido;
import com.sistemas_distribuidos.recuperacao.repository.ClienteRepository;
import com.sistemas_distribuidos.recuperacao.repository.ItemRepository;
import com.sistemas_distribuidos.recuperacao.repository.PedidoRepository;

import jakarta.annotation.PostConstruct;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
public class PedidoService {
    
    private final PedidoRepository pedidoRepository;
    private final ItemRepository itemRepository;
    private final ClienteRepository clienteRepository;

    private final AtomicInteger geradorIdPedido = new AtomicInteger(0);
    private final AtomicLong geradorLogSequencia = new AtomicLong(0);

    @PostConstruct
    public void inicializaContadores() {
        sincronizarContadoresBanco();
    }    

    public void sincronizarContadoresBanco() {
        int maxId = pedidoRepository.findMaxId();
        long maxLog = pedidoRepository.findMaxLogSequencia();
        geradorIdPedido.set(maxId);
        geradorLogSequencia.set(maxLog);
        log.info("[PedidoService] Contadores inicializados -> maxId={}, maxLog={}", maxId, maxLog);
    }

    
    // CREATE
    @Transactional
    public PedidoReadDTO criarPedido(PedidoCreateDTO request){
        Cliente cliente = clienteRepository.findById(request.clienteId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cliente id " + request.clienteId() + " não encontrado"));
        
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

        return PedidoReadDTO.fromEntity(salvo);

    }


    // READ
    public List<PedidoReadDTO> listarAtivos() {
        List<Pedido> resultadoBusca = pedidoRepository.findByAtivoTrue();
        List<PedidoReadDTO> buscaConvertida = new ArrayList<>();
        for (Pedido pedido: resultadoBusca) {
            buscaConvertida.add(PedidoReadDTO.fromEntity(pedido));
        }
        return buscaConvertida;
    }

    public PedidoReadDTO buscarPorId(Integer id) {
        return PedidoReadDTO.fromEntity(pedidoRepository.findByIdAndAtivoTrue(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido " + id +" não encontrado"))
        );
    }

    private void vincularItensEBaixarEstoque(Pedido pedido, List<ItemPedidoCreateDTO> itens){
        
        for (ItemPedidoCreateDTO itemDTO: itens){
            
            Item item = itemRepository.findById(itemDTO.itemId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, 
                "Item com id " + itemDTO.itemId() + " não foi encontrado"));

            if(item.getEstoque() < itemDTO.quantidade()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, 
                    "Estoque insuficiente para item com id " + itemDTO.itemId())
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



}
