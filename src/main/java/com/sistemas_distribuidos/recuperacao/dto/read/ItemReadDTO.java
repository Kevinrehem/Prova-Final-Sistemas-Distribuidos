package com.sistemas_distribuidos.recuperacao.dto.read;

import lombok.Builder;

@Builder
public record ItemReadDTO(
    Integer id,
    String nome,
    Integer estoque,
    Double valor,
    Long versao
) {}
