package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.auth.UsuarioAutenticadoResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.funcao.sistema.FuncaoSistemaResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncaoSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncionalidadeSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.UsuarioAutenticadoService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioAutenticadoServiceTests {

    private static final int USUARIO_ID = 10;
    private static final int FUNCAO_ID = 20;
    private static final String NOME = "Ana";
    private static final String EMAIL = "ana@example.com";
    private static final String FUNCAO = "Diretoria";
    private static final String DESCRICAO_FUNCAO = "Administração da associação";

    @Mock
    private UsuarioRepository usuarios;

    @InjectMocks
    private UsuarioAutenticadoService service;

    @Nested
    @DisplayName("Validar acesso do usuário")
    class ValidarAcessoTeste {

        @Test
        @DisplayName("Deve retornar HTTP 401 quando o usuário não existir")
        void deveRejeitarUsuarioInexistente() {
            when(usuarios.buscarComPermissoes(USUARIO_ID)).thenReturn(Optional.empty());

            assertAcessoNegado(true);
        }

        @Test
        @DisplayName("Deve retornar HTTP 401 quando o usuário estiver inativo")
        void deveRejeitarUsuarioInativo() {
            var usuario = usuarioAtivoComFuncao();
            usuario.setAtivo(false);
            disponibilizarUsuario(usuario);

            assertAcessoNegado(true);
        }

        @Test
        @DisplayName("Deve retornar HTTP 401 quando o usuário ativo não tiver função")
        void deveRejeitarUsuarioSemFuncao() {
            var usuario = usuarioAtivoComFuncao();
            usuario.setFuncaoSistema(null);
            disponibilizarUsuario(usuario);

            assertAcessoNegado(true);
        }

        @Test
        @DisplayName("Deve rejeitar acesso comum enquanto a conta ainda exige primeiro acesso")
        void deveRejeitarAcessoComumAntesDeConcluirPrimeiroAcesso() {
            disponibilizarUsuario(usuarioAtivoComFuncao());

            assertAcessoNegado(false);
        }

        @Test
        @DisplayName("Deve rejeitar indicação de primeiro acesso quando a conta já o concluiu")
        void deveRejeitarPrimeiroAcessoJaConcluido() {
            var usuario = usuarioAtivoComFuncao();
            usuario.concluirPrimeiroAcesso();
            disponibilizarUsuario(usuario);

            assertAcessoNegado(true);
        }

        private void assertAcessoNegado(boolean primeiroAcesso) {
            var erro = assertThrows(ResponseStatusException.class, () -> service.consultar(USUARIO_ID, primeiroAcesso));
            assertEquals(HttpStatus.UNAUTHORIZED, erro.getStatusCode());
            assertEquals("Usuário sem acesso válido", erro.getReason());
            verify(usuarios).buscarComPermissoes(USUARIO_ID);
            verifyNoMoreInteractions(usuarios);
        }
    }

    @Nested
    @DisplayName("Consultar no primeiro acesso")
    class ConsultarPrimeiroAcessoTeste {

        @Test
        @DisplayName("Deve retornar identificação e função com lista vazia de permissões")
        void deveConsultarPrimeiroAcessoSemPermissoes() {
            disponibilizarUsuario(usuarioAtivoComFuncao("TELA_USUARIOS"));

            var resposta = service.consultar(USUARIO_ID, true);

            assertEquals(identificacaoEsperada(), resposta.usuario());
            assertTrue(resposta.primeiroAcesso());
            assertTrue(resposta.permissoes().isEmpty());
        }
    }

    @Nested
    @DisplayName("Consultar após o primeiro acesso")
    class ConsultarAcessoConcluidoTeste {

        @Test
        @DisplayName("Deve ordenar e deduplicar permissões comuns e filtrar as autoridades reservadas")
        void deveRetornarPermissoesComunsOrdenadasESemDuplicatas() {
            var usuario = usuarioAtivoComFuncao(
                    "TELA_USUARIOS", "JWT_ACESSO", "TELA_FINANCEIRO", "TELA_USUARIOS", "JWT_PRIMEIRO_ACESSO");
            usuario.concluirPrimeiroAcesso();
            disponibilizarUsuario(usuario);

            var resposta = service.consultar(USUARIO_ID, false);

            assertEquals(identificacaoEsperada(), resposta.usuario());
            assertFalse(resposta.primeiroAcesso());
            assertEquals(List.of("TELA_FINANCEIRO", "TELA_USUARIOS"), resposta.permissoes());
        }
    }

    private void disponibilizarUsuario(Usuario usuario) {
        when(usuarios.buscarComPermissoes(USUARIO_ID)).thenReturn(Optional.of(usuario));
    }

    private static UsuarioAutenticadoResponse identificacaoEsperada() {
        return new UsuarioAutenticadoResponse(USUARIO_ID, NOME, EMAIL,
                new FuncaoSistemaResponse(FUNCAO_ID, FUNCAO, DESCRICAO_FUNCAO));
    }

    private static Usuario usuarioAtivoComFuncao(String... codigos) {
        var funcionalidades = new LinkedHashSet<FuncionalidadeSistema>();
        for (String codigo : codigos) {
            var funcionalidade = new FuncionalidadeSistema();
            funcionalidade.setCodigo(codigo);
            funcionalidades.add(funcionalidade);
        }

        var funcao = new FuncaoSistema();
        funcao.setId(FUNCAO_ID);
        funcao.setNome(FUNCAO);
        funcao.setDescricao(DESCRICAO_FUNCAO);
        funcao.setFuncionalidades(funcionalidades);

        var usuario = new Usuario();
        usuario.setId(USUARIO_ID);
        usuario.setNome(NOME);
        usuario.setEmail(EMAIL);
        usuario.setAtivo(true);
        usuario.setFuncaoSistema(funcao);
        return usuario;
    }
}
