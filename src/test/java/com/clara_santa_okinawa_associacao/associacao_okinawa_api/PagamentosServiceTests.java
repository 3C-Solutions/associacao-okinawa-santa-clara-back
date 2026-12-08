package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.financeiro.AnuidadeSituacaoResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.financeiro.MensalidadeSituacaoResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.financeiro.PagamentoConfirmarRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.financeiro.PagamentoCreateRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.financeiro.PagamentoDepartamentoCreateRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Anuidade;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Mensalidade;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Pagamento;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.PagamentoDepartamento;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.AnuidadeRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FamiliaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.MensalidadeRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.PagamentoDepartamentoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.PagamentoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.PagamentosService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PagamentosServiceTests {
    private static final int FAMILIA_ID = 7;
    private static final int DEPARTAMENTO_ID = 8;
    private static final int COBRANCA_ID = 12;
    private static final int PAGAMENTO_ID = 15;
    private static final LocalDate VENCIMENTO = LocalDate.of(2026, 6, 15);
    private static final LocalDate DATA_PAGAMENTO = VENCIMENTO.minusDays(1);
    private static final BigDecimal VALOR = new BigDecimal("125.50");
    private static final PagamentoCreateRequest SOLICITACAO =
            new PagamentoCreateRequest(FAMILIA_ID, COBRANCA_ID, " Pix ");
    private static final PagamentoDepartamentoCreateRequest SOLICITACAO_DEPARTAMENTO =
            new PagamentoDepartamentoCreateRequest(DEPARTAMENTO_ID, COBRANCA_ID, " Pix ");
    private static final PagamentoConfirmarRequest CONFIRMACAO = new PagamentoConfirmarRequest(DATA_PAGAMENTO);

    @Mock private PagamentoRepository pagamentos;
    @Mock private PagamentoDepartamentoRepository departamentos;
    @Mock private AnuidadeRepository anuidades;
    @Mock private MensalidadeRepository mensalidades;
    @Mock private FamiliaRepository familias;
    @InjectMocks private PagamentosService service;

    @Nested
    @DisplayName("Solicitar pagamento de anuidade")
    class SolicitarPagamentoDeAnuidadeTeste {

        @Test
        @DisplayName("Deve permitir solicitar pagamento de anuidade após uma recusa")
        void deveSolicitarPagamentoDeAnuidadeAposRecusa() {
            when(familias.existsById(FAMILIA_ID)).thenReturn(true);
            when(anuidades.existsById(COBRANCA_ID)).thenReturn(true);
            when(pagamentos.findAll()).thenReturn(List.of(
                    pagamento(99, COBRANCA_ID, "Pago"),
                    pagamento(FAMILIA_ID, 99, "Pago"),
                    pagamento(FAMILIA_ID, COBRANCA_ID, "Recusado")));
            when(pagamentos.save(any(Pagamento.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

            var resposta = service.solicitar(SOLICITACAO);

            assertEquals(FAMILIA_ID, resposta.fkFamilia());
            assertEquals(COBRANCA_ID, resposta.fkAnuidade());
            assertEquals("Pix", resposta.formaPagamento());
            assertEquals("Pendente", resposta.status());
        }

        @Test
        @DisplayName("Deve rejeitar a solicitação quando a família não existir")
        void deveRejeitarSolicitacaoDeFamiliaInexistente() {
            when(familias.existsById(FAMILIA_ID)).thenReturn(false);

            assertStatus(HttpStatus.NOT_FOUND, () -> service.solicitar(SOLICITACAO));

            verifyNoInteractions(anuidades, pagamentos);
        }

        @Test
        @DisplayName("Deve rejeitar a solicitação quando a anuidade não existir")
        void deveRejeitarSolicitacaoDeAnuidadeInexistente() {
            when(familias.existsById(FAMILIA_ID)).thenReturn(true);
            when(anuidades.existsById(COBRANCA_ID)).thenReturn(false);

            assertStatus(HttpStatus.NOT_FOUND, () -> service.solicitar(SOLICITACAO));

            verifyNoInteractions(pagamentos);
        }

        @Test
        @DisplayName("Deve rejeitar pagamento de anuidade duplicado")
        void deveRejeitarPagamentoDeAnuidadeDuplicado() {
            when(familias.existsById(FAMILIA_ID)).thenReturn(true);
            when(anuidades.existsById(COBRANCA_ID)).thenReturn(true);
            when(pagamentos.findAll()).thenReturn(List.of(pagamento(FAMILIA_ID, COBRANCA_ID, "Pago")));

            assertStatus(HttpStatus.CONFLICT, () -> service.solicitar(SOLICITACAO));

            verify(pagamentos, never()).save(any(Pagamento.class));
        }
    }

    @Nested
    @DisplayName("Solicitar pagamento de mensalidade")
    class SolicitarPagamentoDeMensalidadeTeste {

        @Test
        @DisplayName("Deve permitir solicitar pagamento de mensalidade após uma recusa")
        void deveSolicitarPagamentoDeMensalidadeAposRecusa() {
            when(mensalidades.existsById(COBRANCA_ID)).thenReturn(true);
            when(departamentos.findAll()).thenReturn(List.of(
                    pagamentoDepartamento(99, COBRANCA_ID, "Pago"),
                    pagamentoDepartamento(DEPARTAMENTO_ID, 99, "Pago"),
                    pagamentoDepartamento(DEPARTAMENTO_ID, COBRANCA_ID, "Recusado")));
            when(departamentos.save(any(PagamentoDepartamento.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

            var resposta = service.solicitarDepartamento(SOLICITACAO_DEPARTAMENTO);

            assertEquals(DEPARTAMENTO_ID, resposta.fkDepartamento());
            assertEquals(COBRANCA_ID, resposta.fkMensalidade());
            assertEquals("Pix", resposta.formaPagamento());
            assertEquals("Pendente", resposta.status());
        }

        @Test
        @DisplayName("Deve rejeitar a solicitação quando a mensalidade não existir")
        void deveRejeitarSolicitacaoDeMensalidadeInexistente() {
            when(mensalidades.existsById(COBRANCA_ID)).thenReturn(false);

            assertStatus(HttpStatus.NOT_FOUND, () -> service.solicitarDepartamento(SOLICITACAO_DEPARTAMENTO));

            verifyNoInteractions(departamentos);
        }

        @Test
        @DisplayName("Deve rejeitar pagamento de mensalidade duplicado")
        void deveRejeitarPagamentoDeMensalidadeDuplicado() {
            when(mensalidades.existsById(COBRANCA_ID)).thenReturn(true);
            when(departamentos.findAll()).thenReturn(List.of(pagamentoDepartamento(DEPARTAMENTO_ID, COBRANCA_ID, "Pendente")));

            assertStatus(HttpStatus.CONFLICT, () -> service.solicitarDepartamento(SOLICITACAO_DEPARTAMENTO));

            verify(departamentos, never()).save(any(PagamentoDepartamento.class));
        }
    }

    @Nested
    @DisplayName("Confirmar ou recusar pagamento")
    class ConfirmarOuRecusarPagamentoTeste {

        @Test
        @DisplayName("Deve confirmar o pagamento pendente de anuidade")
        void deveConfirmarPagamentoDeAnuidadePendente() {
            var pagamento = pagamento(FAMILIA_ID, COBRANCA_ID, "Pendente");
            when(pagamentos.findById(PAGAMENTO_ID)).thenReturn(Optional.of(pagamento));
            when(pagamentos.save(pagamento)).thenReturn(pagamento);

            var resposta = service.confirmar(PAGAMENTO_ID, CONFIRMACAO);

            assertEquals("Pago", resposta.status());
            assertEquals(DATA_PAGAMENTO, resposta.dtPagamento());
        }

        @Test
        @DisplayName("Deve confirmar o pagamento pendente de mensalidade")
        void deveConfirmarPagamentoDeMensalidadePendente() {
            var pagamento = pagamentoDepartamento(DEPARTAMENTO_ID, COBRANCA_ID, "Pendente");
            when(departamentos.findById(PAGAMENTO_ID)).thenReturn(Optional.of(pagamento));
            when(departamentos.save(pagamento)).thenReturn(pagamento);

            var resposta = service.confirmarDepartamento(PAGAMENTO_ID, CONFIRMACAO);

            assertEquals("Pago", resposta.status());
            assertEquals(DATA_PAGAMENTO, resposta.dtPagamento());
        }

        @Test
        @DisplayName("Deve recusar o pagamento pendente de anuidade")
        void deveRecusarPagamentoDeAnuidadePendente() {
            var pagamento = pagamento(FAMILIA_ID, COBRANCA_ID, "Pendente");
            when(pagamentos.findById(PAGAMENTO_ID)).thenReturn(Optional.of(pagamento));
            when(pagamentos.save(pagamento)).thenReturn(pagamento);

            assertEquals("Recusado", service.recusar(PAGAMENTO_ID).status());
        }

        @Test
        @DisplayName("Deve recusar o pagamento pendente de mensalidade")
        void deveRecusarPagamentoDeMensalidadePendente() {
            var pagamento = pagamentoDepartamento(DEPARTAMENTO_ID, COBRANCA_ID, "Pendente");
            when(departamentos.findById(PAGAMENTO_ID)).thenReturn(Optional.of(pagamento));
            when(departamentos.save(pagamento)).thenReturn(pagamento);

            assertEquals("Recusado", service.recusarDepartamento(PAGAMENTO_ID).status());
        }

        @ParameterizedTest
        @DisplayName("Deve bloquear alterações em pagamento de anuidade já pago ou recusado")
        @ValueSource(strings = {"Pago", "Recusado"})
        void deveBloquearAlteracaoDePagamentoDeAnuidadeEncerrado(String status) {
            var pagamento = pagamento(FAMILIA_ID, COBRANCA_ID, status);
            when(pagamentos.findById(PAGAMENTO_ID)).thenReturn(Optional.of(pagamento));

            assertStatus(HttpStatus.CONFLICT, () -> service.confirmar(PAGAMENTO_ID, CONFIRMACAO));
            assertStatus(HttpStatus.CONFLICT, () -> service.recusar(PAGAMENTO_ID));

            assertEquals(status, pagamento.getStatus());
            verify(pagamentos, never()).save(any(Pagamento.class));
        }

        @ParameterizedTest
        @DisplayName("Deve bloquear alterações em pagamento de mensalidade já pago ou recusado")
        @ValueSource(strings = {"Pago", "Recusado"})
        void deveBloquearAlteracaoDePagamentoDeMensalidadeEncerrado(String status) {
            var pagamento = pagamentoDepartamento(DEPARTAMENTO_ID, COBRANCA_ID, status);
            when(departamentos.findById(PAGAMENTO_ID)).thenReturn(Optional.of(pagamento));

            assertStatus(HttpStatus.CONFLICT, () -> service.confirmarDepartamento(PAGAMENTO_ID, CONFIRMACAO));
            assertStatus(HttpStatus.CONFLICT, () -> service.recusarDepartamento(PAGAMENTO_ID));

            assertEquals(status, pagamento.getStatus());
            verify(departamentos, never()).save(any(PagamentoDepartamento.class));
        }

        @Test
        @DisplayName("Deve rejeitar alterações quando o pagamento não existir")
        void deveRejeitarAlteracaoDePagamentoInexistente() {
            when(pagamentos.findById(PAGAMENTO_ID)).thenReturn(Optional.empty());
            when(departamentos.findById(PAGAMENTO_ID)).thenReturn(Optional.empty());

            assertStatus(HttpStatus.NOT_FOUND, () -> service.confirmar(PAGAMENTO_ID, CONFIRMACAO));
            assertStatus(HttpStatus.NOT_FOUND, () -> service.recusarDepartamento(PAGAMENTO_ID));

            verify(pagamentos, never()).save(any(Pagamento.class));
            verify(departamentos, never()).save(any(PagamentoDepartamento.class));
        }
    }

    @Nested
    @DisplayName("Listar pagamentos")
    class ListarPagamentosTeste {

        @Test
        @DisplayName("Deve listar os pagamentos de anuidade e mensalidade")
        void deveListarPagamentosDeAnuidadeEMensalidade() {
            var anuidade = pagamento(FAMILIA_ID, COBRANCA_ID, "Pago");
            var mensalidade = pagamentoDepartamento(DEPARTAMENTO_ID, COBRANCA_ID, "Pendente");
            when(pagamentos.findAll()).thenReturn(List.of(anuidade));
            when(departamentos.findAll()).thenReturn(List.of(mensalidade));

            var respostasAnuidade = service.listarPagamentos();
            var respostasMensalidade = service.listarDepartamentos();

            assertEquals(1, respostasAnuidade.size());
            assertEquals(FAMILIA_ID, respostasAnuidade.getFirst().fkFamilia());
            assertEquals("Pago", respostasAnuidade.getFirst().status());
            assertEquals(1, respostasMensalidade.size());
            assertEquals(DEPARTAMENTO_ID, respostasMensalidade.getFirst().fkDepartamento());
            assertEquals("Pendente", respostasMensalidade.getFirst().status());
        }
    }

    @Nested
    @DisplayName("Consultar situação da anuidade")
    class ConsultarSituacaoDaAnuidadeTeste {

        @Test
        @DisplayName("Deve retornar a situação da anuidade com o pagamento correspondente")
        void deveConsultarAnuidadeComPagamentoCorrespondente() {
            when(anuidades.findAll()).thenReturn(List.of(anuidade(99, VENCIMENTO.minusYears(1)), anuidade(COBRANCA_ID, VENCIMENTO)));
            when(pagamentos.findAll()).thenReturn(List.of(
                    pagamento(99, COBRANCA_ID, "Pago"),
                    pagamento(FAMILIA_ID, 99, "Pago"),
                    pagamento(FAMILIA_ID, COBRANCA_ID, null),
                    pagamento(FAMILIA_ID, COBRANCA_ID, "Recusado"),
                    pagamento(FAMILIA_ID, COBRANCA_ID, "Pendente")));

            assertEquals(new AnuidadeSituacaoResponse(COBRANCA_ID, 2026, VALOR, VENCIMENTO, "Pendente"),
                    service.anuidade(FAMILIA_ID, 2026));
        }

        @Test
        @DisplayName("Deve retornar a anuidade em aberto quando só houver pagamento recusado")
        void deveRetornarAnuidadeEmAbertoQuandoSoExistePagamentoRecusado() {
            when(anuidades.findAll()).thenReturn(List.of(anuidade(COBRANCA_ID, VENCIMENTO)));
            when(pagamentos.findAll()).thenReturn(List.of(pagamento(FAMILIA_ID, COBRANCA_ID, "Recusado")));

            assertEquals("Em aberto", service.anuidade(FAMILIA_ID, 2026).status());
        }

        @Test
        @DisplayName("Deve rejeitar a consulta quando não houver anuidade no ano")
        void deveRejeitarConsultaSemAnuidadeNoAno() {
            when(anuidades.findAll()).thenReturn(List.of(anuidade(99, VENCIMENTO.minusYears(1))));

            assertStatus(HttpStatus.CONFLICT, () -> service.anuidade(FAMILIA_ID, 2026));
            verifyNoInteractions(pagamentos);
        }

        @Test
        @DisplayName("Deve rejeitar a consulta quando houver duas anuidades no ano")
        void deveRejeitarConsultaComDuasAnuidadesNoAno() {
            when(anuidades.findAll()).thenReturn(List.of(anuidade(COBRANCA_ID, VENCIMENTO), anuidade(99, VENCIMENTO.plusDays(1))));

            assertStatus(HttpStatus.CONFLICT, () -> service.anuidade(FAMILIA_ID, 2026));
            verifyNoInteractions(pagamentos);
        }
    }

    @Nested
    @DisplayName("Consultar situação da mensalidade")
    class ConsultarSituacaoDaMensalidadeTeste {

        @Test
        @DisplayName("Deve retornar a situação da mensalidade com o pagamento correspondente")
        void deveConsultarMensalidadeComPagamentoCorrespondente() {
            when(mensalidades.findAll()).thenReturn(List.of(
                    mensalidade(90, null),
                    mensalidade(91, VENCIMENTO.minusYears(1)),
                    mensalidade(92, VENCIMENTO.minusMonths(1)),
                    mensalidade(COBRANCA_ID, VENCIMENTO)));
            when(departamentos.findAll()).thenReturn(List.of(
                    pagamentoDepartamento(99, COBRANCA_ID, "Pago"),
                    pagamentoDepartamento(DEPARTAMENTO_ID, 99, "Pago"),
                    pagamentoDepartamento(DEPARTAMENTO_ID, COBRANCA_ID, null),
                    pagamentoDepartamento(DEPARTAMENTO_ID, COBRANCA_ID, "Recusado"),
                    pagamentoDepartamento(DEPARTAMENTO_ID, COBRANCA_ID, "Pendente")));

            assertEquals(new MensalidadeSituacaoResponse(COBRANCA_ID, VALOR, VENCIMENTO, DEPARTAMENTO_ID, "Pendente"),
                    service.mensalidade(DEPARTAMENTO_ID, 2026, 6));
        }

        @Test
        @DisplayName("Deve retornar a mensalidade em aberto quando não houver pagamento")
        void deveRetornarMensalidadeEmAbertoSemPagamento() {
            when(mensalidades.findAll()).thenReturn(List.of(mensalidade(COBRANCA_ID, VENCIMENTO)));
            when(departamentos.findAll()).thenReturn(List.of());

            assertEquals("Em aberto", service.mensalidade(DEPARTAMENTO_ID, 2026, 6).status());
        }

        @ParameterizedTest
        @DisplayName("Deve rejeitar a consulta de mensalidade com mês inválido")
        @ValueSource(ints = {0, 13})
        void deveRejeitarConsultaDeMensalidadeComMesInvalido(int mes) {
            assertStatus(HttpStatus.BAD_REQUEST, () -> service.mensalidade(DEPARTAMENTO_ID, 2026, mes));
            verifyNoInteractions(mensalidades, departamentos);
        }

        @Test
        @DisplayName("Deve rejeitar a consulta quando não houver mensalidade no mês")
        void deveRejeitarConsultaSemMensalidadeNoMes() {
            when(mensalidades.findAll()).thenReturn(List.of(mensalidade(99, VENCIMENTO.minusMonths(1))));

            assertStatus(HttpStatus.CONFLICT, () -> service.mensalidade(DEPARTAMENTO_ID, 2026, 6));
            verifyNoInteractions(departamentos);
        }

        @Test
        @DisplayName("Deve rejeitar a consulta quando houver duas mensalidades no mês")
        void deveRejeitarConsultaComDuasMensalidadesNoMes() {
            when(mensalidades.findAll()).thenReturn(List.of(
                    mensalidade(COBRANCA_ID, VENCIMENTO), mensalidade(99, VENCIMENTO.plusDays(1))));

            assertStatus(HttpStatus.CONFLICT, () -> service.mensalidade(DEPARTAMENTO_ID, 2026, 6));
            verifyNoInteractions(departamentos);
        }
    }

    private static void assertStatus(HttpStatus status, Executable acao) {
        assertEquals(status, assertThrows(ResponseStatusException.class, acao).getStatusCode());
    }

    private static Pagamento pagamento(int familiaId, int anuidadeId, String status) {
        var pagamento = new Pagamento();
        pagamento.setFkFamilia(familiaId);
        pagamento.setFkAnuidade(anuidadeId);
        pagamento.setStatus(status);
        return pagamento;
    }

    private static PagamentoDepartamento pagamentoDepartamento(int departamentoId, int mensalidadeId, String status) {
        var pagamento = new PagamentoDepartamento();
        pagamento.setFkDepartamento(departamentoId);
        pagamento.setFkMensalidade(mensalidadeId);
        pagamento.setStatus(status);
        return pagamento;
    }

    private static Anuidade anuidade(int id, LocalDate vencimento) {
        var anuidade = new Anuidade();
        anuidade.setIdAnuidade(id);
        anuidade.setAno(vencimento.getYear());
        anuidade.setDtVencimento(vencimento);
        anuidade.setValor(VALOR);
        return anuidade;
    }

    private static Mensalidade mensalidade(int id, LocalDate vencimento) {
        var mensalidade = new Mensalidade();
        mensalidade.setIdMensalidade(id);
        mensalidade.setDtVencimento(vencimento);
        mensalidade.setValor(VALOR);
        return mensalidade;
    }
}
