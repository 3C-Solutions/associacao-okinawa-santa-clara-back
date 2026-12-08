package com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.departamento;

import jakarta.validation.constraints.*;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.math.BigDecimal;
import java.time.LocalTime;

public record DepartamentoRequest(

        @NotBlank(message = "O nome é obrigatório.")
        String nome,

        @NotBlank(message = "A descrição é obrigatória.")
        String descricao,

        @NotBlank
        @Pattern(
                regexp = "(?i)segunda-feira|terça-feira|terca-feira|quarta-feira|quinta-feira|sexta-feira|sábado|sabado|domingo",
                message = "O dia da semana deve ser de segunda a domingo."
        )
        String diaSemana,

        @NotNull
        @JsonFormat(pattern = "HH:mm")
        LocalTime horario,

        String professor,

        String escola,

        @NotNull
        @DecimalMin("0.00")
        BigDecimal valorMensal,

        @NotNull
        @Positive
        Integer fkResponsavelDepartamento,

        @NotNull
        @Positive
        Integer fkFamilia,

        @NotNull
        @Positive
        Integer quantidadeVagas,

        @NotNull
        Boolean ativo,

        @NotNull
        Boolean exibirSite

) {}