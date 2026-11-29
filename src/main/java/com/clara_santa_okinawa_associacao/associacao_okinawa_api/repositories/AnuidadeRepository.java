package com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Anuidade;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AnuidadeRepository extends JpaRepository<Anuidade, Integer> {
    List<Anuidade> findAllByOrderByAnoDesc();
}
