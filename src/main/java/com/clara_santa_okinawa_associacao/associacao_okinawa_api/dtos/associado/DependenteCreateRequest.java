package com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.associado;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

@Schema(description = "Dados do dependente cadastrado pelo associado responsável")
public record DependenteCreateRequest(
        @NotBlank
        @Size(max = 255)
        @Schema(description = "Nome completo do dependente", example = "Maria da Silva")
        String nome,

        @NotBlank
        @Email
        @Size(max = 255)
        @Schema(description = "E-mail do dependente", example = "maria@example.com")
        String email,

        @Size(max = 20)
        @Schema(description = "Telefone opcional", example = "11999999999")
        String telefone,

        @NotNull
        @Past
        @JsonFormat(pattern = "dd/MM/yyyy")
        @Schema(description = "Data de nascimento no passado", example = "10/05/2015")
        LocalDate dataNascimento,

        @NotBlank
        @Size(max = 30)
        @Schema(description = "Vínculo com o responsável", example = "Filho(a)")
        String vinculo
) {
}
