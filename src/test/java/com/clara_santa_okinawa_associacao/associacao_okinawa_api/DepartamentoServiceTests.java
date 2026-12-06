package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Departamento;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Familia;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Imagem;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RecursoEmUsoException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RecursoNaoEncontradoException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RegraNegocioException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.DepartamentoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FamiliaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.MatriculaRepository;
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

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DepartamentoServiceTests {

    private static final int DEPARTAMENTO_ID = 10;
    private static final int RESPONSAVEL_ID = 20;
    private static final int FAMILIA_ID = 30;
    private static final int IMAGEM_ID = 40;
    private static final String NOME = "Taiko";
    private static final String DIA = "Sábado";
    private static final LocalTime HORARIO = LocalTime.of(14, 0);

    @Mock
    private DepartamentoRepository departamentos;

    @Mock
    private MatriculaRepository matriculas;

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
            var departamento = departamentoValido();
            var responsavel = responsavel();
            var familia = familia();
            when(usuarios.findById(RESPONSAVEL_ID)).thenReturn(Optional.of(responsavel));
            when(familias.findById(FAMILIA_ID)).thenReturn(Optional.of(familia));
            var arquivo = arquivoDeImagem();
            var imagem = imagem();
            when(imagens.cadastrar(arquivo)).thenReturn(imagem);
            when(departamentos.save(departamento)).thenReturn(departamento);

            assertSame(departamento, service.cadastrar(departamento, arquivo));

            assertSame(imagem, departamento.getImagem());
            assertSame(responsavel, departamento.getResponsavelDepartamento());
            assertSame(familia, departamento.getFamilia());
            verify(departamentos).existsByNomeIgnoreCase(NOME);
            verify(departamentos).existsByDiaSemanaIgnoreCaseAndHorarioAndAtivoTrue(DIA, HORARIO);
        }

        @Test
        @DisplayName("Deve cadastrar departamento inativo sem consultar conflito de horário")
        void deveIgnorarHorarioDoDepartamentoInativo() {
            var departamento = departamentoValido();
            departamento.setAtivo(false);
            configurarVinculosExistentes();
            var arquivo = arquivoDeImagem();
            when(imagens.cadastrar(arquivo)).thenReturn(imagem());
            when(departamentos.save(departamento)).thenReturn(departamento);

            assertSame(departamento, service.cadastrar(departamento, arquivo));

            verify(departamentos, never()).existsByDiaSemanaIgnoreCaseAndHorarioAndAtivoTrue(DIA, HORARIO);
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"", "   "})
        @DisplayName("Deve rejeitar nome ausente ou em branco")
        void deveRejeitarNomeInvalido(String nome) {
            var departamento = departamentoValido();
            departamento.setNome(nome);

            assertRegraSemGravar("O nome do departamento é obrigatório.",
                    () -> service.cadastrar(departamento, arquivoDeImagem()));
        }

        @Test
        @DisplayName("Deve rejeitar nome duplicado ao consultar sem os espaços externos")
        void deveRejeitarNomeDuplicado() {
            var departamento = departamentoValido();
            departamento.setNome(" " + NOME + " ");
            when(departamentos.existsByNomeIgnoreCase(NOME)).thenReturn(true);

            assertRegraSemGravar("Já existe um departamento cadastrado com esse nome.",
                    () -> service.cadastrar(departamento, arquivoDeImagem()));
        }

        @Test
        @DisplayName("Deve rejeitar dia e horário já ocupados por outro departamento ativo")
        void deveRejeitarHorarioOcupado() {
            var departamento = departamentoValido();
            when(departamentos.existsByDiaSemanaIgnoreCaseAndHorarioAndAtivoTrue(DIA, HORARIO)).thenReturn(true);

            assertRegraSemGravar("Já existe um departamento ativo cadastrado nesse dia e horário.",
                    () -> service.cadastrar(departamento, arquivoDeImagem()));
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(ints = {0, -1})
        @DisplayName("Deve rejeitar a quantidade de vagas ausente ou menor que um")
        void deveRejeitarQuantidadeDeVagasInvalida(Integer vagas) {
            var departamento = departamentoValido();
            departamento.setQuantidadeVagas(vagas);
            configurarVinculosExistentes();

            assertRegraSemGravar("A quantidade de vagas deve ser maior que zero.",
                    () -> service.cadastrar(departamento, arquivoDeImagem()));
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        @DisplayName("Deve rejeitar responsável ausente ou sem ID")
        void deveExigirResponsavelComId(boolean semResponsavel) {
            var departamento = departamentoValido();
            departamento.setResponsavelDepartamento(semResponsavel ? null : new Usuario());

            assertRegraSemGravar("É obrigatório informar o responsável pelo departamento.",
                    () -> service.cadastrar(departamento, arquivoDeImagem()));

            verifyNoInteractions(usuarios, familias);
        }

        @Test
        @DisplayName("Deve informar quando o responsável não for encontrado")
        void deveRejeitarResponsavelInexistente() {
            var departamento = departamentoValido();
            when(usuarios.findById(RESPONSAVEL_ID)).thenReturn(Optional.empty());

            var erro = assertThrows(RecursoNaoEncontradoException.class,
                    () -> service.cadastrar(departamento, arquivoDeImagem()));

            assertEquals("Responsável não encontrado com o ID: " + RESPONSAVEL_ID, erro.getMessage());
            verificarQueNaoGravou();
            verifyNoInteractions(familias);
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        @DisplayName("Deve rejeitar família ausente ou sem ID")
        void deveExigirFamiliaComId(boolean semFamilia) {
            var departamento = departamentoValido();
            departamento.setFamilia(semFamilia ? null : new Familia());
            when(usuarios.findById(RESPONSAVEL_ID)).thenReturn(Optional.of(responsavel()));

            assertRegraSemGravar("É obrigatório informar a família do departamento.",
                    () -> service.cadastrar(departamento, arquivoDeImagem()));

            verifyNoInteractions(familias);
        }

        @Test
        @DisplayName("Deve informar quando a família não for encontrada")
        void deveRejeitarFamiliaInexistente() {
            var departamento = departamentoValido();
            when(usuarios.findById(RESPONSAVEL_ID)).thenReturn(Optional.of(responsavel()));
            when(familias.findById(FAMILIA_ID)).thenReturn(Optional.empty());

            var erro = assertThrows(RecursoNaoEncontradoException.class,
                    () -> service.cadastrar(departamento, arquivoDeImagem()));

            assertEquals("Família não encontrada com o ID: " + FAMILIA_ID, erro.getMessage());
            verificarQueNaoGravou();
        }
    }

    @Nested
    @DisplayName("Editar departamento")
    class EditarTeste {

        @Test
        @DisplayName("Deve rejeitar a edição de um departamento inexistente")
        void deveRejeitarDepartamentoInexistente() {
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.empty());

            assertThrows(RecursoNaoEncontradoException.class,
                    () -> service.editar(DEPARTAMENTO_ID, departamentoValido(), arquivoDeImagem()));

            verificarQueNaoGravou();
            verifyNoInteractions(usuarios, familias);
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

            assertSame(atual, service.editar(DEPARTAMENTO_ID, atualizado, arquivo));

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

            var editado = service.editar(DEPARTAMENTO_ID, departamentoValido(), arquivo);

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

            var editado = service.editar(DEPARTAMENTO_ID, departamentoValido(), arquivo);

            assertSame(imagem, editado.getImagem());
            verify(imagens, never()).editar(any(), any());
        }

        private void prepararEdicao(Departamento atual) {
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(atual));
            configurarVinculosExistentes();
            when(departamentos.save(atual)).thenReturn(atual);
        }
    }

    @Nested
    @DisplayName("Consultar departamentos")
    class ConsultarTeste {

        @Test
        @DisplayName("Deve listar todos os departamentos")
        void deveListarDepartamentos() {
            var encontrados = List.of(departamentoValido());
            when(departamentos.findAll()).thenReturn(encontrados);

            assertEquals(encontrados, service.listar());
        }

        @Test
        @DisplayName("Deve listar os departamentos ativos na ordem por nome do repositório")
        void deveListarDepartamentosAtivos() {
            var alfa = departamentoValido();
            alfa.setNome("Alfa");
            var ativos = List.of(alfa, departamentoValido());
            when(departamentos.findByAtivoTrueOrderByNomeAsc()).thenReturn(ativos);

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
    @DisplayName("Excluir departamento")
    class ExcluirTeste {

        @Test
        @DisplayName("Deve impedir a exclusão quando há matrícula vinculada")
        void deveBloquearExclusaoComMatricula() {
            var departamento = departamentoValido();
            departamento.setImagem(imagem());
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));
            when(matriculas.existsByDepartamento_Id(DEPARTAMENTO_ID)).thenReturn(true);

            assertThrows(RecursoEmUsoException.class, () -> service.excluir(DEPARTAMENTO_ID));

            verify(departamentos, never()).delete(any(Departamento.class));
            verifyNoInteractions(imagens);
        }

        @Test
        @DisplayName("Deve excluir departamento sem matrícula e sem imagem")
        void deveExcluirSemImagem() {
            var departamento = departamentoValido();
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));

            service.excluir(DEPARTAMENTO_ID);

            verify(departamentos).delete(departamento);
            verifyNoInteractions(imagens);
        }

        @Test
        @DisplayName("Deve solicitar a limpeza da imagem órfã depois de excluir o departamento")
        void deveLimparImagemAposExcluir() {
            var departamento = departamentoValido();
            var imagem = imagem();
            departamento.setImagem(imagem);
            when(departamentos.findById(DEPARTAMENTO_ID)).thenReturn(Optional.of(departamento));

            service.excluir(DEPARTAMENTO_ID);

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

    private static Departamento departamentoValido() {
        var departamento = new Departamento();
        departamento.setNome(NOME);
        departamento.setDiaSemana(DIA);
        departamento.setHorario(HORARIO);
        departamento.setAtivo(true);
        departamento.setQuantidadeVagas(20);
        departamento.setResponsavelDepartamento(responsavel());
        departamento.setFamilia(familia());
        return departamento;
    }

    private static Usuario responsavel() {
        var usuario = new Usuario();
        usuario.setId(RESPONSAVEL_ID);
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
