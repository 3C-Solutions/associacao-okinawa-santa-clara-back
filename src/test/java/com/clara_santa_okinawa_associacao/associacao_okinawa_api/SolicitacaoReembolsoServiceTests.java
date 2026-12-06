package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.financeiro.SolicitacaoReembolsoCreateRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.financeiro.SolicitacaoReembolsoResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Despesas;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncaoSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Lancamento;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.DespesasRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.LancamentoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.SolicitacaoReembolsoService;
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
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class SolicitacaoReembolsoServiceTests {

    @Mock
    private LancamentoRepository lancamentos;

    @Mock
    private DespesasRepository despesas;

    @Mock
    private UsuarioRepository usuarios;

    @InjectMocks
    private SolicitacaoReembolsoService reembolsoService;

    @Nested
    @DisplayName("Listar solicitações de reembolso")
    class ListarTeste {

        @Test
        @DisplayName("Deve informar o nome da função quando cadastrada e devolver função vazia quando ausente")
        void deveListarSolicitantesComESemFuncao() {
            Lancamento comFuncao = reembolso("Pendente");
            FuncaoSistema funcao = new FuncaoSistema();
            funcao.setNome("Diretoria");
            comFuncao.getUsuario().setFuncaoSistema(funcao);
            Lancamento semFuncao = reembolso("Aprovado");
            semFuncao.setId(11);
            semFuncao.getUsuario().setNome("Bruno");
            Mockito.when(lancamentos.findAllByTipoLancamentoOrderByDataLancamentoDescIdDesc(Lancamento.TIPO_REEMBOLSO))
                    .thenReturn(List.of(comFuncao, semFuncao));

            List<SolicitacaoReembolsoResponse> respostas = reembolsoService.listar();

            Assertions.assertEquals(2, respostas.size());
            Assertions.assertEquals(12, respostas.get(0).id());
            Assertions.assertEquals("Ana", respostas.get(0).solicitante());
            Assertions.assertEquals("Diretoria", respostas.get(0).funcaoSolicitante());
            Assertions.assertEquals(11, respostas.get(1).id());
            Assertions.assertEquals("Bruno", respostas.get(1).solicitante());
            Assertions.assertEquals("", respostas.get(1).funcaoSolicitante());
        }

        @Test
        @DisplayName("Deve consultar os reembolsos pelo ID do usuário solicitado")
        void deveListarReembolsosDoUsuarioSolicitado() {
            Lancamento solicitacao = reembolso("Pendente");
            Mockito.when(lancamentos.findAllByTipoLancamentoAndUsuario_IdOrderByDataLancamentoDescIdDesc(
                            Lancamento.TIPO_REEMBOLSO, 7))
                    .thenReturn(List.of(solicitacao));

            List<SolicitacaoReembolsoResponse> respostas = reembolsoService.listarDoUsuario(7);

            Assertions.assertEquals(List.of(new SolicitacaoReembolsoResponse(12, "Ana", "",
                    "Compra de materiais", new BigDecimal("45.50"), "Pendente", LocalDate.of(2026, 11, 16))), respostas);
            Mockito.verify(lancamentos).findAllByTipoLancamentoAndUsuario_IdOrderByDataLancamentoDescIdDesc(
                    Lancamento.TIPO_REEMBOLSO, 7);
            Mockito.verifyNoMoreInteractions(lancamentos);
        }
    }

    @Nested
    @DisplayName("Criar solicitação de reembolso")
    class CriarTeste {

        @Test
        @DisplayName("Deve criar um reembolso pendente para o usuário autenticado")
        void deveCriarReembolsoPendenteParaUsuarioAutenticado() {
            SolicitacaoReembolsoCreateRequest pedido =
                    new SolicitacaoReembolsoCreateRequest(" Compra de materiais ", new BigDecimal("45.50"));
            Mockito.when(usuarios.findById(7)).thenReturn(Optional.of(usuario()));
            Mockito.when(lancamentos.save(Mockito.any(Lancamento.class))).thenAnswer(invocacao -> {
                Lancamento lancamento = invocacao.getArgument(0);
                Assertions.assertEquals(Lancamento.TIPO_REEMBOLSO, lancamento.getTipoLancamento());
                Assertions.assertEquals(7, lancamento.getUsuario().getId());
                Assertions.assertEquals("Reembolsos", lancamento.getCategoria());
                lancamento.setId(12);
                return lancamento;
            });

            SolicitacaoReembolsoResponse resposta = reembolsoService.criar(pedido, 7);

            Assertions.assertEquals(12, resposta.id());
            Assertions.assertEquals("Pendente", resposta.status());
            Assertions.assertEquals("Ana", resposta.solicitante());
            Assertions.assertEquals("Compra de materiais", resposta.motivo());
            Mockito.verify(despesas, Mockito.never()).save(Mockito.any());
        }

        @Test
        @DisplayName("Deve bloquear a criação quando o usuário autenticado não for encontrado")
        void deveBloquearCriacaoSemUsuarioAutenticado() {
            SolicitacaoReembolsoCreateRequest pedido =
                    new SolicitacaoReembolsoCreateRequest("Compra de materiais", BigDecimal.ONE);
            Mockito.when(usuarios.findById(7)).thenReturn(Optional.empty());

            ResponseStatusException falha = Assertions.assertThrows(ResponseStatusException.class,
                    () -> reembolsoService.criar(pedido, 7));

            Assertions.assertEquals(HttpStatus.UNAUTHORIZED, falha.getStatusCode());
            Mockito.verify(lancamentos, Mockito.never()).save(Mockito.any());
            Mockito.verify(despesas, Mockito.never()).save(Mockito.any());
        }
    }

    @Nested
    @DisplayName("Aprovar solicitação de reembolso")
    class AprovarTeste {

        @Test
        @DisplayName("Deve aprovar a solicitação e criar uma despesa pendente vinculada")
        void deveAprovarECriarDespesaPendente() {
            Lancamento reembolso = reembolso("Pendente");
            Mockito.when(lancamentos.buscarParaAtualizacao(12, Lancamento.TIPO_REEMBOLSO))
                    .thenReturn(Optional.of(reembolso));
            Mockito.when(lancamentos.save(reembolso)).thenReturn(reembolso);
            Mockito.when(despesas.save(Mockito.any(Despesas.class))).thenAnswer(invocacao -> {
                Despesas despesa = invocacao.getArgument(0);
                Assertions.assertEquals("Pendente", despesa.getStatus());
                Assertions.assertEquals("Reembolsos", despesa.getCategoria());
                Assertions.assertEquals(new BigDecimal("45.50"), despesa.getValor());
                Assertions.assertEquals(12, despesa.getFkReembolso());
                Assertions.assertEquals(3, despesa.getFkUsuario());
                return despesa;
            });

            SolicitacaoReembolsoResponse resposta = reembolsoService.aprovar(12, 3);

            Assertions.assertEquals("Aprovado", resposta.status());
            Mockito.verify(despesas).save(Mockito.any(Despesas.class));
        }

        @Test
        @DisplayName("Deve impedir nova revisão de uma solicitação já aprovada")
        void deveImpedirNovaRevisaoDeSolicitacaoAprovada() {
            Mockito.when(lancamentos.buscarParaAtualizacao(12, Lancamento.TIPO_REEMBOLSO))
                    .thenReturn(Optional.of(reembolso("Aprovado")));

            ResponseStatusException falha = Assertions.assertThrows(ResponseStatusException.class,
                    () -> reembolsoService.aprovar(12, 3));

            Assertions.assertEquals(HttpStatus.CONFLICT, falha.getStatusCode());
            Mockito.verify(lancamentos, Mockito.never()).save(Mockito.any());
            Mockito.verify(despesas, Mockito.never()).save(Mockito.any());
        }
    }

    @Nested
    @DisplayName("Recusar solicitação de reembolso")
    class RecusarTeste {

        @Test
        @DisplayName("Deve recusar a solicitação pendente sem gerar despesa")
        void deveRecusarSolicitacaoPendenteSemGerarDespesa() {
            Lancamento reembolso = reembolso("Pendente");
            Mockito.when(lancamentos.buscarParaAtualizacao(12, Lancamento.TIPO_REEMBOLSO))
                    .thenReturn(Optional.of(reembolso));
            Mockito.when(lancamentos.save(reembolso)).thenReturn(reembolso);

            SolicitacaoReembolsoResponse resposta = reembolsoService.recusar(12);

            Assertions.assertEquals("Recusado", resposta.status());
            Mockito.verify(lancamentos).save(reembolso);
            Mockito.verify(despesas, Mockito.never()).save(Mockito.any());
        }
    }

    private Usuario usuario() {
        Usuario usuario = new Usuario();
        usuario.setId(7);
        usuario.setNome("Ana");
        return usuario;
    }

    private Lancamento reembolso(String status) {
        Lancamento lancamento = new Lancamento();
        lancamento.setId(12);
        lancamento.setUsuario(usuario());
        lancamento.setDescricao("Compra de materiais");
        lancamento.setCategoria("Reembolsos");
        lancamento.setValor(new BigDecimal("45.50"));
        lancamento.setStatus(status);
        lancamento.setTipoLancamento(Lancamento.TIPO_REEMBOLSO);
        lancamento.setDataLancamento(LocalDate.of(2026, 11, 16));
        return lancamento;
    }
}
