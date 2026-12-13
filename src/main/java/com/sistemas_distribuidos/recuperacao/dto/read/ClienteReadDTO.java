package com.sistemas_distribuidos.recuperacao.dto.read;

import com.sistemas_distribuidos.recuperacao.model.Cliente;

import lombok.Builder;

@Builder
public record ClienteReadDTO(
    Integer id,
    String nome,
    String telefone,
    String endereco
) {
    public static ClienteReadDTO fromEntity(Cliente cliente){
        ClienteReadDTO result = ClienteReadDTO.builder()
        .id(cliente.getId())
        .nome(cliente.getNome())
        .telefone(cliente.getTelefone())
        .endereco(cliente.getEndereco())
        .build();
        return  result;
    }
}
