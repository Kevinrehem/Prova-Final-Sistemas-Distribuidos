package com.sistemas_distribuidos.recuperacao.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

class PedidoTest {

    @Test
    void todosOsAtributosDevemSerPrivate() {
        for (Field field : Pedido.class.getDeclaredFields()) {
            assertTrue(Modifier.isPrivate(field.getModifiers()),
                    "O atributo " + field.getName() + " de Pedido deve ser private");
        }
    }

    @Test
    void deveCriarEAtualizarPedidoViaGettersESetters() {
        Cliente cliente = Cliente.builder().id(1).nome("João").telefone("11988887777").build();
        Item item = Item.builder().id(2).nome("Monitor").estoque(3).valor(900.0).build();
        LocalDateTime agora = LocalDateTime.now();

        Pedido pedido = new Pedido();
        pedido.setId(100);
        pedido.setVersao(1L);
        pedido.setCliente(cliente);
        ItemPedido itemPedido = ItemPedido.builder()
                .id(1)
                .pedido(pedido)
                .item(item)
                .quantidade(2)
                .build();
        pedido.setItensPedido(List.of(itemPedido));
        pedido.setAtivo(true);
        pedido.setEntregue(false);
        pedido.setCreatedAt(agora);
        pedido.setUpdatedAt(agora);
        pedido.setLogSequencia(10L);

        assertEquals(100, pedido.getId());
        assertEquals(1L, pedido.getVersao());
        assertEquals(cliente, pedido.getCliente());
        assertEquals(1, pedido.getItensPedido().size());
        assertEquals(itemPedido, pedido.getItensPedido().get(0));
        assertTrue(pedido.getAtivo());
        assertFalse(pedido.getEntregue());
        assertEquals(agora, pedido.getCreatedAt());
        assertEquals(agora, pedido.getUpdatedAt());
        assertEquals(10L, pedido.getLogSequencia());
    }
}
