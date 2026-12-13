package com.sistemas_distribuidos.recuperacao.dto.read;

import com.sistemas_distribuidos.recuperacao.model.Item;

import lombok.Builder;

@Builder
public record ItemReadDTO(
    Integer id,
    String nome,
    Integer estoque,
    Double valor,
    Long versao
) {
    public static ItemReadDTO fromEntity(Item item){
        ItemReadDTO result = ItemReadDTO.builder()
        .id(item.getId())
        .nome(item.getNome())
        .valor(item.getValor())
        .estoque(item.getEstoque())
        .versao(item.getVersao())
        .build();
        return result;
    }
}
