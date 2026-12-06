package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.conta.MinhaContaRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.conta.MinhaContaSenhaRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Familia;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncaoSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.AlreadyExistsByEmailException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.MinhaContaValidacaoException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.MinhaContaService;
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
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MinhaContaServiceTests {

    private static final int USUARIO_ID = 10;
    private static final int FUNCAO_ID = 20;
    private static final int FAMILIA_ID = 30;
    private static final String EMAIL_ATUAL = "ana@example.com";
    private static final String EMAIL_NOVO = "ana.novo@example.com";
    private static final String SENHA_ATUAL = "senha-atual-de-teste";
    private static final String HASH_ATUAL = "hash-atual";
    private static final String NOVA_SENHA = "senha-nova-de-teste";
    private static final String HASH_NOVO = "hash-novo";
    private static final String SENHA_ACIMA_DO_LIMITE = "é".repeat(36) + "a";
    private static final LocalDate DATA_NASCIMENTO = LocalDate.of(2000, 4, 15);

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private PasswordEncoder encoder;

    @InjectMocks
    private MinhaContaService service;

    @Nested
    @DisplayName("Consultar conta")
    class ConsultarTeste {

        @Test
        @DisplayName("Deve retornar os dados e vínculos do usuário ativo com função")
        void deveConsultarUsuarioComAcesso() {
            var usuario = usuarioAtivo();
            var familia = new Familia();
            familia.setId(FAMILIA_ID);
            familia.setNome("Silva");
            usuario.setFamilia(familia);
            disponibilizarUsuario(usuario);

            var resposta = service.consultar(USUARIO_ID);

            assertEquals(USUARIO_ID, resposta.id());
            assertEquals("Ana", resposta.nome());
            assertEquals(EMAIL_ATUAL, resposta.email());
            assertEquals("11987654321", resposta.telefone());
            assertEquals(DATA_NASCIMENTO, resposta.dataNascimento());
            assertEquals(FUNCAO_ID, resposta.funcaoSistema().id());
            assertEquals("Diretoria", resposta.funcaoSistema().nome());
            assertEquals(FAMILIA_ID, resposta.familia().id());
            assertEquals("Silva", resposta.familia().nome());
            verificarQueApenasBuscouUsuario();
        }

        @Test
        @DisplayName("Deve retornar HTTP 401 quando o usuário não existir")
        void deveRejeitarUsuarioInexistente() {
            when(usuarios.buscarComPermissoes(USUARIO_ID)).thenReturn(Optional.empty());

            assertAcessoNegado(() -> service.consultar(USUARIO_ID));
        }

        @Test
        @DisplayName("Deve retornar HTTP 401 quando o usuário estiver inativo")
        void deveRejeitarUsuarioInativo() {
            var usuario = usuarioAtivo();
            usuario.setAtivo(false);
            disponibilizarUsuario(usuario);

            assertAcessoNegado(() -> service.consultar(USUARIO_ID));
        }

        @Test
        @DisplayName("Deve retornar HTTP 401 quando o usuário ativo não tiver função")
        void deveRejeitarUsuarioSemFuncao() {
            var usuario = usuarioAtivo();
            usuario.setFuncaoSistema(null);
            disponibilizarUsuario(usuario);

            assertAcessoNegado(() -> service.consultar(USUARIO_ID));
        }

        private void assertAcessoNegado(Executable acao) {
            var erro = assertThrows(ResponseStatusException.class, acao);
            assertEquals(HttpStatus.UNAUTHORIZED, erro.getStatusCode());
            verificarQueApenasBuscouUsuario();
        }

        private void verificarQueApenasBuscouUsuario() {
            verify(usuarios).buscarComPermissoes(USUARIO_ID);
            verifyNoMoreInteractions(usuarios);
            verifyNoInteractions(encoder);
        }
    }

    @Nested
    @DisplayName("Atualizar dados da conta")
    class AtualizarTeste {

        @Test
        @DisplayName("Deve atualizar nome e telefone sem validar senha quando o e-mail é o mesmo")
        void deveAtualizarPerfilSemTrocarEmail() {
            var usuario = usuarioAtivo();
            usuario.setEmail(" ANA@EXAMPLE.COM ");
            disponibilizarUsuario(usuario);
            when(usuarios.saveAndFlush(usuario)).thenReturn(usuario);
            var dados = new MinhaContaRequest(" Ana Silva ", EMAIL_ATUAL, " 11999999999 ", null);

            var resposta = service.atualizar(USUARIO_ID, dados);

            assertEquals("Ana Silva", resposta.nome());
            assertEquals("11999999999", resposta.telefone());
            assertEquals(EMAIL_ATUAL, resposta.email());
            assertEquals(HASH_ATUAL, usuario.getSenha());
            verifyNoInteractions(encoder);
            verify(usuarios, never()).existsByEmailIgnoreCaseAndIdNot(any(), any());
            verify(usuarios).saveAndFlush(usuario);
        }

        @Test
        @DisplayName("Deve salvar o novo e-mail normalizado quando estiver disponível e a senha for correta")
        void deveTrocarEmailComSenhaCorreta() {
            var usuario = usuarioAtivo();
            disponibilizarUsuario(usuario);
            when(encoder.matches(SENHA_ATUAL, HASH_ATUAL)).thenReturn(true);
            when(usuarios.saveAndFlush(usuario)).thenReturn(usuario);
            var dados = new MinhaContaRequest("Ana", " ANA.NOVO@EXAMPLE.COM ", "   ", SENHA_ATUAL);

            var resposta = service.atualizar(USUARIO_ID, dados);

            assertEquals(EMAIL_NOVO, resposta.email());
            assertNull(resposta.telefone());
            assertEquals(HASH_ATUAL, usuario.getSenha());
            verify(usuarios).existsByEmailIgnoreCaseAndIdNot(EMAIL_NOVO, USUARIO_ID);
            verify(usuarios).saveAndFlush(usuario);
        }

        @Test
        @DisplayName("Deve rejeitar a troca para um e-mail já usado por outra conta")
        void deveRejeitarEmailDuplicado() {
            var usuario = usuarioAtivo();
            disponibilizarUsuario(usuario);
            when(encoder.matches(SENHA_ATUAL, HASH_ATUAL)).thenReturn(true);
            when(usuarios.existsByEmailIgnoreCaseAndIdNot(EMAIL_NOVO, USUARIO_ID)).thenReturn(true);
            var dados = new MinhaContaRequest("Ana Silva", EMAIL_NOVO, null, SENHA_ATUAL);

            assertThrows(AlreadyExistsByEmailException.class, () -> service.atualizar(USUARIO_ID, dados));

            verificarPerfilPreservado(usuario);
        }

        @Test
        @DisplayName("Deve rejeitar a troca de e-mail com senha incorreta antes de consultar duplicidade")
        void deveRejeitarTrocaDeEmailComSenhaIncorreta() {
            var usuario = usuarioAtivo();
            disponibilizarUsuario(usuario);
            var dados = new MinhaContaRequest("Ana Silva", EMAIL_NOVO, null, "senha-incorreta");

            assertCodigo("SENHA_ATUAL_INCORRETA", () -> service.atualizar(USUARIO_ID, dados));

            verify(encoder).matches("senha-incorreta", HASH_ATUAL);
            verify(usuarios, never()).existsByEmailIgnoreCaseAndIdNot(any(), any());
            verificarPerfilPreservado(usuario);
        }

        private void verificarPerfilPreservado(Usuario usuario) {
            assertEquals(EMAIL_ATUAL, usuario.getEmail());
            assertEquals("Ana", usuario.getNome());
            assertEquals("11987654321", usuario.getTelefone());
            verify(usuarios, never()).saveAndFlush(any(Usuario.class));
        }
    }

    @Nested
    @DisplayName("Alterar senha")
    class AlterarSenhaTeste {

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"", "   "})
        @DisplayName("Deve rejeitar senha atual ausente ou em branco")
        void deveRejeitarSenhaAtualAusente(String senhaAtual) {
            var usuario = usuarioAtivo();
            disponibilizarUsuario(usuario);
            var dados = new MinhaContaSenhaRequest(senhaAtual, NOVA_SENHA);

            assertCodigo("SENHA_ATUAL_INCORRETA", () -> service.alterarSenha(USUARIO_ID, dados));

            verifyNoInteractions(encoder);
            verificarSenhaPreservada(usuario);
        }

        @Test
        @DisplayName("Deve rejeitar senha atual com 73 bytes em UTF-8 antes de consultar o codificador")
        void deveRejeitarSenhaAtualAcimaDoLimite() {
            var usuario = usuarioAtivo();
            disponibilizarUsuario(usuario);
            var dados = new MinhaContaSenhaRequest(SENHA_ACIMA_DO_LIMITE, NOVA_SENHA);

            assertCodigo("SENHA_ATUAL_INCORRETA", () -> service.alterarSenha(USUARIO_ID, dados));

            verifyNoInteractions(encoder);
            verificarSenhaPreservada(usuario);
        }

        @Test
        @DisplayName("Deve rejeitar a alteração quando a senha atual estiver incorreta")
        void deveRejeitarSenhaAtualIncorreta() {
            var usuario = usuarioAtivo();
            disponibilizarUsuario(usuario);
            var dados = new MinhaContaSenhaRequest("senha-incorreta", NOVA_SENHA);

            assertCodigo("SENHA_ATUAL_INCORRETA", () -> service.alterarSenha(USUARIO_ID, dados));

            verify(encoder).matches("senha-incorreta", HASH_ATUAL);
            verifyNoMoreInteractions(encoder);
            verificarSenhaPreservada(usuario);
        }

        @Test
        @DisplayName("Deve rejeitar nova senha com 73 bytes em UTF-8")
        void deveRejeitarNovaSenhaAcimaDoLimite() {
            var usuario = usuarioAtivo();
            disponibilizarUsuario(usuario);
            when(encoder.matches(SENHA_ATUAL, HASH_ATUAL)).thenReturn(true);
            var dados = new MinhaContaSenhaRequest(SENHA_ATUAL, SENHA_ACIMA_DO_LIMITE);

            assertCodigo("NOVA_SENHA_LONGA", () -> service.alterarSenha(USUARIO_ID, dados));

            verify(encoder).matches(SENHA_ATUAL, HASH_ATUAL);
            verifyNoMoreInteractions(encoder);
            verificarSenhaPreservada(usuario);
        }

        @Test
        @DisplayName("Deve rejeitar nova senha igual à atual")
        void deveRejeitarSenhaIgual() {
            var usuario = usuarioAtivo();
            disponibilizarUsuario(usuario);
            when(encoder.matches(SENHA_ATUAL, HASH_ATUAL)).thenReturn(true);
            var dados = new MinhaContaSenhaRequest(SENHA_ATUAL, SENHA_ATUAL);

            assertCodigo("NOVA_SENHA_IGUAL", () -> service.alterarSenha(USUARIO_ID, dados));

            verificarSenhaPreservada(usuario);
        }

        @Test
        @DisplayName("Deve aceitar senhas de 72 bytes, gravar a nova senha codificada e concluir o primeiro acesso")
        void deveAlterarSenhaNoLimiteDeBytes() {
            var usuario = usuarioAtivo();
            disponibilizarUsuario(usuario);
            var senhaAtual = "é".repeat(36);
            var novaSenha = "ã".repeat(36);
            when(encoder.matches(senhaAtual, HASH_ATUAL)).thenReturn(true);
            when(encoder.encode(novaSenha)).thenReturn(HASH_NOVO);

            service.alterarSenha(USUARIO_ID, new MinhaContaSenhaRequest(senhaAtual, novaSenha));

            assertEquals(HASH_NOVO, usuario.getSenha());
            assertFalse(usuario.isPrimeiroAcesso());
            verify(encoder).matches(novaSenha, HASH_ATUAL);
            verify(usuarios).saveAndFlush(usuario);
        }

        private void verificarSenhaPreservada(Usuario usuario) {
            assertEquals(HASH_ATUAL, usuario.getSenha());
            assertTrue(usuario.isPrimeiroAcesso());
            verify(encoder, never()).encode(any());
            verify(usuarios, never()).saveAndFlush(any(Usuario.class));
        }
    }

    private void disponibilizarUsuario(Usuario usuario) {
        when(usuarios.buscarComPermissoes(USUARIO_ID)).thenReturn(Optional.of(usuario));
    }

    private static void assertCodigo(String codigo, Executable acao) {
        var erro = assertThrows(MinhaContaValidacaoException.class, acao);
        assertEquals(codigo, erro.getCodigo());
    }

    private static Usuario usuarioAtivo() {
        var funcao = new FuncaoSistema();
        funcao.setId(FUNCAO_ID);
        funcao.setNome("Diretoria");

        var usuario = new Usuario();
        usuario.setId(USUARIO_ID);
        usuario.setAtivo(true);
        usuario.setNome("Ana");
        usuario.setEmail(EMAIL_ATUAL);
        usuario.setTelefone("11987654321");
        usuario.setDataNascimento(DATA_NASCIMENTO);
        usuario.setSenha(HASH_ATUAL);
        usuario.setFuncaoSistema(funcao);
        return usuario;
    }
}
