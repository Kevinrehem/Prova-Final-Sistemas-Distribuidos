package com.sistemas_distribuidos.recuperacao.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.sistemas_distribuidos.recuperacao.model.Pedido;

@Repository
public interface PedidoRepository extends JpaRepository<Pedido, Integer> {
    List<Pedido> findByAtivoTrue();

    Optional<Pedido> findByIdAndAtivoTrue(Integer id);

    // Inicializa atomicLong do lider ao subir ou assumir LIDERANCA (mantém
    // consistencia entre bancos)
    @Query("SELECT COALESCE(MAX(p.id), 0) FROM Pedido p")
    Integer findMaxId();

    // Inicializa contador de log para ressync
    @Query("SELECT COALESCE(MAX(p.logSequencia), 0) FROM Pedido p")
    Long findMaxLogSequencia();

    // Busca mudanças desde último log disponível no Node que voltou para
    // recuperação do Node
    List<Pedido> findByLogSequenciaGreaterThanOrderByLogSequenciaAsc(Long logSequencia);
}
