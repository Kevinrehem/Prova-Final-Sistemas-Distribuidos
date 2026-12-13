package com.sistemas_distribuidos.recuperacao.model;


import org.hibernate.annotations.Check;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "itens")
@Getter
@Setter
@Builder
public class Item {

    @Version
    private Long versao;

    @Id
    @Column
    private Integer id;

    @Column(nullable = false)
    @PositiveOrZero(message = "Estoque deve ser maior igual a 0")
    @Check(constraints = "estoque >= 0")
    private Integer estoque;

    @Column(nullable = false)
    @Positive(message = "Valor deve ser maior que 0")
    @Check(constraints = "valor > 0")
    private Double valor;

    @Column(nullable = false)
    private String nome;
}
