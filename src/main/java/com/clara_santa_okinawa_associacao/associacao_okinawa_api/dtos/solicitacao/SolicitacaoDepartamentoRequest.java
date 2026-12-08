package com.clara_santa_okinawa_associacao
        .associacao_okinawa_api.dtos.solicitacao;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record SolicitacaoDepartamentoRequest(

        @NotNull
        @Positive
        Integer fkDepartamento

) {}