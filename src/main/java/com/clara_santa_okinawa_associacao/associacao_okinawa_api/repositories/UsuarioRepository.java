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
    List<Usuario> findAllByFamilia_IdAndAtivoTrueOrderByNomeAscIdAsc(Integer familiaId);

    @Query("""
                SELECT DISTINCT u
                FROM Usuario u
                LEFT JOIN FETCH u.funcaoSistema f
                LEFT JOIN FETCH f.funcionalidades
                WHERE u.id = :id
            """)
    Optional<Usuario> buscarComPermissoes(@Param("id") Integer id);
}
