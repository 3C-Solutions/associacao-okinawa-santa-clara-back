package com.clara_santa_okinawa_associacao.associacao_okinawa_api.components;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Perfis usados pelas regras de negócio de departamentos.
 *
 * O nome da função do sistema é configurável no banco, portanto a
 * classificação é centralizada aqui para evitar comparações espalhadas.
 */
public enum PerfilUsuario {

    DIRETORIA,
    RESPONSAVEL_DEPARTAMENTO,
    ASSOCIADO,
    DEPENDENTE,
    OUTRO;

    public static PerfilUsuario de(String nomeFuncao) {

        return switch (normalizar(nomeFuncao)) {
            case "diretoria", "adm", "admin", "administrador" -> DIRETORIA;
            case "responsavel departamento", "responsavel de departamento",
                    "responsavel de departamentos" -> RESPONSAVEL_DEPARTAMENTO;
            case "associado", "associado responsavel", "membro", "member" -> ASSOCIADO;
            case "dependente", "dependent" -> DEPENDENTE;
            default -> OUTRO;
        };
    }

    public boolean isDiretoria() {
        return this == DIRETORIA;
    }

    public boolean isResponsavelDepartamento() {
        return this == RESPONSAVEL_DEPARTAMENTO;
    }

    private static String normalizar(String valor) {

        if (valor == null) {
            return "";
        }

        return Normalizer.normalize(valor.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
    }
}
