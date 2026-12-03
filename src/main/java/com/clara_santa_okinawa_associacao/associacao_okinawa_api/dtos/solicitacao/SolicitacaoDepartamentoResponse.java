package com.clara_santa_okinawa_associacao
        .associacao_okinawa_api.dtos.solicitacao;

import java.time.LocalDateTime;

public record SolicitacaoDepartamentoResponse(

        Integer id,

        Integer fkUsuario,

        String nomeUsuario,

        Integer fkFamilia,

        Integer fkDepartamento,

        String nomeDepartamento,

        LocalDateTime dataSolicitacao,

        String status,
        String nomeFamilia

) {}