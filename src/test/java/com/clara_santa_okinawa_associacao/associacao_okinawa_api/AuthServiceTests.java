package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.auth.LoginRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.auth.LoginResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.AuthService;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.TokenService;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.UsuarioDetailsService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;

import java.util.List;

@ExtendWith(MockitoExtension.class)
class AuthServiceTests {

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private TokenService tokenService;

    @Mock
    private UsuarioDetailsService.Principal principal;

    @InjectMocks
    private AuthService authService;

    @Test
    @DisplayName("Deve gerar token para o primeiro acesso")
    void deveGerarTokenParaPrimeiroAcesso() {
        LoginRequest pedido = new LoginRequest("joao@example.com", "SenhaDeTeste123!");
        LoginResponse token = new LoginResponse("token-de-teste", "Bearer", 900, true);
        simularAutenticacao(pedido, true);
        Mockito.when(tokenService.gerarToken(42, true)).thenReturn(token);

        LoginResponse resposta = authService.login(pedido);

        Assertions.assertEquals(token, resposta);
    }

    @Test
    @DisplayName("Deve gerar token para um acesso comum")
    void deveGerarTokenParaAcessoComum() {
        LoginRequest pedido = new LoginRequest("joao@example.com", "SenhaDeTeste123!");
        LoginResponse token = new LoginResponse("token-de-teste", "Bearer", 900, false);
        simularAutenticacao(pedido, false);
        Mockito.when(tokenService.gerarToken(42, false)).thenReturn(token);

        LoginResponse resposta = authService.login(pedido);

        Assertions.assertEquals(token, resposta);
    }

    @Test
    @DisplayName("Deve rejeitar credenciais inválidas sem gerar token")
    void deveRejeitarCredenciaisInvalidasSemGerarToken() {
        LoginRequest pedido = new LoginRequest("joao@example.com", "senha-incorreta");
        Mockito.when(authenticationManager.authenticate(Mockito.any())).thenAnswer(invocacao -> {
            throw new BadCredentialsException("Credenciais inválidas!");
        });

        Assertions.assertThrows(BadCredentialsException.class, () -> authService.login(pedido));

        Mockito.verify(tokenService, Mockito.never()).gerarToken(Mockito.any(), Mockito.anyBoolean());
    }

    @Test
    @DisplayName("Deve rejeitar usuário desativado sem gerar token")
    void deveRejeitarUsuarioDesativadoSemGerarToken() {
        LoginRequest pedido = new LoginRequest("joao@example.com", "SenhaDeTeste123!");
        Mockito.when(authenticationManager.authenticate(Mockito.any())).thenAnswer(invocacao -> {
            throw new DisabledException("Usuário desativado");
        });

        Assertions.assertThrows(DisabledException.class, () -> authService.login(pedido));

        Mockito.verify(tokenService, Mockito.never()).gerarToken(Mockito.any(), Mockito.anyBoolean());
    }

    private void simularAutenticacao(LoginRequest pedido, boolean primeiroAcesso) {
        Mockito.when(principal.getId()).thenReturn(42);
        Mockito.when(principal.isPrimeiroAcesso()).thenReturn(primeiroAcesso);
        Authentication autenticacao = new UsernamePasswordAuthenticationToken(principal, null, List.of());
        Mockito.when(authenticationManager.authenticate(Mockito.any())).thenAnswer(invocacao -> {
            Authentication credenciais = invocacao.getArgument(0);
            Assertions.assertEquals(pedido.email(), credenciais.getPrincipal());
            Assertions.assertEquals(pedido.senha(), credenciais.getCredentials());
            return autenticacao;
        });
    }
}
