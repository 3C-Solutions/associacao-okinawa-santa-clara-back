package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Familia;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncaoSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.NotExistsByIdException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FamiliaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FuncaoSistemaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.EmailService;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.UsuarioService;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTests {

    private static final int USUARIO_ID = 10;
    private static final int USUARIO_AUTENTICADO_ID = 20;
    private static final int FUNCAO_ID = 7;
    private static final List<String> CABECALHO =
            List.of("Nome", "Função", "E-mail", "Telefone", "Família", "Vínculo", "Departamentos", "Situação");

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private FamiliaRepository familias;

    @Mock
    private FuncaoSistemaRepository funcoes;

    @Mock
    private PasswordEncoder encoder;

    @Mock
    private EmailService emails;

    @InjectMocks
    private UsuarioService service;

    @Nested
    @DisplayName("Exportar usuários em XLSX")
    class ExportarXlsxTeste {

        @ParameterizedTest
        @CsvSource({"0, false", "-1, false", "7, true"})
        @DisplayName("Deve rejeitar ID de função inválido ou combinado com o filtro sem função")
        void deveRejeitarFiltroDeFuncaoInvalido(Integer funcaoId, boolean semFuncao) {
            var erro = assertThrows(ResponseStatusException.class,
                    () -> service.exportarXlsx(null, funcaoId, semFuncao));

            assertEquals(HttpStatus.BAD_REQUEST, erro.getStatusCode());
            verifyNoInteractions(usuarios);
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"   "})
        @DisplayName("Deve exportar todos em ordem alfabética quando a busca estiver ausente ou em branco")
        void deveExportarUsuariosOrdenadosComCamposOpcionais(String busca) throws IOException {
            var zelia = usuario("Zélia", funcao(8, null), familia("   "), false);
            var semNome = usuario(null, null, null, false);
            var alvaro = usuario("Álvaro", funcao(FUNCAO_ID, "Coordenação"), familia("Silva"), true);
            alvaro.setEmail("alvaro@example.com");
            alvaro.setTelefone("11987654321");
            when(usuarios.findAll()).thenReturn(List.of(zelia, semNome, alvaro));

            var linhas = lerPlanilha(service.exportarXlsx(busca, null, false));

            assertEquals(List.of(
                    CABECALHO,
                    List.of("", "Sem função", "", "", "", "Família não informada", "Não disponível", "Inativo"),
                    List.of("Álvaro", "Coordenação", "alvaro@example.com", "11987654321",
                            "Silva", "Família Silva", "Não disponível", "Ativo"),
                    List.of("Zélia", "", "", "", "   ", "Família não informada", "Não disponível", "Inativo")
            ), linhas);
        }

        @Test
        @DisplayName("Deve exportar apenas usuários da função solicitada")
        void deveFiltrarPeloIdDaFuncao() throws IOException {
            var ana = usuario("Ana", funcao(FUNCAO_ID, "Coordenação"), null, true);
            var bruno = usuario("Bruno", funcao(8, "Tesouraria"), null, true);
            var clara = usuario("Clara", null, null, true);
            when(usuarios.findAll()).thenReturn(List.of(ana, bruno, clara));

            var linhas = lerPlanilha(service.exportarXlsx(null, FUNCAO_ID, false));

            assertEquals(List.of(
                    CABECALHO,
                    List.of("Ana", "Coordenação", "", "", "", "Família não informada", "Não disponível", "Ativo")
            ), linhas);
        }

        @Test
        @DisplayName("Deve exportar apenas usuários sem função quando o filtro for solicitado")
        void deveFiltrarUsuariosSemFuncao() throws IOException {
            var ana = usuario("Ana", funcao(FUNCAO_ID, "Coordenação"), null, true);
            var clara = usuario("Clara", null, null, true);
            when(usuarios.findAll()).thenReturn(List.of(ana, clara));

            var linhas = lerPlanilha(service.exportarXlsx(null, null, true));

            assertEquals(List.of(
                    CABECALHO,
                    List.of("Clara", "Sem função", "", "", "", "Família não informada", "Não disponível", "Ativo")
            ), linhas);
        }

        @ParameterizedTest
        @ValueSource(strings = {"  ÁLVARO  ", "ARAMOS@EXAMPLE.COM", "987654321", "COORDENAÇÃO", "FAMÍLIA SILVA"})
        @DisplayName("Deve buscar por nome, e-mail, telefone, função e vínculo familiar")
        void deveFiltrarPorBuscaNormalizada(String busca) throws IOException {
            var alvaro = usuario("Álvaro", funcao(FUNCAO_ID, "Coordenação"), familia("Silva"), true);
            alvaro.setEmail("aramos@example.com");
            alvaro.setTelefone("11987654321");
            var bruno = usuario("Bruno", null, null, false);
            var clara = usuario("Clara", funcao(8, "Tesouraria"), familia("   "), true);
            when(usuarios.findAll()).thenReturn(List.of(bruno, clara, alvaro));

            var linhas = lerPlanilha(service.exportarXlsx(busca, null, false));

            assertEquals(List.of(
                    CABECALHO,
                    List.of("Álvaro", "Coordenação", "aramos@example.com", "11987654321",
                            "Silva", "Família Silva", "Não disponível", "Ativo")
            ), linhas);
        }

        @Test
        @DisplayName("Deve exportar somente o cabeçalho quando a busca não encontrar usuários")
        void deveExportarCabecalhoSemResultados() throws IOException {
            var ana = usuario("Ana", null, null, true);
            when(usuarios.findAll()).thenReturn(List.of(ana));

            assertEquals(List.of(CABECALHO), lerPlanilha(service.exportarXlsx("Bruno", null, false)));
        }

        private List<List<String>> lerPlanilha(byte[] arquivo) throws IOException {
            try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(arquivo))) {
                var planilha = workbook.getSheet("Usuários");
                assertNotNull(planilha);
                List<List<String>> linhas = new ArrayList<>();
                for (var linha : planilha) {
                    List<String> valores = new ArrayList<>();
                    for (var celula : linha) {
                        valores.add(celula.getStringCellValue());
                    }
                    linhas.add(valores);
                }
                return linhas;
            }
        }
    }

    @Nested
    @DisplayName("Excluir usuário")
    class ExcluirTeste {

        @Test
        @DisplayName("Deve inativar outro usuário e preservar os vínculos")
        void deveInativarUsuarioMantendoVinculos() {
            var funcao = funcao(FUNCAO_ID, "Coordenação");
            var familia = familia("Silva");
            var usuario = usuario("Ana", funcao, familia, true);
            usuario.setId(USUARIO_ID);
            when(usuarios.findById(USUARIO_ID)).thenReturn(Optional.of(usuario));

            service.excluir(USUARIO_ID, USUARIO_AUTENTICADO_ID);

            assertFalse(usuario.isAtivo());
            assertEquals(USUARIO_ID, usuario.getId());
            assertSame(funcao, usuario.getFuncaoSistema());
            assertSame(familia, usuario.getFamilia());
            verify(usuarios).findById(USUARIO_ID);
            verify(usuarios).save(usuario);
            verifyNoMoreInteractions(usuarios);
        }

        @Test
        @DisplayName("Deve bloquear a exclusão da própria conta com HTTP 409")
        void deveBloquearExclusaoDaPropriaConta() {
            var usuario = usuario("Ana", null, null, true);
            when(usuarios.findById(USUARIO_ID)).thenReturn(Optional.of(usuario));

            var erro = assertThrows(ResponseStatusException.class,
                    () -> service.excluir(USUARIO_ID, USUARIO_ID));

            assertEquals(HttpStatus.CONFLICT, erro.getStatusCode());
            assertTrue(usuario.isAtivo());
            verificarQueApenasBuscouUsuario();
        }

        @Test
        @DisplayName("Deve manter o usuário já inativo sem gravar novamente")
        void deveIgnorarExclusaoDeUsuarioInativo() {
            var usuario = usuario("Ana", null, null, false);
            when(usuarios.findById(USUARIO_ID)).thenReturn(Optional.of(usuario));

            service.excluir(USUARIO_ID, USUARIO_AUTENTICADO_ID);

            assertFalse(usuario.isAtivo());
            verificarQueApenasBuscouUsuario();
        }

        @Test
        @DisplayName("Deve informar quando o usuário da exclusão não for encontrado")
        void deveRejeitarUsuarioInexistente() {
            when(usuarios.findById(USUARIO_ID)).thenReturn(Optional.empty());

            var erro = assertThrows(NotExistsByIdException.class,
                    () -> service.excluir(USUARIO_ID, USUARIO_AUTENTICADO_ID));

            assertEquals("Usuário não encontrado " + USUARIO_ID, erro.getMessage());
            verificarQueApenasBuscouUsuario();
        }

        private void verificarQueApenasBuscouUsuario() {
            verify(usuarios).findById(USUARIO_ID);
            verifyNoMoreInteractions(usuarios);
        }
    }

    private static Usuario usuario(String nome, FuncaoSistema funcao, Familia familia, boolean ativo) {
        var usuario = new Usuario();
        usuario.setNome(nome);
        usuario.setFuncaoSistema(funcao);
        usuario.setFamilia(familia);
        usuario.setAtivo(ativo);
        return usuario;
    }

    private static FuncaoSistema funcao(int id, String nome) {
        var funcao = new FuncaoSistema();
        funcao.setId(id);
        funcao.setNome(nome);
        return funcao;
    }

    private static Familia familia(String nome) {
        var familia = new Familia();
        familia.setNome(nome);
        return familia;
    }
}
