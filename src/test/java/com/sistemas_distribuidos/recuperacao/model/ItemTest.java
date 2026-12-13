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

class ItemTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void todosOsAtributosDevemSerPrivate() {
        for (Field field : Item.class.getDeclaredFields()) {
            assertTrue(Modifier.isPrivate(field.getModifiers()),
                    "O atributo " + field.getName() + " de Item deve ser private");
        }
    }

    @Test
    void deveCriarEAtualizarItemValido() {
        Item item = Item.builder()
                .id(10)
                .nome("Teclado")
                .estoque(0)
                .valor(150.0)
                .build();

        Set<ConstraintViolation<Item>> violations = validator.validate(item);
        assertTrue(violations.isEmpty());

        item.setEstoque(5);
        item.setValor(199.90);
        assertEquals(5, item.getEstoque());
        assertEquals(199.90, item.getValor());
    }

    @Test
    void deveRejeitarEstoqueNegativoEValorNaoPositivo() {
        Item itemInvalido = Item.builder()
                .id(11)
                .nome("Mouse")
                .estoque(-1)
                .valor(0.0)
                .build();

        Set<ConstraintViolation<Item>> violations = validator.validate(itemInvalido);
        assertFalse(violations.isEmpty());
        assertEquals(2, violations.size());
    }
}
