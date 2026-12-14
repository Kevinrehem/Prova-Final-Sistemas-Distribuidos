package com.sistemas_distribuidos.recuperacao.controller;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.sistemas_distribuidos.recuperacao.dto.create.PedidoCreateDTO;
import com.sistemas_distribuidos.recuperacao.dto.read.ClienteReadDTO;
import com.sistemas_distribuidos.recuperacao.dto.read.ItemReadDTO;
import com.sistemas_distribuidos.recuperacao.dto.read.PedidoReadDTO;
import com.sistemas_distribuidos.recuperacao.dto.update.PedidoUpdateDTO;
import com.sistemas_distribuidos.recuperacao.model.Cliente;
import com.sistemas_distribuidos.recuperacao.model.Item;
import com.sistemas_distribuidos.recuperacao.repository.ClienteRepository;
import com.sistemas_distribuidos.recuperacao.repository.ItemRepository;
import com.sistemas_distribuidos.recuperacao.service.PedidoService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class PedidoController {
    
    private final PedidoService pedidoService;
    private final ClienteRepository clienteRepository;
    private final ItemRepository itemRepository;

    @PostMapping("/pedidos")
    @Operation(summary = "Cria um novo pedido e dá baixa no estoque")
    public ResponseEntity<PedidoReadDTO> criarPedido(@Valid @RequestBody PedidoCreateDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pedidoService.criarPedido(request));
    }

    @GetMapping("/pedidos")
    @Operation(summary = "Devolve todos os pedidos ativos (não deletados)")
    public ResponseEntity<List<PedidoReadDTO>> listarPedidos() {
        return ResponseEntity.ok(pedidoService.listarAtivos());
    }

    @GetMapping("/pedidos/{id}")
    @Operation(summary = "Busca pedido ativo por id")
    public ResponseEntity<PedidoReadDTO> buscarPedido(@PathVariable Integer pedidoId) {
        return ResponseEntity.ok(pedidoService.buscarPorId(pedidoId));
    }

    @PatchMapping("/pedidos/{id}")
    @Operation(summary = "Atualiza cliente ou itens de um pedido")
    public ResponseEntity<PedidoReadDTO> atualizarPedido(
        @PathVariable Integer pedidoId, 
        @Valid @RequestBody PedidoUpdateDTO request
    ) {
        return ResponseEntity.ok(pedidoService.alterarPedido(pedidoId, request));
    }

    @PatchMapping("/pedidos/{id}/entregar")
    @Operation(summary = "Marca o pedido como entregue")
    public ResponseEntity<PedidoReadDTO> marcarEntregue(@PathVariable Integer pedidoId) {
        return ResponseEntity.ok(pedidoService.acusarEntregaPedido(pedidoId));
    }

    @DeleteMapping("/pedidos/{id}")
    @Operation(summary = "Cancela o pedido através de soft delete e estorna estoque")
    public ResponseEntity<Void> deletarPedido(@PathVariable Integer pedidoId) {
        pedidoService.deletarPedido(pedidoId);
        return ResponseEntity.noContent().build();
    }

    // Auxiliares (consultas de cliente e itens)
    @GetMapping("/clientes")
    @Operation(summary = "Retorna lista de clientes pré-cadastrados para fins de demonstração")
    public ResponseEntity<List<ClienteReadDTO>> listarClientes() {
        List<Cliente> clientes = clienteRepository.findAll();
        List<ClienteReadDTO> response = new ArrayList<>();
        if (!clientes.isEmpty() && clientes != null){
            for (Cliente cliente: clientes) {
                response.add(ClienteReadDTO.fromEntity(cliente));
            }
        }
        return ResponseEntity.ok(response);
    }

    @GetMapping("/itens")
    @Operation(summary = "Retorna lista de itens pré-cadastrados para fins de demonstração")
    public ResponseEntity<List<ItemReadDTO>> listarItens() {
        List<Item> itens = itemRepository.findAll();
        List<ItemReadDTO> response = new ArrayList<>();
        if (!itens.isEmpty() && itens != null){
            for (Item item: itens) {
                response.add(ItemReadDTO.fromEntity(item));
            }
        }
        return ResponseEntity.ok(response);
    }

}
