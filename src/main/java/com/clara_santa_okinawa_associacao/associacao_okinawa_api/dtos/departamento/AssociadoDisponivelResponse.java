package com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.departamento;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;

public record AssociadoDisponivelResponse(
        Integer id, String nome, String email, Integer fkFamilia, String nomeFamilia
) {
    public static AssociadoDisponivelResponse de(Usuario u) {
        return new AssociadoDisponivelResponse(
                u.getId(), u.getNome(), u.getEmail(),
                u.getFamilia() == null ? null : u.getFamilia().getId(),
                u.getFamilia() == null ? null : u.getFamilia().getNome());
    }
}