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
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FamiliaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.MatriculaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.SolicitacaoDepartamentoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.MatriculaService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MatriculaServiceTests {

    private static final int MATRICULA_ID = 10;
    private static final int USUARIO_ID = 20;
    private static final int FAMILIA_ID = 30;
    private static final int DEPARTAMENTO_ID = 40;
    private static final int RESPONSAVEL_ID = 50;
    private static final int DIRETORIA_ID = 60;
    private static final int OUTRO_USUARIO_ID = 77;
    private static final String RESPONSAVEL = "responsavel@teste.com";
    private static final String DIRETORIA = "diretoria@teste.com";
    private static final String OUTRO_USUARIO = "outro@teste.com";
    private static final int VAGAS = 2;
    private static final LocalDate DATA_INICIO = LocalDate.of(2026, 6, 1);

    @Mock
    private MatriculaRepository matriculas;

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private FamiliaRepository familias;

    @Mock
    private DepartamentoRepository departamentos;

    @Mock
    private SolicitacaoDepartamentoRepository solicitacoes;

    @InjectMocks
    private MatriculaService service;

    @Nested
    @DisplayName("Cadastrar matrícula")
    class CadastrarTeste {

        @Test
        void deveExigirIndicadorDeAtivo() {
            var matricula = matriculaValida();
            matricula.setAtivo(null);

            assertRegraSemGravar("Informe se a matrícula está ativa.", () -> service.cadastrar(matricula));
            verifyNoInteractions(usuarios, familias, departamentos);
        }

        @Test
        void deveExigirDataDeInicio() {
            var matricula = matriculaValida();
            matricula.setDataInicioMatricula(null);

            assertRegraSemGravar("Informe a data de início da matrícula.", () -> service.cadastrar(matricula));
            verifyNoInteractions(usuarios, familias, departamentos);
        }

        @Test
        void deveAprovarSolicitacaoPendenteAoCadastrarMatriculaPeloResponsavel() {
            var matricula = matriculaValida();
            var departamento = departamentoComResponsavel();
            configurarVinculos(departamento);
            autenticarResponsavel();
            when(matriculas.save(matricula)).thenReturn(matricula);
            var solicitacao = new SolicitacaoDepartamento();
            solicitacao.setStatus("PENDENTE");
            var pendentes = List.of(solicitacao);
            when(solicitacoes.findByUsuario_IdAndDepartamento_IdAndStatus(USUARIO_ID, DEPARTAMENTO_ID, "PENDENTE"))
                    .thenReturn(pendentes);

            assertSame(matricula, service.cadastrar(matricula, RESPONSAVEL));

            assertEquals("APROVADA", solicitacao.getStatus());
            verify(matriculas).save(matricula);
            verify(solicitacoes).saveAll(pendentes);
        }

        @Test
        void deveRecusarCadastroQuandoUsuarioAutenticadoNaoForEncontrado() {
            when(usuarios.findByEmail(RESPONSAVEL)).thenReturn(Optional.empty());

            assertAusenteSemGravar("Usuário autenticado não encontrado.",
                    () -> service.cadastrar(matriculaValida(), RESPONSAVEL));
            verifyNoInteractions(familias, departamentos, solicitacoes);
        }

        @Test
        void deveRecusarCadastroAutenticadoQuandoDepartamentoNaoForEncontrado() {
            autenticarResponsavel();
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.empty());

            assertAusenteSemGravar("Departamento não encontrado.",
                    () -> service.cadastrar(matriculaValida(), RESPONSAVEL));
            verifyNoInteractions(familias, solicitacoes);
        }

        @Test
        @DisplayName("Deve salvar a matrícula ativa com os vínculos encontrados quando houver vaga")
        void deveCadastrarMatriculaAtiva() {
            var matricula = matriculaValida();
            var usuario = usuario();
            var familia = familia();
            var departamento = departamentoAtivo();
            when(usuarios.findById(USUARIO_ID)).thenReturn(Optional.of(usuario));
            when(familias.findById(FAMILIA_ID)).thenReturn(Optional.of(familia));
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));
            when(matriculas.countByDepartamento_IdAndAtivoTrue(DEPARTAMENTO_ID)).thenReturn(VAGAS - 1L);
            when(matriculas.save(matricula)).thenReturn(matricula);

            assertSame(matricula, service.cadastrar(matricula));

            assertSame(usuario, matricula.getUsuario());
            assertSame(familia, matricula.getFamilia());
            assertSame(departamento, matricula.getDepartamento());
        }

        @Test
        @DisplayName("Deve validar os vínculos e salvar a matrícula inativa sem contar vagas")
        void deveCadastrarMatriculaInativaSemContarVagas() {
            var matricula = matriculaValida();
            matricula.setAtivo(false);
            var departamento = departamentoAtivo();
            departamento.setAtivo(false);
            configurarVinculos(departamento);
            when(matriculas.save(matricula)).thenReturn(matricula);

            assertSame(matricula, service.cadastrar(matricula));

            assertFalse(matricula.getAtivo());
            assertSame(departamento, matricula.getDepartamento());
            verify(usuarios).findById(USUARIO_ID);
            verify(familias).findById(FAMILIA_ID);
            verificarQueNaoContouVagas();
        }

        @Test
        @DisplayName("Deve rejeitar matrícula ativa em departamento inativo")
        void deveRejeitarDepartamentoInativo() {
            var matricula = matriculaValida();
            var departamento = departamentoAtivo();
            departamento.setAtivo(false);
            configurarVinculos(departamento);

            assertRegraSemGravar("Não é possível matricular um usuário em um departamento inativo.",
                    () -> service.cadastrar(matricula));

            verificarQueNaoContouVagas();
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(ints = {0, -1})
        @DisplayName("Deve rejeitar matrícula ativa quando a capacidade é ausente ou menor que um")
        void deveRejeitarCapacidadeInvalida(Integer vagas) {
            var matricula = matriculaValida();
            var departamento = departamentoAtivo();
            departamento.setQuantidadeVagas(vagas);
            configurarVinculos(departamento);

            assertRegraSemGravar("O departamento não possui vagas disponíveis.",
                    () -> service.cadastrar(matricula));

            verificarQueNaoContouVagas();
        }

        @Test
        @DisplayName("Deve rejeitar matrícula quando as vagas já estiverem preenchidas")
        void deveRejeitarDepartamentoLotado() {
            var matricula = matriculaValida();
            configurarVinculos(departamentoAtivo());
            when(matriculas.countByDepartamento_IdAndAtivoTrue(DEPARTAMENTO_ID)).thenReturn((long) VAGAS);

            assertRegraSemGravar("O departamento atingiu o limite máximo de vagas.",
                    () -> service.cadastrar(matricula));
        }

        @Test
        void deveBloquearMatriculaAtivaDuplicada() {
            configurarVinculos(departamentoAtivo());
            when(matriculas.existsByUsuario_IdAndDepartamento_IdAndAtivoTrue(USUARIO_ID, DEPARTAMENTO_ID))
                    .thenReturn(true);

            assertRegraSemGravar("O associado já possui uma matrícula ativa neste departamento.",
                    () -> service.cadastrar(matriculaValida()));

            verificarQueNaoContouVagas();
        }

        @Test
        void deveRejeitarAssociadoInativo() {
            var usuarioInativo = usuario();
            usuarioInativo.setAtivo(false);
            when(usuarios.findById(USUARIO_ID)).thenReturn(Optional.of(usuarioInativo));

            assertRegraSemGravar("Não é possível matricular um associado inativo.",
                    () -> service.cadastrar(matriculaValida()));

            verifyNoInteractions(familias, departamentos);
        }

        @Test
        void deveImpedirMatriculaQuandoUsuarioLogadoNaoForResponsavel() {
            var departamento = departamentoAtivo();
            departamento.setResponsavelDepartamento(usuario());
            var diretoria = new Usuario();
            diretoria.setId(99);
            diretoria.setAtivo(true);
            var funcao = new FuncaoSistema();
            funcao.setNome("Diretoria");
            diretoria.setFuncaoSistema(funcao);
            var email = "diretoria@teste.com";
            when(usuarios.findByEmail(email)).thenReturn(Optional.of(diretoria));
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));

            assertRegraSemGravar("Você não pode matricular associados neste departamento.",
                    () -> service.cadastrar(matriculaValida(), email));

            verifyNoInteractions(matriculas, solicitacoes);
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        @DisplayName("Deve rejeitar usuário ausente ou sem ID")
        void deveExigirUsuarioComId(boolean semUsuario) {
            var matricula = matriculaValida();
            matricula.setUsuario(semUsuario ? null : new Usuario());

            assertRegraSemGravar("É obrigatório informar o usuário da matrícula.",
                    () -> service.cadastrar(matricula));

            verifyNoInteractions(usuarios, familias, departamentos);
        }

        @Test
        @DisplayName("Deve informar quando o usuário não for encontrado")
        void deveRejeitarUsuarioInexistente() {
            when(usuarios.findById(USUARIO_ID)).thenReturn(Optional.empty());

            assertAusenteSemGravar("Usuário não encontrado com o ID: " + USUARIO_ID,
                    () -> service.cadastrar(matriculaValida()));

            verifyNoInteractions(familias, departamentos);
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        @DisplayName("Deve rejeitar família ausente ou sem ID")
        void deveExigirFamiliaComId(boolean semFamilia) {
            var matricula = matriculaValida();
            matricula.setFamilia(semFamilia ? null : new Familia());
            when(usuarios.findById(USUARIO_ID)).thenReturn(Optional.of(usuario()));

            assertRegraSemGravar("É obrigatório informar a família da matrícula.",
                    () -> service.cadastrar(matricula));

            verifyNoInteractions(familias, departamentos);
        }

        @Test
        @DisplayName("Deve informar quando a família não for encontrada")
        void deveRejeitarFamiliaInexistente() {
            when(usuarios.findById(USUARIO_ID)).thenReturn(Optional.of(usuario()));
            when(familias.findById(FAMILIA_ID)).thenReturn(Optional.empty());

            assertAusenteSemGravar("Família não encontrada com o ID: " + FAMILIA_ID,
                    () -> service.cadastrar(matriculaValida()));

            verifyNoInteractions(departamentos);
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        @DisplayName("Deve rejeitar departamento ausente ou sem ID")
        void deveExigirDepartamentoComId(boolean semDepartamento) {
            var matricula = matriculaValida();
            matricula.setDepartamento(semDepartamento ? null : new Departamento());
            when(usuarios.findById(USUARIO_ID)).thenReturn(Optional.of(usuario()));
            when(familias.findById(FAMILIA_ID)).thenReturn(Optional.of(familia()));

            assertRegraSemGravar("É obrigatório informar o departamento da matrícula.",
                    () -> service.cadastrar(matricula));

            verifyNoInteractions(departamentos);
        }

        @Test
        @DisplayName("Deve informar quando o departamento não for encontrado")
        void deveRejeitarDepartamentoInexistente() {
            when(usuarios.findById(USUARIO_ID)).thenReturn(Optional.of(usuario()));
            when(familias.findById(FAMILIA_ID)).thenReturn(Optional.of(familia()));
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.empty());

            assertAusenteSemGravar("Departamento não encontrado com o ID: " + DEPARTAMENTO_ID,
                    () -> service.cadastrar(matriculaValida()));
        }
    }

    @Nested
    @DisplayName("Editar matrícula")
    class EditarTeste {

        @Test
        @DisplayName("Deve atualizar a matrícula e excluir seu próprio ID da contagem de vagas")
        void deveEditarSemContarAPropriaMatricula() {
            var atual = new Matricula();
            atual.setId(MATRICULA_ID);
            atual.setAtivo(false);
            atual.setDataInicioMatricula(DATA_INICIO.minusDays(1));
            var atualizada = matriculaValida();
            var usuario = usuario();
            var familia = familia();
            var departamento = departamentoAtivo();
            when(matriculas.findById(MATRICULA_ID)).thenReturn(Optional.of(atual));
            when(usuarios.findById(USUARIO_ID)).thenReturn(Optional.of(usuario));
            when(familias.findById(FAMILIA_ID)).thenReturn(Optional.of(familia));
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));
            when(matriculas.countByDepartamento_IdAndAtivoTrueAndIdNot(DEPARTAMENTO_ID, MATRICULA_ID))
                    .thenReturn(VAGAS - 1L);
            when(matriculas.save(atual)).thenReturn(atual);

            assertSame(atual, service.editar(MATRICULA_ID, atualizada));

            assertSame(usuario, atual.getUsuario());
            assertSame(familia, atual.getFamilia());
            assertSame(departamento, atual.getDepartamento());
            assertEquals(DATA_INICIO, atual.getDataInicioMatricula());
            assertTrue(atual.getAtivo());
            verify(matriculas, never()).countByDepartamento_IdAndAtivoTrue(any());
        }

        @Test
        @DisplayName("Deve impedir a ativação quando as outras matrículas já ocupam todas as vagas")
        void deveRejeitarAtivacaoEmDepartamentoLotado() {
            var atual = matriculaValida();
            atual.setAtivo(false);
            when(matriculas.findById(MATRICULA_ID)).thenReturn(Optional.of(atual));
            configurarVinculos(departamentoAtivo());
            when(matriculas.countByDepartamento_IdAndAtivoTrueAndIdNot(DEPARTAMENTO_ID, MATRICULA_ID))
                    .thenReturn((long) VAGAS);

            assertRegraSemGravar("O departamento atingiu o limite máximo de vagas.",
                    () -> service.editar(MATRICULA_ID, matriculaValida()));

            assertFalse(atual.getAtivo());
        }

        @Test
        @DisplayName("Deve rejeitar a edição de matrícula inexistente")
        void deveRejeitarEdicaoDeMatriculaInexistente() {
            when(matriculas.findById(MATRICULA_ID)).thenReturn(Optional.empty());

            assertAusenteSemGravar("Matrícula não encontrada com o ID: " + MATRICULA_ID,
                    () -> service.editar(MATRICULA_ID, matriculaValida()));

            verifyNoInteractions(usuarios, familias, departamentos);
        }
    }

    @Nested
    @DisplayName("Consultar matrículas")
    class ConsultarTeste {

        @Test
        void deveListarMatriculasAtivasDoDepartamentoParaDiretoria() {
            when(usuarios.findByEmail(DIRETORIA)).thenReturn(Optional.of(usuarioComIdEFuncao(DIRETORIA_ID, "Diretoria")));
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamentoComResponsavel()));
            var ativas = List.of(matriculaValida());
            when(matriculas.findByDepartamento_IdAndAtivoTrue(DEPARTAMENTO_ID)).thenReturn(ativas);

            assertEquals(ativas, service.listarPorDepartamento(DEPARTAMENTO_ID, DIRETORIA));
        }

        @Test
        void deveListarMatriculasAtivasDoDepartamentoParaSeuResponsavel() {
            autenticarResponsavel();
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamentoComResponsavel()));
            var ativas = List.of(matriculaValida());
            when(matriculas.findByDepartamento_IdAndAtivoTrue(DEPARTAMENTO_ID)).thenReturn(ativas);

            assertEquals(ativas, service.listarPorDepartamento(DEPARTAMENTO_ID, RESPONSAVEL));
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"Responsável de departamento"})
        void deveRecusarConsultaDeMatriculasPorTerceiros(String nomeFuncao) {
            when(usuarios.findByEmail(OUTRO_USUARIO))
                    .thenReturn(Optional.of(usuarioComIdEFuncao(OUTRO_USUARIO_ID, nomeFuncao)));
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamentoComResponsavel()));

            var erro = assertThrows(RegraNegocioException.class,
                    () -> service.listarPorDepartamento(DEPARTAMENTO_ID, OUTRO_USUARIO));

            assertEquals("Você não pode visualizar os associados deste departamento.", erro.getMessage());
            verifyNoInteractions(matriculas);
        }

        @Test
        void deveInformarUsuarioAusenteNaConsultaPorDepartamento() {
            when(usuarios.findByEmail(RESPONSAVEL)).thenReturn(Optional.empty());

            var erro = assertThrows(RecursoNaoEncontradoException.class,
                    () -> service.listarPorDepartamento(DEPARTAMENTO_ID, RESPONSAVEL));

            assertEquals("Usuário não encontrado.", erro.getMessage());
            verifyNoInteractions(departamentos, matriculas);
        }

        @Test
        void deveInformarDepartamentoAusenteNaConsultaDeMatriculas() {
            autenticarResponsavel();
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.empty());

            var erro = assertThrows(RecursoNaoEncontradoException.class,
                    () -> service.listarPorDepartamento(DEPARTAMENTO_ID, RESPONSAVEL));

            assertEquals("Departamento não encontrado.", erro.getMessage());
            verifyNoInteractions(matriculas);
        }

        @Test
        @DisplayName("Deve listar as matrículas encontradas no repositório")
        void deveListarMatriculas() {
            var encontradas = List.of(matriculaValida());
            when(matriculas.findAll()).thenReturn(encontradas);

            assertEquals(encontradas, service.listar());
        }

        @Test
        @DisplayName("Deve retornar a matrícula encontrada pelo ID")
        void deveBuscarMatriculaPorId() {
            var matricula = matriculaValida();
            when(matriculas.findById(MATRICULA_ID)).thenReturn(Optional.of(matricula));

            assertSame(matricula, service.buscarPorId(MATRICULA_ID));
        }

        @Test
        @DisplayName("Deve informar quando a matrícula não for encontrada pelo ID")
        void deveInformarIdInexistente() {
            when(matriculas.findById(MATRICULA_ID)).thenReturn(Optional.empty());

            var erro = assertThrows(RecursoNaoEncontradoException.class,
                    () -> service.buscarPorId(MATRICULA_ID));

            assertEquals("Matrícula não encontrada com o ID: " + MATRICULA_ID, erro.getMessage());
        }
    }

    @Nested
    @DisplayName("Excluir matrícula")
    class ExcluirTeste {

        @Test
        void deveDesativarMatriculaEEncerrarSolicitacaoAprovadaPeloResponsavel() {
            autenticarResponsavel();
            var matricula = matriculaValida();
            when(matriculas.findById(MATRICULA_ID)).thenReturn(Optional.of(matricula));
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamentoComResponsavel()));
            var solicitacao = new SolicitacaoDepartamento();
            solicitacao.setStatus("APROVADA");
            var aprovadas = List.of(solicitacao);
            when(solicitacoes.findByUsuario_IdAndDepartamento_IdAndStatus(USUARIO_ID, DEPARTAMENTO_ID, "APROVADA"))
                    .thenReturn(aprovadas);

            service.excluir(MATRICULA_ID, RESPONSAVEL);

            assertFalse(matricula.getAtivo());
            assertEquals("ENCERRADA", solicitacao.getStatus());
            verify(solicitacoes).saveAll(aprovadas);
            verify(matriculas, never()).delete(any(Matricula.class));
        }

        @Test
        void devePreservarMatriculaQuandoOutroUsuarioSolicitarExclusao() {
            when(usuarios.findByEmail(OUTRO_USUARIO))
                    .thenReturn(Optional.of(usuarioComIdEFuncao(OUTRO_USUARIO_ID, "Responsável de departamento")));
            var matricula = matriculaValida();
            when(matriculas.findById(MATRICULA_ID)).thenReturn(Optional.of(matricula));
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamentoComResponsavel()));

            assertThrows(RegraNegocioException.class, () -> service.excluir(MATRICULA_ID, OUTRO_USUARIO));

            assertTrue(matricula.getAtivo());
            verify(matriculas, never()).delete(any(Matricula.class));
            verifyNoInteractions(solicitacoes);
        }

        @Test
        void deveInformarUsuarioAusenteNaExclusaoAutenticada() {
            when(usuarios.findByEmail(RESPONSAVEL)).thenReturn(Optional.empty());

            var erro = assertThrows(RecursoNaoEncontradoException.class,
                    () -> service.excluir(MATRICULA_ID, RESPONSAVEL));

            assertEquals("Usuário não encontrado.", erro.getMessage());
            verifyNoInteractions(matriculas, departamentos, solicitacoes);
        }

        @Test
        @DisplayName("Deve excluir a matrícula encontrada pelo ID")
        void deveExcluirMatricula() {
            var matricula = matriculaValida();
            when(matriculas.findById(MATRICULA_ID)).thenReturn(Optional.of(matricula));

            service.excluir(MATRICULA_ID);

            verify(matriculas).delete(matricula);
        }

        @Test
        @DisplayName("Deve rejeitar a exclusão quando a matrícula não existir")
        void deveRejeitarExclusaoDeMatriculaInexistente() {
            when(matriculas.findById(MATRICULA_ID)).thenReturn(Optional.empty());

            assertThrows(RecursoNaoEncontradoException.class, () -> service.excluir(MATRICULA_ID));

            verify(matriculas, never()).delete(any(Matricula.class));
        }
    }

    private void assertRegraSemGravar(String mensagem, Executable acao) {
        var erro = assertThrows(RegraNegocioException.class, acao);
        assertEquals(mensagem, erro.getMessage());
        verify(matriculas, never()).save(any(Matricula.class));
    }

    private void assertAusenteSemGravar(String mensagem, Executable acao) {
        var erro = assertThrows(RecursoNaoEncontradoException.class, acao);
        assertEquals(mensagem, erro.getMessage());
        verify(matriculas, never()).save(any(Matricula.class));
    }

    private void verificarQueNaoContouVagas() {
        verify(matriculas, never()).countByDepartamento_IdAndAtivoTrue(any());
        verify(matriculas, never()).countByDepartamento_IdAndAtivoTrueAndIdNot(any(), any());
    }

    private void configurarVinculos(Departamento departamento) {
        when(usuarios.findById(USUARIO_ID)).thenReturn(Optional.of(usuario()));
        when(familias.findById(FAMILIA_ID)).thenReturn(Optional.of(familia()));
        when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));
    }

    private void autenticarResponsavel() {
        var responsavel = usuarioComIdEFuncao(RESPONSAVEL_ID, "Responsável de departamento");
        when(usuarios.findByEmail(RESPONSAVEL)).thenReturn(Optional.of(responsavel));
    }

    private static Matricula matriculaValida() {
        var matricula = new Matricula();
        matricula.setUsuario(usuario());
        matricula.setFamilia(familia());
        matricula.setDepartamento(departamentoAtivo());
        matricula.setDataInicioMatricula(DATA_INICIO);
        matricula.setAtivo(true);
        return matricula;
    }

    private static Usuario usuario() {
        return usuarioComIdEFuncao(USUARIO_ID, null);
    }

    private static Usuario usuarioComIdEFuncao(int id, String nomeFuncao) {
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

    private static Familia familia() {
        var familia = new Familia();
        familia.setId(FAMILIA_ID);
        return familia;
    }

    private static Departamento departamentoAtivo() {
        var departamento = new Departamento();
        departamento.setId(DEPARTAMENTO_ID);
        departamento.setAtivo(true);
        departamento.setQuantidadeVagas(VAGAS);
        return departamento;
    }

    private static Departamento departamentoComResponsavel() {
        var departamento = departamentoAtivo();
        departamento.setResponsavelDepartamento(usuarioComIdEFuncao(RESPONSAVEL_ID, "Responsável de departamento"));
        return departamento;
    }
}
