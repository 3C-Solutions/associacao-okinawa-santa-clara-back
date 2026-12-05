package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.UsuarioDetailsService;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UsuarioDetailsServiceTests {

    @Test
    void carregaPrincipalComIdentidadeEstadoEAutoridadeDoUsuario() {
        UsuarioRepository repository = mock(UsuarioRepository.class);
        Usuario usuario = new Usuario();
        usuario.setId(17);
        usuario.setEmail("ana@example.com");
        usuario.setSenha("hash");
        usuario.setAtivo(true);
        usuario.concluirPrimeiroAcesso();
        when(repository.findByEmail("ana@example.com")).thenReturn(Optional.of(usuario));

        var principal = new UsuarioDetailsService(repository).loadUserByUsername("ana@example.com");

        assertInstanceOf(UsuarioDetailsService.Principal.class, principal);
        var usuarioPrincipal = (UsuarioDetailsService.Principal) principal;
        assertEquals(17, usuarioPrincipal.getId());
        assertFalse(usuarioPrincipal.isPrimeiroAcesso());
        assertEquals("ana@example.com", usuarioPrincipal.getUsername());
        assertEquals("hash", usuarioPrincipal.getPassword());
        assertTrue(usuarioPrincipal.isEnabled());
        assertEquals("USUARIO_AUTENTICADO",
                usuarioPrincipal.getAuthorities().iterator().next().getAuthority());
    }

    @Test
    void falhaComCredenciaisInvalidasQuandoEmailNaoExiste() {
        UsuarioRepository repository = mock(UsuarioRepository.class);
        when(repository.findByEmail("ausente@example.com")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class,
                () -> new UsuarioDetailsService(repository).loadUserByUsername("ausente@example.com"));
    }

    @Test
    void principalDesabilitaContaInativaEIndicaPrimeiroAcesso() {
        UsuarioRepository repository = mock(UsuarioRepository.class);
        Usuario usuario = new Usuario();
        usuario.setEmail("ana@example.com");
        usuario.setSenha("hash");
        usuario.setAtivo(false);
        when(repository.findByEmail("ana@example.com")).thenReturn(Optional.of(usuario));

        var principal = new UsuarioDetailsService(repository).loadUserByUsername("ana@example.com");

        assertFalse(principal.isEnabled());
        assertTrue(((UsuarioDetailsService.Principal) principal).isPrimeiroAcesso());
    }
}
