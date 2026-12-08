package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.financeiro.DespesasCreateRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.financeiro.DespesasResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.financeiro.DespesasUpdateRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Despesas;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Lancamento;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.DespesasRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FamiliaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.LancamentoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.DespesasService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class DespesasServiceTests {

    @Mock
    private DespesasRepository despesas;

    @Mock
    private FamiliaRepository familias;

    @Mock
    private LancamentoRepository lancamentos;

    @InjectMocks
    private DespesasService despesasService;

    @Nested
    @DisplayName("Criar despesa")
    class CriarTeste {

        @Test
        @DisplayName("Deve atribuir a despesa ao usuário autenticado e normalizar a descrição")
        void deveUsarUsuarioAutenticadoENormalizarDescricao() {
            DespesasCreateRequest pedido = new DespesasCreateRequest(LocalDate.of(2026, 11, 3),
                    " Materiais ", " Outros ", new BigDecimal("12.50"), "pago", 999, null);
            Mockito.when(despesas.save(Mockito.any(Despesas.class)))
                    .thenAnswer(invocacao -> invocacao.getArgument(0));

            DespesasResponse resposta = despesasService.criar(pedido, 7);

            Assertions.assertEquals(7, resposta.fkUsuario());
            Assertions.assertEquals("Materiais", resposta.descricao());
        }

        @Test
        @DisplayName("Deve rejeitar descrição curta após remover espaços sem consultar a família ou gravar")
        void deveRejeitarDescricaoCurta() {
            DespesasCreateRequest pedido = new DespesasCreateRequest(LocalDate.of(2026, 11, 3),
                    " ab ", "Outros", BigDecimal.ONE, "Pendente", null, 9);

            ResponseStatusException falha = Assertions.assertThrows(ResponseStatusException.class,
                    () -> despesasService.criar(pedido, 7));

            Assertions.assertEquals(HttpStatus.BAD_REQUEST, falha.getStatusCode());
            Assertions.assertEquals("Descreva a despesa com pelo menos 3 caracteres", falha.getReason());
            Mockito.verifyNoInteractions(despesas, familias);
        }

        @Test
        @DisplayName("Deve gravar o vínculo com a família existente e o usuário autenticado")
        void deveCadastrarComFamiliaExistente() {
            DespesasCreateRequest pedido = new DespesasCreateRequest(LocalDate.of(2026, 11, 3),
                    "Materiais", "Outros", BigDecimal.ONE, "Pendente", 999, 9);
            Mockito.when(familias.existsById(9)).thenReturn(true);
            Mockito.when(despesas.save(Mockito.any(Despesas.class)))
                    .thenAnswer(invocacao -> invocacao.getArgument(0));

            DespesasResponse resposta = despesasService.criar(pedido, 7);

            Assertions.assertEquals(9, resposta.fkFamilia());
            Assertions.assertEquals(7, resposta.fkUsuario());
            Mockito.verify(despesas).save(Mockito.argThat(despesa ->
                    Integer.valueOf(9).equals(despesa.getFkFamilia())
                            && Integer.valueOf(7).equals(despesa.getFkUsuario())));
        }

        @Test
        @DisplayName("Deve rejeitar o cadastro se a família não existir")
        void deveRejeitarFamiliaInexistente() {
            DespesasCreateRequest pedido = new DespesasCreateRequest(LocalDate.of(2026, 11, 3),
                    "Materiais", "Outros", BigDecimal.ONE, "Pago", null, 999);
            Mockito.when(familias.existsById(999)).thenReturn(false);

            ResponseStatusException falha = Assertions.assertThrows(ResponseStatusException.class,
                    () -> despesasService.criar(pedido, 7));

            Assertions.assertEquals(HttpStatus.NOT_FOUND, falha.getStatusCode());
            Mockito.verify(despesas, Mockito.never()).save(Mockito.any());
        }
    }

    @Nested
    @DisplayName("Editar despesa")
    class EditarTeste {

        @Test
        @DisplayName("Deve preservar o responsável original ao editar a despesa")
        void devePreservarResponsavelOriginal() {
            Despesas despesa = despesa("Pago");
            DespesasUpdateRequest pedido = new DespesasUpdateRequest(LocalDate.of(2026, 11, 4),
                    "Materiais novos", "Outros", new BigDecimal("20"), "Pago", 999, null);
            Mockito.when(despesas.findById(1)).thenReturn(Optional.of(despesa));
            Mockito.when(despesas.save(despesa)).thenReturn(despesa);

            DespesasResponse resposta = despesasService.editar(1, pedido);

            Assertions.assertEquals(7, resposta.fkUsuario());
            Assertions.assertEquals("Materiais novos", resposta.descricao());
        }

        @Test
        @DisplayName("Deve impedir a edição de uma despesa vinculada a reembolso")
        void deveImpedirEdicaoDeDespesaDeReembolso() {
            Despesas despesa = despesa("Pago");
            despesa.setFkReembolso(12);
            DespesasUpdateRequest pedido = new DespesasUpdateRequest(LocalDate.of(2026, 11, 4),
                    "Reembolso", "Reembolsos", BigDecimal.TEN, "Pendente", null, null);
            Mockito.when(despesas.findById(1)).thenReturn(Optional.of(despesa));

            ResponseStatusException falha = Assertions.assertThrows(ResponseStatusException.class,
                    () -> despesasService.editar(1, pedido));

            Assertions.assertEquals(HttpStatus.CONFLICT, falha.getStatusCode());
            Mockito.verify(despesas, Mockito.never()).save(Mockito.any());
        }
    }

    @Nested
    @DisplayName("Confirmar despesa")
    class ConfirmarTeste {

        @Test
        @DisplayName("Deve impedir a confirmação de uma despesa recusada")
        void deveImpedirConfirmacaoDeDespesaRecusada() {
            Mockito.when(despesas.findById(1)).thenReturn(Optional.of(despesa("Recusado")));

            ResponseStatusException falha = Assertions.assertThrows(ResponseStatusException.class,
                    () -> despesasService.confirmar(1));

            Assertions.assertEquals(HttpStatus.CONFLICT, falha.getStatusCode());
            Mockito.verify(despesas, Mockito.never()).save(Mockito.any());
        }

        @Test
        @DisplayName("Deve pagar a despesa pendente sem consultar reembolso quando não houver vínculo")
        void deveConfirmarDespesaSemReembolso() {
            Despesas despesa = despesa("Pendente");
            Mockito.when(despesas.findById(1)).thenReturn(Optional.of(despesa));
            Mockito.when(despesas.save(despesa)).thenReturn(despesa);

            DespesasResponse resposta = despesasService.confirmar(1);

            Assertions.assertEquals("Pago", resposta.status());
            Assertions.assertEquals("Pago", despesa.getStatus());
            Mockito.verify(despesas).save(despesa);
            Mockito.verifyNoInteractions(lancamentos);
        }

        @Test
        @DisplayName("Deve preservar os status sem gravar quando o reembolso ainda não estiver aprovado")
        void deveRejeitarPagamentoDeReembolsoNaoAprovado() {
            Despesas despesa = despesa("Pendente");
            despesa.setFkReembolso(12);
            Lancamento reembolso = new Lancamento();
            reembolso.setId(12);
            reembolso.setStatus("Pendente");
            Mockito.when(despesas.findById(1)).thenReturn(Optional.of(despesa));
            Mockito.when(lancamentos.buscarParaAtualizacao(12, Lancamento.TIPO_REEMBOLSO))
                    .thenReturn(Optional.of(reembolso));

            ResponseStatusException falha = Assertions.assertThrows(ResponseStatusException.class,
                    () -> despesasService.confirmar(1));

            Assertions.assertEquals(HttpStatus.CONFLICT, falha.getStatusCode());
            Assertions.assertEquals("Somente reembolso aprovado pode ser pago", falha.getReason());
            Assertions.assertEquals("Pendente", despesa.getStatus());
            Assertions.assertEquals("Pendente", reembolso.getStatus());
            Mockito.verify(despesas, Mockito.never()).save(Mockito.any());
            Mockito.verify(lancamentos, Mockito.never()).save(Mockito.any());
        }

        @Test
        @DisplayName("Deve marcar a despesa e seu reembolso como pagos")
        void deveMarcarDespesaEReembolsoComoPagos() {
            Despesas despesa = despesa("Pendente");
            despesa.setFkReembolso(12);
            Lancamento reembolso = new Lancamento();
            reembolso.setId(12);
            reembolso.setStatus("Aprovado");
            Mockito.when(despesas.findById(1)).thenReturn(Optional.of(despesa));
            Mockito.when(lancamentos.buscarParaAtualizacao(12, Lancamento.TIPO_REEMBOLSO))
                    .thenReturn(Optional.of(reembolso));
            Mockito.when(despesas.save(despesa)).thenReturn(despesa);

            DespesasResponse resposta = despesasService.confirmar(1);

            Assertions.assertEquals("Pago", resposta.status());
            Assertions.assertEquals("Pago", reembolso.getStatus());
            Mockito.verify(despesas).save(despesa);
            Mockito.verify(lancamentos).save(reembolso);
        }
    }

    @Nested
    @DisplayName("Excluir despesa")
    class ExcluirTeste {

        @Test
        @DisplayName("Deve impedir a exclusão de uma despesa vinculada a reembolso")
        void deveImpedirExclusaoDeDespesaDeReembolso() {
            Despesas despesa = despesa("Pago");
            despesa.setFkReembolso(12);
            Mockito.when(despesas.findById(1)).thenReturn(Optional.of(despesa));

            ResponseStatusException falha = Assertions.assertThrows(ResponseStatusException.class,
                    () -> despesasService.excluir(1));

            Assertions.assertEquals(HttpStatus.CONFLICT, falha.getStatusCode());
            Mockito.verify(despesas, Mockito.never()).delete(Mockito.any());
        }
    }

    private Despesas despesa(String status) {
        Despesas despesa = new Despesas();
        despesa.setIdDespesas(1);
        despesa.setDtDepesa(LocalDate.of(2026, 11, 3));
        despesa.setValor(new BigDecimal("12.50"));
        despesa.setStatus(status);
        despesa.setFkUsuario(7);
        despesa.setDescricao("Materiais");
        despesa.setCategoria("Outros");
        return despesa;
    }
}
