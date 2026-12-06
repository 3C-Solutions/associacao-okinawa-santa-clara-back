package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Departamento;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Familia;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncaoSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Matricula;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.SolicitacaoDepartamento;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RecursoNaoEncontradoException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RegraNegocioException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.DepartamentoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.MatriculaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.SolicitacaoDepartamentoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.MatriculaService;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.SolicitacaoDepartamentoService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SolicitacaoDepartamentoServiceTests {

    private static final int SOLICITACAO_ID = 10;
    private static final int DEPARTAMENTO_ID = 20;
    private static final int ASSOCIADO_ID = 30;
    private static final int FAMILIA_ID = 40;
    private static final int RESPONSAVEL_ID = 50;
    private static final int OUTRO_USUARIO_ID = 60;
    private static final String ASSOCIADO = "associado@teste.com";
    private static final String RESPONSAVEL = "responsavel@teste.com";
    private static final String OUTRO_USUARIO = "outro@teste.com";
    private static final String FUNCAO_RESPONSAVEL = "Responsável de departamento";
    private static final String PENDENTE = "PENDENTE";
    private static final String APROVADA = "APROVADA";
    private static final String RECUSADA = "RECUSADA";
    private static final String CANCELADA = "CANCELADA";

    @Mock
    private SolicitacaoDepartamentoRepository solicitacoes;

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private DepartamentoRepository departamentos;

    @Mock
    private MatriculaRepository matriculas;

    @Mock
    private MatriculaService matriculaService;

    @InjectMocks
    private SolicitacaoDepartamentoService service;

    @Nested
    @DisplayName("Solicitar entrada em um departamento")
    class SolicitarTeste {

        @Test
        void deveGravarSolicitacaoPendenteComVinculosDoAssociado() {
            var associado = associado();
            var departamento = departamento();
            autenticar(ASSOCIADO, associado);
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));
            when(solicitacoes.save(any(SolicitacaoDepartamento.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

            var salva = service.solicitar(DEPARTAMENTO_ID, ASSOCIADO);

            assertSame(associado, salva.getUsuario());
            assertSame(associado.getFamilia(), salva.getFamilia());
            assertSame(departamento, salva.getDepartamento());
            assertEquals(PENDENTE, salva.getStatus());
            assertNotNull(salva.getDataSolicitacao());
            verify(solicitacoes).save(salva);
        }

        @ParameterizedTest
        @ValueSource(strings = {"Diretoria", FUNCAO_RESPONSAVEL})
        void deveImpedirSolicitacaoPorDiretoriaOuResponsavel(String nomeFuncao) {
            autenticar(OUTRO_USUARIO, usuario(OUTRO_USUARIO_ID, nomeFuncao));

            assertRegra("Somente associados podem solicitar entrada em departamentos.",
                    () -> service.solicitar(DEPARTAMENTO_ID, OUTRO_USUARIO));

            verifyNoInteractions(departamentos, matriculas, solicitacoes);
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"Associado"})
        void deveExigirVinculoFamiliarMesmoQuandoUsuarioNaoTemFuncao(String nomeFuncao) {
            autenticar(ASSOCIADO, usuario(ASSOCIADO_ID, nomeFuncao));

            assertRegra("O associado precisa estar vinculado a uma família.",
                    () -> service.solicitar(DEPARTAMENTO_ID, ASSOCIADO));

            verifyNoInteractions(departamentos, matriculas, solicitacoes);
        }

        @Test
        void deveInformarDepartamentoAusenteNaSolicitacao() {
            autenticar(ASSOCIADO, associado());
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.empty());

            assertAusente("Departamento não encontrado.", () -> service.solicitar(DEPARTAMENTO_ID, ASSOCIADO));

            verifyNoInteractions(matriculas, solicitacoes);
        }

        @Test
        void deveRecusarSolicitacaoParaDepartamentoInativo() {
            autenticar(ASSOCIADO, associado());
            var inativo = departamento();
            inativo.setAtivo(false);
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(inativo));

            assertRegra("Este departamento não está disponível.", () -> service.solicitar(DEPARTAMENTO_ID, ASSOCIADO));

            verifyNoInteractions(matriculas, solicitacoes);
        }

        @Test
        void deveRecusarSolicitacaoSeAssociadoJaTemMatriculaAtiva() {
            autenticar(ASSOCIADO, associado());
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento()));
            when(matriculas.existsByUsuario_IdAndDepartamento_IdAndAtivoTrue(ASSOCIADO_ID, DEPARTAMENTO_ID))
                    .thenReturn(true);

            assertRegra("Você já está matriculado neste departamento.",
                    () -> service.solicitar(DEPARTAMENTO_ID, ASSOCIADO));

            verifyNoInteractions(solicitacoes);
        }

        @Test
        void deveRecusarNovaSolicitacaoQuandoJaExistePendente() {
            autenticar(ASSOCIADO, associado());
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento()));
            when(solicitacoes.existsByUsuario_IdAndDepartamento_IdAndStatus(ASSOCIADO_ID, DEPARTAMENTO_ID, PENDENTE))
                    .thenReturn(true);

            assertRegra("Você já possui uma solicitação pendente.",
                    () -> service.solicitar(DEPARTAMENTO_ID, ASSOCIADO));

            verify(solicitacoes, never()).save(any(SolicitacaoDepartamento.class));
        }
    }

    @Nested
    @DisplayName("Consultar solicitações")
    class ConsultarTeste {

        @Test
        void deveListarSolicitacoesDoUsuarioAutenticado() {
            autenticar(ASSOCIADO, associado());
            var encontradas = List.of(solicitacao(PENDENTE), solicitacao(APROVADA));
            when(solicitacoes.findByUsuario_IdOrderByDataSolicitacaoDesc(ASSOCIADO_ID)).thenReturn(encontradas);

            assertEquals(encontradas, service.listarMinhas(ASSOCIADO));
        }

        @Test
        void deveInformarUsuarioAusenteAntesDeConsultarSolicitacoes() {
            when(usuarios.findByEmail(ASSOCIADO)).thenReturn(Optional.empty());

            assertAusente("Usuário não encontrado.", () -> service.listarMinhas(ASSOCIADO));

            verifyNoInteractions(solicitacoes);
        }

        @Test
        void deveImpedirConsultaDeSolicitacoesPorUsuarioInativo() {
            var inativo = associado();
            inativo.setAtivo(false);
            autenticar(ASSOCIADO, inativo);

            assertRegra("Usuário inativo.", () -> service.listarMinhas(ASSOCIADO));

            verifyNoInteractions(solicitacoes);
        }

        @Test
        void deveListarPendenciasPeloIdDoResponsavelAutenticado() {
            autenticar(RESPONSAVEL, responsavel());
            var pendentes = List.of(solicitacao(PENDENTE));
            when(solicitacoes.findByStatusAndDepartamento_ResponsavelDepartamento_IdOrderByDataSolicitacaoDesc(
                    PENDENTE, RESPONSAVEL_ID)).thenReturn(pendentes);

            assertEquals(pendentes, service.listarPendentes(RESPONSAVEL));
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"Associado"})
        void deveRecusarConsultaDePendenciasSemPerfilDeResponsavel(String nomeFuncao) {
            autenticar(ASSOCIADO, usuario(ASSOCIADO_ID, nomeFuncao));

            assertRegra("Somente um responsável de departamento pode consultar pendências.",
                    () -> service.listarPendentes(ASSOCIADO));

            verifyNoInteractions(solicitacoes);
        }

        @Test
        void deveListarSolicitacoesAoResponsavelDoProprioDepartamento() {
            autenticar(RESPONSAVEL, responsavel());
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento()));
            var encontradas = List.of(solicitacao(PENDENTE), solicitacao(RECUSADA));
            when(solicitacoes.findByDepartamento_IdOrderByDataSolicitacaoDesc(DEPARTAMENTO_ID))
                    .thenReturn(encontradas);

            assertEquals(encontradas, service.listarDoDepartamento(DEPARTAMENTO_ID, RESPONSAVEL));
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(ints = {OUTRO_USUARIO_ID})
        void deveRecusarConsultaQuandoDepartamentoEstaSemResponsavelOuVinculadoAOutro(Integer responsavelId) {
            autenticar(RESPONSAVEL, responsavel());
            var departamento = departamento();
            departamento.setResponsavelDepartamento(responsavelId == null
                    ? null : usuario(responsavelId, FUNCAO_RESPONSAVEL));
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));

            assertRegra("Você não é responsável por este departamento.",
                    () -> service.listarDoDepartamento(DEPARTAMENTO_ID, RESPONSAVEL));

            verifyNoInteractions(solicitacoes);
        }

        @Test
        void deveInformarDepartamentoAusenteNaConsulta() {
            autenticar(RESPONSAVEL, responsavel());
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.empty());

            assertAusente("Departamento não encontrado.",
                    () -> service.listarDoDepartamento(DEPARTAMENTO_ID, RESPONSAVEL));

            verifyNoInteractions(solicitacoes);
        }
    }

    @Nested
    @DisplayName("Aprovar ou recusar solicitações")
    class AnalisarTeste {

        @Test
        void deveMatricularAssociadoAntesDeGravarAprovacao() {
            autenticar(RESPONSAVEL, responsavel());
            var pendente = solicitacao(PENDENTE);
            when(solicitacoes.findById(SOLICITACAO_ID)).thenReturn(Optional.of(pendente));
            when(solicitacoes.save(pendente)).thenReturn(pendente);

            var salva = service.aprovar(SOLICITACAO_ID, RESPONSAVEL);

            var matriculaCapturada = ArgumentCaptor.forClass(Matricula.class);
            var ordem = inOrder(matriculaService, solicitacoes);
            ordem.verify(matriculaService).cadastrar(matriculaCapturada.capture(), eq(RESPONSAVEL));
            ordem.verify(solicitacoes).save(pendente);
            var matricula = matriculaCapturada.getValue();
            assertSame(pendente.getUsuario(), matricula.getUsuario());
            assertSame(pendente.getFamilia(), matricula.getFamilia());
            assertSame(pendente.getDepartamento(), matricula.getDepartamento());
            assertNotNull(matricula.getDataInicioMatricula());
            assertTrue(matricula.getAtivo());
            assertSame(pendente, salva);
            assertEquals(APROVADA, salva.getStatus());
        }

        @Test
        void deveRejeitarAprovacaoDeSolicitacaoJaRecusadaSemMatricular() {
            autenticar(RESPONSAVEL, responsavel());
            var recusada = solicitacao(RECUSADA);
            when(solicitacoes.findById(SOLICITACAO_ID)).thenReturn(Optional.of(recusada));

            assertRegra("Somente solicitações pendentes podem ser aprovadas.",
                    () -> service.aprovar(SOLICITACAO_ID, RESPONSAVEL));

            assertEquals(RECUSADA, recusada.getStatus());
            verifyNoInteractions(matriculaService);
            verify(solicitacoes, never()).save(any(SolicitacaoDepartamento.class));
        }

        @Test
        void deveGravarRecusaDeSolicitacaoPendente() {
            autenticar(RESPONSAVEL, responsavel());
            var pendente = solicitacao(PENDENTE);
            when(solicitacoes.findById(SOLICITACAO_ID)).thenReturn(Optional.of(pendente));
            when(solicitacoes.save(pendente)).thenReturn(pendente);

            var salva = service.recusar(SOLICITACAO_ID, RESPONSAVEL);

            assertSame(pendente, salva);
            assertEquals(RECUSADA, salva.getStatus());
            verify(solicitacoes).save(pendente);
            verifyNoInteractions(matriculaService);
        }

        @Test
        void deveRejeitarRecusaDeSolicitacaoJaAprovada() {
            autenticar(RESPONSAVEL, responsavel());
            var aprovada = solicitacao(APROVADA);
            when(solicitacoes.findById(SOLICITACAO_ID)).thenReturn(Optional.of(aprovada));

            assertRegra("Somente solicitações pendentes podem ser recusadas.",
                    () -> service.recusar(SOLICITACAO_ID, RESPONSAVEL));

            assertEquals(APROVADA, aprovada.getStatus());
            verify(solicitacoes, never()).save(any(SolicitacaoDepartamento.class));
        }
    }

    @Nested
    @DisplayName("Cancelar solicitações")
    class CancelarTeste {

        @Test
        void deveCancelarSolicitacaoPendentePeloProprioSolicitante() {
            autenticar(ASSOCIADO, associado());
            var pendente = solicitacao(PENDENTE);
            when(solicitacoes.findById(SOLICITACAO_ID)).thenReturn(Optional.of(pendente));

            service.cancelar(SOLICITACAO_ID, ASSOCIADO);

            assertEquals(CANCELADA, pendente.getStatus());
            verify(solicitacoes).save(pendente);
        }

        @Test
        void deveImpedirCancelamentoDaSolicitacaoPorTerceiro() {
            autenticar(OUTRO_USUARIO, usuario(OUTRO_USUARIO_ID, "Associado"));
            var pendente = solicitacao(PENDENTE);
            when(solicitacoes.findById(SOLICITACAO_ID)).thenReturn(Optional.of(pendente));

            assertRegra("Você não pode cancelar esta solicitação.",
                    () -> service.cancelar(SOLICITACAO_ID, OUTRO_USUARIO));

            assertEquals(PENDENTE, pendente.getStatus());
            verify(solicitacoes, never()).save(any(SolicitacaoDepartamento.class));
        }

        @Test
        void deveImpedirCancelamentoDeSolicitacaoJaProcessada() {
            autenticar(ASSOCIADO, associado());
            var aprovada = solicitacao(APROVADA);
            when(solicitacoes.findById(SOLICITACAO_ID)).thenReturn(Optional.of(aprovada));

            assertRegra("Esta solicitação não pode mais ser cancelada.",
                    () -> service.cancelar(SOLICITACAO_ID, ASSOCIADO));

            assertEquals(APROVADA, aprovada.getStatus());
            verify(solicitacoes, never()).save(any(SolicitacaoDepartamento.class));
        }

        @Test
        void deveInformarSolicitacaoAusenteNoCancelamento() {
            autenticar(ASSOCIADO, associado());
            when(solicitacoes.findById(SOLICITACAO_ID)).thenReturn(Optional.empty());

            assertAusente("Solicitação não encontrada.", () -> service.cancelar(SOLICITACAO_ID, ASSOCIADO));

            verify(solicitacoes, never()).save(any(SolicitacaoDepartamento.class));
        }
    }

    private void autenticar(String email, Usuario usuario) {
        when(usuarios.findByEmail(email)).thenReturn(Optional.of(usuario));
    }

    private static void assertRegra(String mensagem, Executable acao) {
        assertEquals(mensagem, assertThrows(RegraNegocioException.class, acao).getMessage());
    }

    private static void assertAusente(String mensagem, Executable acao) {
        assertEquals(mensagem, assertThrows(RecursoNaoEncontradoException.class, acao).getMessage());
    }

    private static Usuario usuario(int id, String nomeFuncao) {
        var usuario = new Usuario();
        usuario.setId(id);
        usuario.setAtivo(true);
        if (nomeFuncao != null) {
            var funcao = new FuncaoSistema();
            funcao.setNome(nomeFuncao);
            usuario.setFuncaoSistema(funcao);
        }
        return usuario;
    }

    private static Usuario associado() {
        var usuario = usuario(ASSOCIADO_ID, "Associado");
        var familia = new Familia();
        familia.setId(FAMILIA_ID);
        usuario.setFamilia(familia);
        return usuario;
    }

    private static Usuario responsavel() {
        return usuario(RESPONSAVEL_ID, FUNCAO_RESPONSAVEL);
    }

    private static Departamento departamento() {
        var departamento = new Departamento();
        departamento.setId(DEPARTAMENTO_ID);
        departamento.setAtivo(true);
        departamento.setResponsavelDepartamento(responsavel());
        return departamento;
    }

    private static SolicitacaoDepartamento solicitacao(String status) {
        var solicitacao = new SolicitacaoDepartamento();
        var associado = associado();
        solicitacao.setId(SOLICITACAO_ID);
        solicitacao.setUsuario(associado);
        solicitacao.setFamilia(associado.getFamilia());
        solicitacao.setDepartamento(departamento());
        solicitacao.setStatus(status);
        return solicitacao;
    }
}
