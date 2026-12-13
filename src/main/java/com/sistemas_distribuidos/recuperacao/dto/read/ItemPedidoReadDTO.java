package com.sistemas_distribuidos.recuperacao.dto.read;

public record ItemPedidoReadDTO(
    Integer quantidade,
    ItemReadDTO item
) {}
