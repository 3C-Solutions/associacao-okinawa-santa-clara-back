package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncaoSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncionalidadeSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.UsuarioAutenticadoService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UsuarioAutenticadoServiceTests {

    @Test
    void retornaPermissoesUnicasOrdenadasEFiltraAutoridadesReservadas() {
        UsuarioRepository repository = mock(UsuarioRepository.class);
        Usuario usuario = usuarioAtivo(false);
        usuario.getFuncaoSistema().setFuncionalidades(new HashSet<>(Set.of(
                funcionalidade(1, "TELA_USUARIOS"),
                funcionalidade(2, "TELA_NOTICIAS"),
                funcionalidade(3, "JWT_ACESSO"),
                funcionalidade(4, "JWT_PRIMEIRO_ACESSO"),
                funcionalidade(5, "TELA_USUARIOS"))));
        when(repository.buscarComPermissoes(9)).thenReturn(Optional.of(usuario));

        var contexto = new UsuarioAutenticadoService(repository).consultar(9, false);

        assertEquals(9, contexto.usuario().id());
        assertEquals(List.of("TELA_NOTICIAS", "TELA_USUARIOS"), contexto.permissoes());
        assertFalse(contexto.primeiroAcesso());
    }

    @Test
    void primeiroAcessoNaoExpoePermissoesMesmoSeFuncaoPossuiAcessos() {
        UsuarioRepository repository = mock(UsuarioRepository.class);
        Usuario usuario = usuarioAtivo(true);
        usuario.getFuncaoSistema().setFuncionalidades(Set.of(funcionalidade(1, "TELA_USUARIOS")));
        when(repository.buscarComPermissoes(9)).thenReturn(Optional.of(usuario));

        var contexto = new UsuarioAutenticadoService(repository).consultar(9, true);

        assertEquals(List.of(), contexto.permissoes());
        assertTrue(contexto.primeiroAcesso());
    }

    @Test
    void rejeitaUsuarioAusenteInativoSemFuncaoOuComFinalidadeDivergente() {
        UsuarioRepository repository = mock(UsuarioRepository.class);
        UsuarioAutenticadoService service = new UsuarioAutenticadoService(repository);

        when(repository.buscarComPermissoes(1)).thenReturn(Optional.empty());
        assertUnauthorized(() -> service.consultar(1, false));

        Usuario inativo = usuarioAtivo(false);
        inativo.setAtivo(false);
        when(repository.buscarComPermissoes(2)).thenReturn(Optional.of(inativo));
        assertUnauthorized(() -> service.consultar(2, false));

        Usuario semFuncao = usuarioAtivo(false);
        semFuncao.setFuncaoSistema(null);
        when(repository.buscarComPermissoes(3)).thenReturn(Optional.of(semFuncao));
        assertUnauthorized(() -> service.consultar(3, false));

        when(repository.buscarComPermissoes(4)).thenReturn(Optional.of(usuarioAtivo(false)));
        assertUnauthorized(() -> service.consultar(4, true));
    }

    private static void assertUnauthorized(Runnable acao) {
        assertEquals(HttpStatus.UNAUTHORIZED,
                assertThrows(ResponseStatusException.class, acao::run).getStatusCode());
    }

    private static Usuario usuarioAtivo(boolean primeiroAcesso) {
        Usuario usuario = new Usuario();
        usuario.setId(9);
        usuario.setNome("Ana");
        usuario.setEmail("ana@example.com");
        usuario.setAtivo(true);
        if (!primeiroAcesso) usuario.concluirPrimeiroAcesso();
        FuncaoSistema funcao = new FuncaoSistema();
        funcao.setId(2);
        funcao.setNome("Membro");
        funcao.setFuncionalidades(new HashSet<>());
        usuario.setFuncaoSistema(funcao);
        return usuario;
    }

    private static FuncionalidadeSistema funcionalidade(int id, String codigo) {
        FuncionalidadeSistema funcionalidade = new FuncionalidadeSistema();
        funcionalidade.setId(id);
        funcionalidade.setNome(codigo);
        funcionalidade.setCodigo(codigo);
        return funcionalidade;
    }
}
