package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.financeiro.DespesasCreateRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

class DespesasCreateRequestTest {

    @Test
    @DisplayName("Deve rejeitar uma despesa com valor negativo")
    void deveRejeitarValorNegativo() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            DespesasCreateRequest pedido = pedido("-1", null);

            Assertions.assertTrue(!validator.validate(pedido).isEmpty());
        }
    }

    @Test
    @DisplayName("Deve rejeitar um valor com mais de duas casas decimais")
    void deveRejeitarValorComMaisDeDuasCasasDecimais() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            DespesasCreateRequest pedido = pedido("1.001", null);

            Assertions.assertTrue(!validator.validate(pedido).isEmpty());
        }
    }

    @Test
    @DisplayName("Deve rejeitar um identificador de família inválido")
    void deveRejeitarIdentificadorDeFamiliaInvalido() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            DespesasCreateRequest pedido = pedido("1.00", 0);

            Assertions.assertTrue(!validator.validate(pedido).isEmpty());
        }
    }

    @Test
    @DisplayName("Deve aceitar uma despesa válida sem família vinculada")
    void deveAceitarDespesaSemFamilia() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            Validator validator = factory.getValidator();
            DespesasCreateRequest pedido = pedido("0.01", null);

            Assertions.assertTrue(validator.validate(pedido).isEmpty());
        }
    }

    private DespesasCreateRequest pedido(String valor, Integer familiaId) {
        return new DespesasCreateRequest(LocalDate.of(2026, 11, 3),
                "Materiais", "Outros", new BigDecimal(valor), "Pago", null, familiaId);
    }
}
