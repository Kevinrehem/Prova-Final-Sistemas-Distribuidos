package com.sistemas_distribuidos.recuperacao.dto.read;

import java.time.LocalDateTime;
import java.util.List;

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
}
