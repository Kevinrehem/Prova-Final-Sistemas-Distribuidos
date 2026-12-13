package com.sistemas_distribuidos.recuperacao.dto.read;

import lombok.Builder;

@Builder
public record ClienteReadDTO(
    Integer id,
    String nome,
    String telefone,
    String endereco
) {}
