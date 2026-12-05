package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.FinanceiroRegras;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class FinanceiroRegrasTests {

    @Test
    void reconheceStatusPagosIgnorandoEspacosECapitalizacao() {
        assertTrue(FinanceiroRegras.pago(" Pago "));
        assertTrue(FinanceiroRegras.pago("confirmado"));
        assertFalse(FinanceiroRegras.pago("Pendente"));
        assertFalse(FinanceiroRegras.pago(null));
    }

    @Test
    void normalizaStatusPermitidosERejeitaValoresInvalidos() {
        assertEquals("Pago", FinanceiroRegras.status(" confirmado "));
        assertEquals("Pendente", FinanceiroRegras.status("PENDENTE"));
        assertEquals("Recusado", FinanceiroRegras.status(" recusado "));

        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> FinanceiroRegras.status(null)).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class,
                () -> FinanceiroRegras.status("desconhecido")).getStatusCode());
    }

    @Test
    void validaValorFinanceiroObrigatorio() {
        BigDecimal valor = new BigDecimal("12.34");
        assertSame(valor, FinanceiroRegras.valor(valor));
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class,
                () -> FinanceiroRegras.valor(null)).getStatusCode());
    }
}
