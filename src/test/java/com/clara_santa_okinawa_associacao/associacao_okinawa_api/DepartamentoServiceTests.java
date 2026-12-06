package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Departamento;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Familia;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncaoSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Imagem;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RecursoEmUsoException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RecursoNaoEncontradoException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RegraNegocioException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.DepartamentoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FamiliaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.MatriculaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.PagamentoDepartamentoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.SolicitacaoDepartamentoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.DepartamentoService;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.ImagemService;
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
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DepartamentoServiceTests {

    private static final int DEPARTAMENTO_ID = 10;
    private static final int DIRETORIA_ID = 15;
    private static final int RESPONSAVEL_ID = 20;
    private static final int OUTRO_USUARIO_ID = 99;
    private static final int FAMILIA_ID = 30;
    private static final int IMAGEM_ID = 40;
    private static final String DIRETORIA = "diretoria@teste.com";
    private static final String RESPONSAVEL = "responsavel@teste.com";
    private static final String OUTRO_USUARIO = "outro@teste.com";
    private static final String NOME = "Taiko";
    private static final String DIA = "Sábado";
    private static final LocalTime HORARIO = LocalTime.of(14, 0);

    @Mock
    private DepartamentoRepository departamentos;

    @Mock
    private MatriculaRepository matriculas;

    @Mock
    private SolicitacaoDepartamentoRepository solicitacoes;

    @Mock
    private PagamentoDepartamentoRepository pagamentos;

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private FamiliaRepository familias;

    @Mock
    private ImagemService imagens;

    @InjectMocks
    private DepartamentoService service;

    @Nested
    @DisplayName("Cadastrar departamento")
    class CadastrarTeste {

        @Test
        @DisplayName("Deve salvar o departamento com a imagem e os vínculos encontrados")
        void deveCadastrarDepartamento() {
            autenticarDiretoria();
            var departamento = departamentoValido();
            var responsavel = responsavel();
            var familia = familia();
            when(usuarios.findById(RESPONSAVEL_ID)).thenReturn(Optional.of(responsavel));
            when(familias.findById(FAMILIA_ID)).thenReturn(Optional.of(familia));
            var arquivo = arquivoDeImagem();
            var imagem = imagem();
            when(imagens.cadastrar(arquivo)).thenReturn(imagem);
            when(departamentos.save(departamento)).thenReturn(departamento);

            assertSame(departamento, service.cadastrar(departamento, arquivo, DIRETORIA));

            assertSame(imagem, departamento.getImagem());
            assertSame(responsavel, departamento.getResponsavelDepartamento());
            assertSame(familia, departamento.getFamilia());
            verify(departamentos).existsByNomeIgnoreCase(NOME);
            verify(departamentos).existsByDiaSemanaIgnoreCaseAndHorarioAndAtivoTrue(DIA, HORARIO);
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        void deveCadastrarSemImagemQuandoArquivoEstiverAusenteOuVazio(boolean enviarArquivoVazio) {
            autenticarDiretoria();
            var departamento = departamentoValido();
            configurarVinculosExistentes();
            when(departamentos.save(departamento)).thenReturn(departamento);

            var arquivo = enviarArquivoVazio ? new MockMultipartFile("imagem", new byte[0]) : null;
            assertSame(departamento, service.cadastrar(departamento, arquivo, DIRETORIA));
            assertNull(departamento.getImagem());
            verifyNoInteractions(imagens);
        }

        @Test
        void deveImpedirCadastroPorResponsavel() {
            autenticarResponsavel();

            assertRegraSemGravar("Somente a Diretoria pode realizar esta ação.",
                    () -> service.cadastrar(departamentoValido(), null, RESPONSAVEL));
        }

        @Test
        @DisplayName("Deve cadastrar departamento inativo sem consultar conflito de horário")
        void deveIgnorarHorarioDoDepartamentoInativo() {
            autenticarDiretoria();
            var departamento = departamentoValido();
            departamento.setAtivo(false);
            configurarVinculosExistentes();
            var arquivo = arquivoDeImagem();
            when(imagens.cadastrar(arquivo)).thenReturn(imagem());
            when(departamentos.save(departamento)).thenReturn(departamento);

            assertSame(departamento, service.cadastrar(departamento, arquivo, DIRETORIA));

            verify(departamentos, never()).existsByDiaSemanaIgnoreCaseAndHorarioAndAtivoTrue(DIA, HORARIO);
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"", "   "})
        @DisplayName("Deve rejeitar nome ausente ou em branco")
        void deveRejeitarNomeInvalido(String nome) {
            autenticarDiretoria();
            var departamento = departamentoValido();
            departamento.setNome(nome);

            assertRegraSemGravar("O nome do departamento é obrigatório.",
                    () -> service.cadastrar(departamento, arquivoDeImagem(), DIRETORIA));
        }

        @Test
        @DisplayName("Deve rejeitar nome duplicado ao consultar sem os espaços externos")
        void deveRejeitarNomeDuplicado() {
            autenticarDiretoria();
            var departamento = departamentoValido();
            departamento.setNome(" " + NOME + " ");
            when(departamentos.existsByNomeIgnoreCase(NOME)).thenReturn(true);

            assertRegraSemGravar("Já existe um departamento cadastrado com esse nome.",
                    () -> service.cadastrar(departamento, arquivoDeImagem(), DIRETORIA));
        }

        @Test
        @DisplayName("Deve rejeitar dia e horário já ocupados por outro departamento ativo")
        void deveRejeitarHorarioOcupado() {
            autenticarDiretoria();
            var departamento = departamentoValido();
            when(departamentos.existsByDiaSemanaIgnoreCaseAndHorarioAndAtivoTrue(DIA, HORARIO)).thenReturn(true);

            assertRegraSemGravar("Já existe um departamento ativo nesse dia e horário.",
                    () -> service.cadastrar(departamento, arquivoDeImagem(), DIRETORIA));
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"", "   "})
        void deveRejeitarDescricaoInvalida(String descricao) {
            autenticarDiretoria();
            var departamento = departamentoValido();
            departamento.setDescricao(descricao);

            assertRegraSemGravar("A descrição do departamento é obrigatória.",
                    () -> service.cadastrar(departamento, null, DIRETORIA));
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"feriado"})
        void deveRejeitarDiaInvalido(String dia) {
            autenticarDiretoria();
            var departamento = departamentoValido();
            departamento.setDiaSemana(dia);

            assertRegraSemGravar("Informe um dia da semana válido.",
                    () -> service.cadastrar(departamento, null, DIRETORIA));
        }

        @Test
        void deveRejeitarHorarioAusente() {
            autenticarDiretoria();
            var departamento = departamentoValido();
            departamento.setHorario(null);

            assertRegraSemGravar("Informe um horário válido.",
                    () -> service.cadastrar(departamento, null, DIRETORIA));
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        void deveRejeitarMensalidadeAusenteOuNegativa(boolean mensalidadeAusente) {
            autenticarDiretoria();
            var departamento = departamentoValido();
            departamento.setValorMensal(mensalidadeAusente ? null : BigDecimal.valueOf(-1));

            assertRegraSemGravar("A mensalidade não pode ser negativa.",
                    () -> service.cadastrar(departamento, null, DIRETORIA));
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(ints = {0, -1})
        @DisplayName("Deve rejeitar a quantidade de vagas ausente ou menor que um")
        void deveRejeitarQuantidadeDeVagasInvalida(Integer vagas) {
            autenticarDiretoria();
            var departamento = departamentoValido();
            departamento.setQuantidadeVagas(vagas);

            assertRegraSemGravar("O limite de inscritos deve ser maior que zero.",
                    () -> service.cadastrar(departamento, arquivoDeImagem(), DIRETORIA));
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        @DisplayName("Deve rejeitar responsável ausente ou sem ID")
        void deveExigirResponsavelComId(boolean semResponsavel) {
            autenticarDiretoria();
            var departamento = departamentoValido();
            departamento.setResponsavelDepartamento(semResponsavel ? null : new Usuario());

            assertRegraSemGravar("É obrigatório informar o responsável.",
                    () -> service.cadastrar(departamento, arquivoDeImagem(), DIRETORIA));

            verify(usuarios, never()).findById(any());
            verifyNoInteractions(familias);
        }

        @Test
        @DisplayName("Deve informar quando o responsável não for encontrado")
        void deveRejeitarResponsavelInexistente() {
            autenticarDiretoria();
            var departamento = departamentoValido();
            when(usuarios.findById(RESPONSAVEL_ID)).thenReturn(Optional.empty());

            var erro = assertThrows(RecursoNaoEncontradoException.class,
                    () -> service.cadastrar(departamento, arquivoDeImagem(), DIRETORIA));

            assertEquals("Responsável não encontrado.", erro.getMessage());
            verificarQueNaoGravou();
            verifyNoInteractions(familias);
        }

        @Test
        void deveRejeitarResponsavelInativo() {
            autenticarDiretoria();
            var responsavelInativo = responsavel();
            responsavelInativo.setAtivo(false);
            when(usuarios.findById(RESPONSAVEL_ID)).thenReturn(Optional.of(responsavelInativo));

            assertRegraSemGravar("O responsável selecionado está inativo.",
                    () -> service.cadastrar(departamentoValido(), null, DIRETORIA));
            verifyNoInteractions(familias);
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"Associado"})
        void deveRejeitarResponsavelSemPerfilPermitido(String nomeFuncao) {
            autenticarDiretoria();
            when(usuarios.findById(RESPONSAVEL_ID)).thenReturn(Optional.of(usuario(RESPONSAVEL_ID, nomeFuncao)));

            assertRegraSemGravar("O usuário selecionado não pode ser responsável por departamento.",
                    () -> service.cadastrar(departamentoValido(), null, DIRETORIA));
            verifyNoInteractions(familias);
        }

        @Test
        void devePermitirEscolherMembroDaDiretoriaComoResponsavel() {
            autenticarDiretoria();
            var departamento = departamentoValido();
            var diretor = usuario(DIRETORIA_ID, "Diretoria");
            departamento.setResponsavelDepartamento(diretor);
            when(usuarios.findById(DIRETORIA_ID)).thenReturn(Optional.of(diretor));
            when(familias.findById(FAMILIA_ID)).thenReturn(Optional.of(familia()));
            when(departamentos.save(departamento)).thenReturn(departamento);

            assertSame(diretor, service.cadastrar(departamento, null, DIRETORIA).getResponsavelDepartamento());
            verify(departamentos).save(departamento);
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        @DisplayName("Deve rejeitar família ausente ou sem ID")
        void deveExigirFamiliaComId(boolean semFamilia) {
            autenticarDiretoria();
            var departamento = departamentoValido();
            departamento.setFamilia(semFamilia ? null : new Familia());
            when(usuarios.findById(RESPONSAVEL_ID)).thenReturn(Optional.of(responsavel()));

            assertRegraSemGravar("É obrigatório informar a família do departamento.",
                    () -> service.cadastrar(departamento, arquivoDeImagem(), DIRETORIA));

            verifyNoInteractions(familias);
        }

        @Test
        @DisplayName("Deve informar quando a família não for encontrada")
        void deveRejeitarFamiliaInexistente() {
            autenticarDiretoria();
            var departamento = departamentoValido();
            when(usuarios.findById(RESPONSAVEL_ID)).thenReturn(Optional.of(responsavel()));
            when(familias.findById(FAMILIA_ID)).thenReturn(Optional.empty());

            var erro = assertThrows(RecursoNaoEncontradoException.class,
                    () -> service.cadastrar(departamento, arquivoDeImagem(), DIRETORIA));

            assertEquals("Família não encontrada.", erro.getMessage());
            verificarQueNaoGravou();
        }
    }

    @Nested
    @DisplayName("Editar departamento")
    class EditarTeste {

        @Test
        void deveRecusarEdicaoPorOutroResponsavel() {
            when(usuarios.findByEmail(OUTRO_USUARIO))
                    .thenReturn(Optional.of(usuario(OUTRO_USUARIO_ID, "Responsável de departamento")));
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamentoValido()));

            assertRegraSemGravar("Você não tem permissão para editar este departamento.",
                    () -> service.editar(DEPARTAMENTO_ID, departamentoValido(), null, OUTRO_USUARIO));
        }

        @Test
        void devePermitirEdicaoPeloResponsavelPreservandoCamposRestritos() {
            autenticarResponsavel();
            var atual = departamentoValido();
            var responsavelOriginal = atual.getResponsavelDepartamento();
            var familiaOriginal = atual.getFamilia();
            var atualizado = departamentoValido();
            atualizado.setNome("Novo nome");
            atualizado.setResponsavelDepartamento(usuario(OUTRO_USUARIO_ID, "Responsável de departamento"));
            atualizado.setFamilia(new Familia());
            atualizado.setAtivo(false);
            atualizado.setExibirSite(true);
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(atual));
            configurarVinculosExistentes();
            when(departamentos.save(atual)).thenReturn(atual);

            var salvo = service.editar(DEPARTAMENTO_ID, atualizado, null, RESPONSAVEL);

            assertEquals("Novo nome", salvo.getNome());
            assertSame(responsavelOriginal, salvo.getResponsavelDepartamento());
            assertSame(familiaOriginal, salvo.getFamilia());
            assertTrue(salvo.getAtivo());
            assertFalse(salvo.getExibirSite());
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        void deveAplicarPublicacaoSolicitadaPelaDiretoriaApenasSeAtivo(boolean ativo) {
            var atual = departamentoValido();
            var atualizado = departamentoValido();
            atualizado.setAtivo(ativo);
            atualizado.setExibirSite(true);
            prepararEdicao(atual);

            var salvo = service.editar(DEPARTAMENTO_ID, atualizado, null, DIRETORIA);

            assertEquals(Boolean.valueOf(ativo), salvo.getAtivo());
            assertEquals(Boolean.valueOf(ativo), salvo.getExibirSite());
        }

        @Test
        @DisplayName("Deve rejeitar a edição de um departamento inexistente")
        void deveRejeitarDepartamentoInexistente() {
            autenticarDiretoria();
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.empty());

            assertThrows(RecursoNaoEncontradoException.class,
                    () -> service.editar(DEPARTAMENTO_ID, departamentoValido(), arquivoDeImagem(), DIRETORIA));

            verificarQueNaoGravou();
            verify(usuarios, never()).findById(any());
            verifyNoInteractions(familias);
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        @DisplayName("Deve atualizar os dados e manter a imagem com arquivo ausente ou vazio")
        void deveManterImagemAtual(boolean enviarArquivoVazio) {
            var atual = departamentoValido();
            atual.setId(DEPARTAMENTO_ID);
            atual.setNome("Nome anterior");
            var imagem = imagem();
            atual.setImagem(imagem);
            var atualizado = departamentoValido();
            atualizado.setQuantidadeVagas(25);
            var arquivo = enviarArquivoVazio ? new MockMultipartFile("imagem", new byte[0]) : null;
            prepararEdicao(atual);

            assertSame(atual, service.editar(DEPARTAMENTO_ID, atualizado, arquivo, DIRETORIA));

            assertEquals(NOME, atual.getNome());
            assertEquals(25, atual.getQuantidadeVagas());
            assertSame(imagem, atual.getImagem());
            verify(departamentos).existsByNomeIgnoreCaseAndIdNot(NOME, DEPARTAMENTO_ID);
            verify(departamentos).existsByDiaSemanaIgnoreCaseAndHorarioAndAtivoTrueAndIdNot(DIA, HORARIO, DEPARTAMENTO_ID);
            verifyNoInteractions(imagens);
        }

        @Test
        @DisplayName("Deve atualizar a imagem existente quando receber um novo arquivo")
        void deveAtualizarImagemExistente() {
            var atual = departamentoValido();
            var imagem = imagem();
            atual.setImagem(imagem);
            var arquivo = arquivoDeImagem();
            prepararEdicao(atual);

            var editado = service.editar(DEPARTAMENTO_ID, departamentoValido(), arquivo, DIRETORIA);

            assertSame(imagem, editado.getImagem());
            verify(imagens).editar(IMAGEM_ID, arquivo);
            verify(imagens, never()).cadastrar(any());
        }

        @Test
        @DisplayName("Deve cadastrar a imagem quando o departamento ainda estiver sem imagem")
        void deveCadastrarImagemNaEdicao() {
            var atual = departamentoValido();
            var arquivo = arquivoDeImagem();
            var imagem = imagem();
            prepararEdicao(atual);
            when(imagens.cadastrar(arquivo)).thenReturn(imagem);

            var editado = service.editar(DEPARTAMENTO_ID, departamentoValido(), arquivo, DIRETORIA);

            assertSame(imagem, editado.getImagem());
            verify(imagens, never()).editar(any(), any());
        }

        @Test
        void deveBloquearReducaoDoLimiteAbaixoDasMatriculasAtivas() {
            autenticarResponsavel();
            var atual = departamentoValido();
            var atualizado = departamentoValido();
            atualizado.setQuantidadeVagas(2);
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(atual));
            configurarVinculosExistentes();
            when(matriculas.countByDepartamento_IdAndAtivoTrue(DEPARTAMENTO_ID)).thenReturn(3L);

            assertRegraSemGravar("O limite de inscritos não pode ser menor que o total de matrículas ativas (3).",
                    () -> service.editar(DEPARTAMENTO_ID, atualizado, null, RESPONSAVEL));
        }

        private void prepararEdicao(Departamento atual) {
            autenticarDiretoria();
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(atual));
            configurarVinculosExistentes();
            when(departamentos.save(atual)).thenReturn(atual);
        }
    }

    @Nested
    @DisplayName("Consultar departamentos")
    class ConsultarTeste {

        @Test
        void deveInformarQuandoUsuarioAutenticadoNaoForEncontrado() {
            when(usuarios.findByEmail(DIRETORIA)).thenReturn(Optional.empty());

            var erro = assertThrows(RecursoNaoEncontradoException.class, () -> service.listar(DIRETORIA));

            assertEquals("Usuário autenticado não encontrado.", erro.getMessage());
            verifyNoInteractions(departamentos);
        }

        @Test
        void deveListarApenasDepartamentosDoResponsavelLogado() {
            autenticarResponsavel();
            var encontrados = List.of(departamentoValido());
            when(departamentos.findByResponsavelDepartamento_IdOrderByNomeAsc(RESPONSAVEL_ID))
                    .thenReturn(encontrados);

            assertEquals(encontrados, service.listarPorResponsavel(RESPONSAVEL));
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"Associado"})
        void deveRecusarListagemPorResponsavelSemPerfilAdequado(String nomeFuncao) {
            when(usuarios.findByEmail(OUTRO_USUARIO)).thenReturn(Optional.of(usuario(OUTRO_USUARIO_ID, nomeFuncao)));

            var erro = assertThrows(RegraNegocioException.class,
                    () -> service.listarPorResponsavel(OUTRO_USUARIO));

            assertEquals("Somente um responsável de departamento pode realizar esta ação.", erro.getMessage());
            verifyNoInteractions(departamentos);
        }

        @Test
        void deveListarDepartamentosDisponiveisParaUsuarioAtivo() {
            when(usuarios.findByEmail(OUTRO_USUARIO))
                    .thenReturn(Optional.of(usuario(OUTRO_USUARIO_ID, "Associado")));
            var encontrados = List.of(departamentoValido());
            when(departamentos.findByAtivoTrueOrderByNomeAsc()).thenReturn(encontrados);

            assertEquals(encontrados, service.listarDisponiveis(OUTRO_USUARIO));
        }

        @Test
        void deveRecusarConsultaDeDepartamentosDisponiveisParaUsuarioInativo() {
            var inativo = usuario(OUTRO_USUARIO_ID, "Associado");
            inativo.setAtivo(false);
            when(usuarios.findByEmail(OUTRO_USUARIO)).thenReturn(Optional.of(inativo));

            var erro = assertThrows(RegraNegocioException.class,
                    () -> service.listarDisponiveis(OUTRO_USUARIO));

            assertEquals("Usuário inativo não pode consultar departamentos.", erro.getMessage());
            verifyNoInteractions(departamentos);
        }

        @Test
        void deveListarAssociadosParaDiretoriaMesmoSemResponsavelNoDepartamento() {
            autenticarDiretoria();
            var departamento = departamentoValido();
            departamento.setResponsavelDepartamento(null);
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));
            var associados = List.of(usuario(OUTRO_USUARIO_ID, "Associado"));
            when(usuarios.buscarDisponiveisParaMatricula(DEPARTAMENTO_ID)).thenReturn(associados);

            assertEquals(associados, service.listarAssociadosDisponiveis(DEPARTAMENTO_ID, DIRETORIA));
        }

        @Test
        void deveListarAssociadosParaResponsavelDoDepartamento() {
            autenticarResponsavel();
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamentoValido()));
            var associados = List.of(usuario(OUTRO_USUARIO_ID, "Associado"));
            when(usuarios.buscarDisponiveisParaMatricula(DEPARTAMENTO_ID)).thenReturn(associados);

            assertEquals(associados, service.listarAssociadosDisponiveis(DEPARTAMENTO_ID, RESPONSAVEL));
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"Responsável de departamento"})
        void deveRecusarConsultaDeAssociadosPorTerceiros(String nomeFuncao) {
            when(usuarios.findByEmail(OUTRO_USUARIO)).thenReturn(Optional.of(usuario(OUTRO_USUARIO_ID, nomeFuncao)));
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamentoValido()));

            var erro = assertThrows(RegraNegocioException.class,
                    () -> service.listarAssociadosDisponiveis(DEPARTAMENTO_ID, OUTRO_USUARIO));

            assertEquals("Você não pode consultar os associados deste departamento.", erro.getMessage());
            verify(usuarios, never()).buscarDisponiveisParaMatricula(any());
        }

        @Test
        @DisplayName("Deve listar todos os departamentos")
        void deveListarDepartamentos() {
            autenticarDiretoria();
            var encontrados = List.of(departamentoValido());
            when(departamentos.findAll()).thenReturn(encontrados);

            assertEquals(encontrados, service.listar(DIRETORIA));
        }

        @Test
        @DisplayName("Deve listar os departamentos ativos e publicados na ordem por nome do repositório")
        void deveListarDepartamentosAtivos() {
            var alfa = departamentoValido();
            alfa.setNome("Alfa");
            alfa.setExibirSite(true);
            var publicado = departamentoValido();
            publicado.setExibirSite(true);
            var ativos = List.of(alfa, publicado);
            when(departamentos.findByAtivoTrueAndExibirSiteTrueOrderByNomeAsc()).thenReturn(ativos);

            assertEquals(ativos, service.listarAtivos());
        }

        @Test
        @DisplayName("Deve retornar o departamento encontrado pelo ID")
        void deveBuscarPorId() {
            var departamento = departamentoValido();
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));

            assertSame(departamento, service.buscarPorId(DEPARTAMENTO_ID));
        }

        @Test
        @DisplayName("Deve informar quando o departamento não for encontrado pelo ID")
        void deveInformarIdInexistente() {
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.empty());

            var erro = assertThrows(RecursoNaoEncontradoException.class,
                    () -> service.buscarPorId(DEPARTAMENTO_ID));

            assertEquals("Departamento não encontrado com o ID: " + DEPARTAMENTO_ID, erro.getMessage());
        }
    }

    @Nested
    @DisplayName("Alterar estado e publicação do departamento")
    class AlterarEstadoTeste {

        @Test
        void deveReativarDepartamentoQuandoHorarioEstiverLivre() {
            autenticarDiretoria();
            var departamento = departamentoValido();
            departamento.setAtivo(false);
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));
            when(departamentos.save(departamento)).thenReturn(departamento);

            var salvo = service.alterarAtivo(DEPARTAMENTO_ID, true, DIRETORIA);

            assertTrue(salvo.getAtivo());
            assertFalse(salvo.getExibirSite());
            verify(departamentos)
                    .existsByDiaSemanaIgnoreCaseAndHorarioAndAtivoTrueAndIdNot(DIA, HORARIO, DEPARTAMENTO_ID);
        }

        @Test
        void deveImpedirReativacaoComHorarioOcupado() {
            autenticarDiretoria();
            var departamento = departamentoValido();
            departamento.setAtivo(false);
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));
            when(departamentos.existsByDiaSemanaIgnoreCaseAndHorarioAndAtivoTrueAndIdNot(DIA, HORARIO, DEPARTAMENTO_ID))
                    .thenReturn(true);

            assertRegraSemGravar("Já existe um departamento ativo nesse dia e horário.",
                    () -> service.alterarAtivo(DEPARTAMENTO_ID, true, DIRETORIA));
            assertFalse(departamento.getAtivo());
        }

        @Test
        void deveRemoverPublicacaoAoDesativarDepartamento() {
            autenticarDiretoria();
            var departamento = departamentoValido();
            departamento.setExibirSite(true);
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));
            when(departamentos.save(departamento)).thenReturn(departamento);

            var salvo = service.alterarAtivo(DEPARTAMENTO_ID, false, DIRETORIA);

            assertFalse(salvo.getAtivo());
            assertFalse(salvo.getExibirSite());
            verify(departamentos, never())
                    .existsByDiaSemanaIgnoreCaseAndHorarioAndAtivoTrueAndIdNot(DIA, HORARIO, DEPARTAMENTO_ID);
        }

        @Test
        void deveDespublicarDepartamentoSemAlterarEstadoAtivo() {
            autenticarDiretoria();
            var departamento = departamentoValido();
            departamento.setExibirSite(true);
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));
            when(departamentos.save(departamento)).thenReturn(departamento);

            var salvo = service.alterarExibicaoSite(DEPARTAMENTO_ID, false, DIRETORIA);

            assertFalse(salvo.getExibirSite());
            assertTrue(salvo.getAtivo());
        }

        @Test
        void devePublicarDepartamentoAtivoComoDiretoria() {
            autenticarDiretoria();
            var departamento = departamentoValido();
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));
            when(departamentos.save(departamento)).thenReturn(departamento);

            var salvo = service.alterarExibicaoSite(DEPARTAMENTO_ID, true, DIRETORIA);

            assertTrue(salvo.getExibirSite());
            assertTrue(salvo.getAtivo());
            verify(departamentos).save(departamento);
        }

        @Test
        void deveImpedirResponsavelAlterarExibicaoSite() {
            autenticarResponsavel();

            assertRegraSemGravar("Somente a Diretoria pode realizar esta ação.",
                    () -> service.alterarExibicaoSite(DEPARTAMENTO_ID, true, RESPONSAVEL));
        }

        @Test
        void deveImpedirResponsavelAlterarEstadoAtivo() {
            autenticarResponsavel();

            assertRegraSemGravar("Somente a Diretoria pode realizar esta ação.",
                    () -> service.alterarAtivo(DEPARTAMENTO_ID, false, RESPONSAVEL));
        }

        @Test
        void deveImpedirPublicarDepartamentoInativo() {
            autenticarDiretoria();
            var departamento = departamentoValido();
            departamento.setAtivo(false);
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));

            assertRegraSemGravar("Ative o departamento antes de publicá-lo no site.",
                    () -> service.alterarExibicaoSite(DEPARTAMENTO_ID, true, DIRETORIA));
        }
    }

    @Nested
    @DisplayName("Excluir departamento")
    class ExcluirTeste {

        @Test
        @DisplayName("Deve impedir a exclusão quando há matrícula vinculada")
        void deveBloquearExclusaoComMatricula() {
            autenticarDiretoria();
            var departamento = departamentoValido();
            departamento.setImagem(imagem());
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));
            when(matriculas.existsByDepartamento_Id(DEPARTAMENTO_ID)).thenReturn(true);

            assertThrows(RecursoEmUsoException.class, () -> service.excluir(DEPARTAMENTO_ID, DIRETORIA));

            verify(departamentos, never()).delete(any(Departamento.class));
            verifyNoInteractions(imagens);
        }

        @Test
        void deveBloquearExclusaoComSolicitacoes() {
            autenticarDiretoria();
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamentoValido()));
            when(solicitacoes.existsByDepartamento_Id(DEPARTAMENTO_ID)).thenReturn(true);

            assertThrows(RecursoEmUsoException.class, () -> service.excluir(DEPARTAMENTO_ID, DIRETORIA));
            verify(departamentos, never()).delete(any(Departamento.class));
        }

        @Test
        void deveBloquearExclusaoComPagamentos() {
            autenticarDiretoria();
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamentoValido()));
            when(pagamentos.existsByFkDepartamento(DEPARTAMENTO_ID)).thenReturn(true);

            assertThrows(RecursoEmUsoException.class, () -> service.excluir(DEPARTAMENTO_ID, DIRETORIA));
            verify(departamentos, never()).delete(any(Departamento.class));
        }

        @Test
        void deveImpedirExclusaoPorOutroResponsavel() {
            when(usuarios.findByEmail(RESPONSAVEL))
                    .thenReturn(Optional.of(usuario(99, "Responsável de departamento")));
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamentoValido()));

            var erro = assertThrows(RegraNegocioException.class,
                    () -> service.excluir(DEPARTAMENTO_ID, RESPONSAVEL));

            assertEquals("Você não tem permissão para excluir este departamento.", erro.getMessage());
            verify(departamentos, never()).delete(any(Departamento.class));
        }

        @Test
        void devePermitirResponsavelExcluirSeuDepartamentoSemVinculos() {
            autenticarResponsavel();
            var departamento = departamentoValido();
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));

            service.excluir(DEPARTAMENTO_ID, RESPONSAVEL);

            verify(departamentos).delete(departamento);
        }

        @Test
        @DisplayName("Deve excluir departamento sem matrícula e sem imagem")
        void deveExcluirSemImagem() {
            autenticarDiretoria();
            var departamento = departamentoValido();
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));

            service.excluir(DEPARTAMENTO_ID, DIRETORIA);

            verify(departamentos).delete(departamento);
            verify(departamentos, never()).save(any());
            verifyNoInteractions(imagens);
        }

        @Test
        @DisplayName("Deve solicitar a limpeza da imagem órfã depois de excluir o departamento")
        void deveLimparImagemAposExcluir() {
            autenticarDiretoria();
            var departamento = departamentoValido();
            var imagem = imagem();
            departamento.setImagem(imagem);
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));

            service.excluir(DEPARTAMENTO_ID, DIRETORIA);

            var ordem = inOrder(departamentos, imagens);
            ordem.verify(departamentos).delete(departamento);
            ordem.verify(imagens).excluirOrfa(imagem);
        }
    }

    private void assertRegraSemGravar(String mensagem, Executable acao) {
        var erro = assertThrows(RegraNegocioException.class, acao);
        assertEquals(mensagem, erro.getMessage());
        verificarQueNaoGravou();
    }

    private void verificarQueNaoGravou() {
        verify(departamentos, never()).save(any(Departamento.class));
        verifyNoInteractions(imagens);
    }

    private void configurarVinculosExistentes() {
        when(usuarios.findById(RESPONSAVEL_ID)).thenReturn(Optional.of(responsavel()));
        when(familias.findById(FAMILIA_ID)).thenReturn(Optional.of(familia()));
    }

    private void autenticarDiretoria() {
        when(usuarios.findByEmail(DIRETORIA)).thenReturn(Optional.of(usuario(DIRETORIA_ID, "Diretoria")));
    }

    private void autenticarResponsavel() {
        when(usuarios.findByEmail(RESPONSAVEL)).thenReturn(Optional.of(responsavel()));
    }

    private static Departamento departamentoValido() {
        var departamento = new Departamento();
        departamento.setNome(NOME);
        departamento.setDescricao("Aulas de música tradicional");
        departamento.setDiaSemana(DIA);
        departamento.setHorario(HORARIO);
        departamento.setValorMensal(BigDecimal.ZERO);
        departamento.setAtivo(true);
        departamento.setExibirSite(false);
        departamento.setQuantidadeVagas(20);
        departamento.setResponsavelDepartamento(responsavel());
        departamento.setFamilia(familia());
        return departamento;
    }

    private static Usuario responsavel() {
        return usuario(RESPONSAVEL_ID, "Responsável de departamento");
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

    private static Familia familia() {
        var familia = new Familia();
        familia.setId(FAMILIA_ID);
        return familia;
    }

    private static Imagem imagem() {
        var imagem = new Imagem();
        imagem.setId(IMAGEM_ID);
        return imagem;
    }

    private static MockMultipartFile arquivoDeImagem() {
        return new MockMultipartFile("imagem", "departamento.png", "image/png", new byte[]{1});
    }
}
