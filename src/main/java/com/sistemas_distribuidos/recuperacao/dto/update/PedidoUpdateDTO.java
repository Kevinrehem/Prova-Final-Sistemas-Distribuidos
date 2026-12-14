package com.sistemas_distribuidos.recuperacao.dto.update;

import java.util.List;

import com.sistemas_distribuidos.recuperacao.dto.create.ItemPedidoCreateDTO;
import com.sistemas_distribuidos.recuperacao.model.ItemPedido;

public record PedidoUpdateDTO(
    Integer clienteId,
    List<ItemPedidoCreateDTO> itensPedido
) {}
