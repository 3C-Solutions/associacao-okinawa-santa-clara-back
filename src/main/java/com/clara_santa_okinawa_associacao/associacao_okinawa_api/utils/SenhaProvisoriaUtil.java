package com.clara_santa_okinawa_associacao.associacao_okinawa_api.utils;

import java.security.SecureRandom;

public final class SenhaProvisoriaUtil {
    private static final char[] CARACTERES = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789".toCharArray();
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private SenhaProvisoriaUtil() {
    }

    public static String gerar(int tamanho) {
        StringBuilder senha = new StringBuilder(tamanho);
        for (int i = 0; i < tamanho; i++) {
            senha.append(CARACTERES[ALEATORIO.nextInt(CARACTERES.length)]);
        }
        return senha.toString();
    }
}
