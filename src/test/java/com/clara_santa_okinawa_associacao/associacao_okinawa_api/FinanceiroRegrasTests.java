package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.FinanceiroRegras;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FinanceiroRegrasTests {

    @Nested
    @DisplayName("Identificar pagamento")
    class IdentificarPagamentoTeste {

        @Test
        @DisplayName("Deve considerar como não pago um lançamento sem status")
        void deveConsiderarStatusNuloComoNaoPago() {
            assertFalse(FinanceiroRegras.pago(null));
        }
    }

    @Nested
    @DisplayName("Normalizar status financeiro")
    class NormalizarStatusTeste {

        @ParameterizedTest
        @CsvSource({"' pEnDeNtE ', Pendente", "' rEcUsAdO ', Recusado"})
        @DisplayName("Deve normalizar os status Pendente e Recusado com espaços e caixa variável")
        void deveNormalizarStatusPendenteERecusado(String recebido, String esperado) {
            assertEquals(esperado, FinanceiroRegras.status(recebido));
        }

        @Test
        @DisplayName("Deve retornar HTTP 400 quando o status não for informado")
        void deveRejeitarStatusNulo() {
            var erro = assertThrows(ResponseStatusException.class, () -> FinanceiroRegras.status(null));

            assertEquals(HttpStatus.BAD_REQUEST, erro.getStatusCode());
            assertEquals("Status obrigatorio", erro.getReason());
        }

        @Test
        @DisplayName("Deve retornar HTTP 400 e indicar o status desconhecido")
        void deveRejeitarStatusDesconhecido() {
            var erro = assertThrows(ResponseStatusException.class, () -> FinanceiroRegras.status("Cancelado"));

            assertEquals(HttpStatus.BAD_REQUEST, erro.getStatusCode());
            assertEquals("Status invalido: Cancelado", erro.getReason());
        }
    }
}
