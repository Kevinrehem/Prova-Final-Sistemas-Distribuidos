package com.sistemas_distribuidos.recuperacao.dto.create;

import java.util.List;

import lombok.Builder;

@Builder
public record PedidoCreateDTO(
        Integer clienteId,
        List<ItemPedidoCreateDTO> itensPedido) {
}
