package com.sistemas_distribuidos.recuperacao.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Set;

import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

class ItemPedidoTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void todosOsAtributosDevemSerPrivate() {
        for (Field field : ItemPedido.class.getDeclaredFields()) {
            assertTrue(Modifier.isPrivate(field.getModifiers()),
                    "O atributo " + field.getName() + " de ItemPedido deve ser private");
        }
    }

    @Test
    void deveCriarEAtualizarItemPedidoValido() {
        Pedido pedido = Pedido.builder().id(1).logSequencia(1L).build();
        Item item = Item.builder().id(2).nome("Teclado").estoque(10).valor(100.0).build();

        ItemPedido itemPedido = ItemPedido.builder()
                .id(1)
                .pedido(pedido)
                .item(item)
                .quantidade(3)
                .build();

        Set<ConstraintViolation<ItemPedido>> violations = validator.validate(itemPedido);
        assertTrue(violations.isEmpty());
        assertEquals(1, itemPedido.getId());
        assertEquals(pedido, itemPedido.getPedido());
        assertEquals(item, itemPedido.getItem());
        assertEquals(3, itemPedido.getQuantidade());

        itemPedido.setQuantidade(5);
        assertEquals(5, itemPedido.getQuantidade());
    }

    @Test
    void deveRejeitarQuantidadeNaoPositiva() {
        Pedido pedido = Pedido.builder().id(1).logSequencia(1L).build();
        Item item = Item.builder().id(2).nome("Teclado").estoque(10).valor(100.0).build();

        ItemPedido itemPedido = ItemPedido.builder()
                .id(1)
                .pedido(pedido)
                .item(item)
                .quantidade(0)
                .build();

        Set<ConstraintViolation<ItemPedido>> violations = validator.validate(itemPedido);
        assertFalse(violations.isEmpty());
        assertEquals(1, violations.size());
    }
}
