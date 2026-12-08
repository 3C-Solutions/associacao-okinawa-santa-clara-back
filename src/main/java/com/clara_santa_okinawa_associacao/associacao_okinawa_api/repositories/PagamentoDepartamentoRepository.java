package com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.PagamentoDepartamento;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PagamentoDepartamentoRepository extends JpaRepository<PagamentoDepartamento, Integer> {
    boolean existsByFkDepartamento(Integer fkDepartamento);
}