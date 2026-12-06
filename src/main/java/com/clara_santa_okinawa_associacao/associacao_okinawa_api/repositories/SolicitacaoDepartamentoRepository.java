package com.clara_santa_okinawa_associacao
        .associacao_okinawa_api.repositories;

import com.clara_santa_okinawa_associacao
        .associacao_okinawa_api.entities.SolicitacaoDepartamento;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SolicitacaoDepartamentoRepository
        extends JpaRepository<SolicitacaoDepartamento, Integer> {

    List<SolicitacaoDepartamento>
    findByDepartamento_IdOrderByDataSolicitacaoDesc(
            Integer departamentoId
    );

    List<SolicitacaoDepartamento>
    findByUsuario_IdOrderByDataSolicitacaoDesc(
            Integer usuarioId
    );

    boolean existsByUsuario_IdAndDepartamento_IdAndStatus(
            Integer usuarioId,
            Integer departamentoId,
            String status
    );

    List<SolicitacaoDepartamento>
    findByStatusAndDepartamento_ResponsavelDepartamento_IdOrderByDataSolicitacaoDesc(
            String status,
            Integer responsavelId
    );

    boolean existsByDepartamento_Id(Integer departamentoId);

    List<SolicitacaoDepartamento> findByUsuario_IdAndDepartamento_IdAndStatus(
            Integer usuarioId, Integer departamentoId, String status);
}