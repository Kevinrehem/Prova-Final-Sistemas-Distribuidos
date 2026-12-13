package com.sistemas_distribuidos.recuperacao.dto.read;

import com.sistemas_distribuidos.recuperacao.model.ItemPedido;

import lombok.Builder;

@Builder
public record ItemPedidoReadDTO(
    Integer quantidade,
    ItemReadDTO item
) {
    public static ItemPedidoReadDTO fromEntity(ItemPedido itemPedido){
        ItemPedidoReadDTO result = ItemPedidoReadDTO.builder()
        .quantidade(itemPedido.getQuantidade())
        .item(ItemReadDTO.fromEntity(itemPedido.getItem()))
        .build();
        return result;
    }
}
