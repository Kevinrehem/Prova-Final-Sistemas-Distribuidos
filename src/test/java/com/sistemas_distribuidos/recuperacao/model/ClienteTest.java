package com.sistemas_distribuidos.recuperacao.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;

import org.junit.jupiter.api.Test;

class ClienteTest {

    @Test
    void todosOsAtributosDevemSerPrivate() {
        for (Field field : Cliente.class.getDeclaredFields()) {
            assertTrue(Modifier.isPrivate(field.getModifiers()),
                    "O atributo " + field.getName() + " de Cliente deve ser private");
        }
    }

    @Test
    void deveCriarEAtualizarClienteViaBuilderGettersESetters() {
        Cliente cliente = Cliente.builder()
                .id(1)
                .nome("Maria Silva")
                .telefone("11999999999")
                .endereco("Rua A, 123")
                .pedidos(List.of())
                .build();

        assertEquals(1, cliente.getId());
        assertEquals("Maria Silva", cliente.getNome());
        assertEquals("11999999999", cliente.getTelefone());
        assertEquals("Rua A, 123", cliente.getEndereco());
        assertNotNull(cliente.getPedidos());

        cliente.setNome("Maria Souza");
        cliente.setEndereco(null);

        assertEquals("Maria Souza", cliente.getNome());
        assertEquals(null, cliente.getEndereco());
    }
}
