package com.clara_santa_okinawa_associacao.associacao_okinawa_api.utils;

import java.util.List;

public final class VinculosFamiliares {
    public static final List<String> VALIDOS = List.of(
            "Cônjuge", "Filho(a)", "Pai", "Mãe", "Irmão(ã)", "Outro");

    private VinculosFamiliares() {
    }

    public static boolean contem(String valor) {
        if (valor == null) return false;
        String normalizado = valor.trim();
        return VALIDOS.stream().anyMatch(item -> item.equalsIgnoreCase(normalizado));
    }

    public static String normalizar(String valor) {
        if (!contem(valor)) return null;
        String normalizado = valor.trim();
        return VALIDOS.stream()
                .filter(item -> item.equalsIgnoreCase(normalizado))
                .findFirst()
                .orElse(null);
    }
}
