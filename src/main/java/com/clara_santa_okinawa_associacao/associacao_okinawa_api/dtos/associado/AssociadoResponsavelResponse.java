package com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.associado;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.familia.FamiliaResponse;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record AssociadoResponsavelResponse(
        FamiliaResponse familia,
        List<MembroFamiliaResponse> membros,
        List<AnuidadeAssociadoResponse> anuidades
) {
    public record MembroFamiliaResponse(
            Integer id,
            String nome,
            @JsonFormat(pattern = "dd/MM/yyyy") LocalDate dataNascimento,
            String vinculo
    ) {}

    public record AnuidadeAssociadoResponse(
            Integer id,
            Integer ano,
            BigDecimal valor,
            LocalDate dataVencimento,
            String status
    ) {}
}
