package com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Integer> {
    @Query("select f.nome from Usuario u join u.funcaoSistema f where u.id = :id and u.ativo = true")
    Optional<String> buscarNomeFuncaoAtiva(@Param("id") Integer id);

    Boolean existsByEmail(String email);
    boolean existsByEmailIgnoreCaseAndIdNot(String email, Integer id);

    Optional<Usuario> findByEmail(String email);

    @Query("""
                SELECT DISTINCT u
                FROM Usuario u
                LEFT JOIN FETCH u.funcaoSistema f
                LEFT JOIN FETCH f.funcionalidades
                WHERE u.id = :id
            """)
    Optional<Usuario> buscarComPermissoes(@Param("id") Integer id);

    @Query("""
        SELECT u FROM Usuario u
        WHERE u.ativo = true AND u.familia IS NOT NULL
          AND NOT EXISTS (
              SELECT m.id FROM Matricula m
              WHERE m.usuario = u AND m.departamento.id = :departamentoId AND m.ativo = true)
        ORDER BY u.nome
        """)
    List<Usuario> buscarDisponiveisParaMatricula(@Param("departamentoId") Integer departamentoId);

}
