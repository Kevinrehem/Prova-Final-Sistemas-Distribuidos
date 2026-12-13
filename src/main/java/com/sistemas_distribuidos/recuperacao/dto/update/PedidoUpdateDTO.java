package com.sistemas_distribuidos.recuperacao.dto.update;

import java.util.List;

import com.sistemas_distribuidos.recuperacao.model.ItemPedido;

public record PedidoUpdateDTO(
    Integer pedidoId,
    Integer clienteId,
    List<ItemPedido> itensPedido
) {}
