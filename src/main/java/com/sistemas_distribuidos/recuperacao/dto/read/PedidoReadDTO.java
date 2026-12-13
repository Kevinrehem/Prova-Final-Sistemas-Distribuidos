package com.sistemas_distribuidos.recuperacao.dto.read;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.sistemas_distribuidos.recuperacao.model.Cliente;
import com.sistemas_distribuidos.recuperacao.model.ItemPedido;
import com.sistemas_distribuidos.recuperacao.model.Pedido;

import lombok.Builder;

@Builder
public record PedidoReadDTO(
    Integer id,
    ClienteReadDTO cliente,
    List<ItemPedidoReadDTO> itensPedido,
    Boolean ativo,
    Boolean entregue,
    LocalDateTime createdAt,
    LocalDateTime updatedAt,
    Long logSequencia,
    Long versao
) {
    public static PedidoReadDTO fromEntity(Pedido pedido){
        List<ItemPedidoReadDTO> converted = new ArrayList<>();
        for(ItemPedido itemPedido: pedido.getItensPedido()){
            converted.add(ItemPedidoReadDTO.fromEntity(itemPedido));
        }

        PedidoReadDTO result = PedidoReadDTO.builder()
        .id(pedido.getId())
        .cliente(ClienteReadDTO.fromEntity(pedido.getCliente()))
        .itensPedido(converted)
        .ativo(pedido.getAtivo())
        .entregue(pedido.getEntregue())
        .createdAt(pedido.getCreatedAt())
        .updatedAt(pedido.getUpdatedAt())
        .logSequencia(pedido.getLogSequencia())
        .versao(pedido.getVersao())
        .build();

        return result;
    }
}
