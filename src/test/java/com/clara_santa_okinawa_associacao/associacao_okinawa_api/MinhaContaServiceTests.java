package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.conta.MinhaContaRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.conta.MinhaContaSenhaRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncaoSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.AlreadyExistsByEmailException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.MinhaContaValidacaoException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.MinhaContaService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MinhaContaServiceTests {
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final MinhaContaService service = new MinhaContaService(usuarios, encoder);

    @Test
    void consultarRetornaDadosDaContaERejeitaUsuarioSemAcesso() {
        Usuario usuario = usuario();
        when(usuarios.buscarComPermissoes(7)).thenReturn(Optional.of(usuario));

        var resposta = service.consultar(7);

        assertEquals(7, resposta.id());
        assertEquals("Ana", resposta.nome());
        assertEquals("ana@example.com", resposta.email());
        assertEquals("Membro", resposta.funcaoSistema().nome());

        when(usuarios.buscarComPermissoes(8)).thenReturn(Optional.empty());
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ResponseStatusException.class,
                () -> service.consultar(8)).getStatusCode());

        Usuario inativo = usuario();
        inativo.setAtivo(false);
        when(usuarios.buscarComPermissoes(9)).thenReturn(Optional.of(inativo));
        assertEquals(HttpStatus.UNAUTHORIZED, assertThrows(ResponseStatusException.class,
                () -> service.consultar(9)).getStatusCode());
    }

    @Test
    void atualizaDadosSemExigirSenhaQuandoEmailNaoMuda() {
        Usuario usuario = usuario();
        when(usuarios.buscarComPermissoes(7)).thenReturn(Optional.of(usuario));
        when(usuarios.saveAndFlush(any())).thenAnswer(invocacao -> invocacao.getArgument(0));

        var resposta = service.atualizar(7,
                new MinhaContaRequest("  Ana Takara ", " ANA@EXAMPLE.COM ", " 11999999999 ", null));

        assertEquals("Ana Takara", resposta.nome());
        assertEquals("ana@example.com", resposta.email());
        assertEquals("11999999999", resposta.telefone());
        verify(encoder, never()).matches(any(CharSequence.class), any());
        verify(usuarios, never()).existsByEmailIgnoreCaseAndIdNot(any(), any());
    }

    @Test
    void trocaEmailExigeSenhaCorretaERejeitaEmailJaUtilizado() {
        Usuario usuario = usuario();
        when(usuarios.buscarComPermissoes(7)).thenReturn(Optional.of(usuario));
        when(encoder.matches("senha atual", "hash-atual")).thenReturn(true);
        when(usuarios.existsByEmailIgnoreCaseAndIdNot("novo@example.com", 7)).thenReturn(true);

        assertThrows(AlreadyExistsByEmailException.class, () -> service.atualizar(7,
                new MinhaContaRequest("Ana", "novo@example.com", null, "senha atual")));
        verify(usuarios, never()).saveAndFlush(any());

        when(encoder.matches("errada", "hash-atual")).thenReturn(false);
        assertThrows(MinhaContaValidacaoException.class, () -> service.atualizar(7,
                new MinhaContaRequest("Ana", "outro@example.com", null, "errada")));
    }

    @Test
    void trocaSenhaArmazenaHashEConcluiPrimeiroAcesso() {
        Usuario usuario = usuario();
        when(usuarios.buscarComPermissoes(7)).thenReturn(Optional.of(usuario));
        when(encoder.matches("senha atual", "hash-atual")).thenReturn(true);
        when(encoder.matches("NovaSenha123", "hash-atual")).thenReturn(false);
        when(encoder.encode("NovaSenha123")).thenReturn("hash-novo");

        service.alterarSenha(7, new MinhaContaSenhaRequest("senha atual", "NovaSenha123"));

        assertEquals("hash-novo", usuario.getSenha());
        assertFalse(usuario.isPrimeiroAcesso());
        verify(usuarios).saveAndFlush(usuario);
    }

    @Test
    void rejeitaSenhaAtualIncorretaSenhaNovaIgualOuMaiorQueLimiteUtf8() {
        Usuario usuario = usuario();
        when(usuarios.buscarComPermissoes(7)).thenReturn(Optional.of(usuario));

        when(encoder.matches("errada", "hash-atual")).thenReturn(false);
        assertThrows(MinhaContaValidacaoException.class, () -> service.alterarSenha(7,
                new MinhaContaSenhaRequest("errada", "NovaSenha123")));

        String senhaLonga = "é".repeat(37);
        assertTrue(senhaLonga.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72);
        when(encoder.matches("senha atual", "hash-atual")).thenReturn(true);
        assertThrows(MinhaContaValidacaoException.class, () -> service.alterarSenha(7,
                new MinhaContaSenhaRequest("senha atual", senhaLonga)));

        when(encoder.matches("senha atual", "hash-atual")).thenReturn(true);
        assertThrows(MinhaContaValidacaoException.class, () -> service.alterarSenha(7,
                new MinhaContaSenhaRequest("senha atual", "senha atual")));
        verify(usuarios, never()).saveAndFlush(any());
    }

    private static Usuario usuario() {
        Usuario usuario = new Usuario();
        usuario.setId(7);
        usuario.setNome("Ana");
        usuario.setEmail("ana@example.com");
        usuario.setSenha("hash-atual");
        usuario.setTelefone("11900000000");
        usuario.setAtivo(true);
        FuncaoSistema funcao = new FuncaoSistema();
        funcao.setId(3);
        funcao.setNome("Membro");
        usuario.setFuncaoSistema(funcao);
        return usuario;
    }
}
