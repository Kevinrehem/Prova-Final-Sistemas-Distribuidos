package com.sistemas_distribuidos.recuperacao.dto.create;

import lombok.Builder;

@Builder
public record ItemPedidoCreateDTO(
    Integer quantidade,
    Integer itemId) {
}
