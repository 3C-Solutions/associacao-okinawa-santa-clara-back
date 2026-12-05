package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.components.FinalidadeToken;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.TokenService;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class TokenServiceTests {

    @Test
    void geraTokenComSubjectIssuerFinalidadeEExpiracaoConfigurados() {
        JwtEncoder encoder = mock(JwtEncoder.class);
        Instant issuedAt = Instant.now();
        when(encoder.encode(any(JwtEncoderParameters.class))).thenReturn(Jwt.withTokenValue("signed-token")
                .header("alg", "HS256")
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plusSeconds(600))
                .claim(FinalidadeToken.CLAIM, FinalidadeToken.PRIMEIRO_ACESSO.name())
                .build());
        var service = new TokenService(encoder, "https://associacao-api.com", 10);

        var resposta = service.gerarToken(42, true);

        assertEquals("signed-token", resposta.accesToken());
        assertEquals("Bearer", resposta.tokenType());
        assertEquals(600, resposta.expiresIn());
        assertTrue(resposta.primeiroAcesso());
        var parametros = org.mockito.ArgumentCaptor.forClass(JwtEncoderParameters.class);
        verify(encoder).encode(parametros.capture());
        var claims = parametros.getValue().getClaims();
        assertEquals("https://associacao-api.com", claims.getIssuer().toString());
        assertEquals("42", claims.getSubject());
        assertEquals(FinalidadeToken.PRIMEIRO_ACESSO.name(),
                claims.getClaim(FinalidadeToken.CLAIM));
        assertEquals(MacAlgorithm.HS256, parametros.getValue().getJwsHeader().getAlgorithm());
        assertEquals(Duration.ofMinutes(10),
                Duration.between(claims.getIssuedAt(), claims.getExpiresAt()));
    }

    @Test
    void tokenDeAcessoNormalNaoMarcaPrimeiroAcesso() {
        JwtEncoder encoder = mock(JwtEncoder.class);
        Instant issuedAt = Instant.now();
        when(encoder.encode(any(JwtEncoderParameters.class))).thenReturn(Jwt.withTokenValue("token")
                .header("alg", "HS256")
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plusSeconds(60))
                .claim(FinalidadeToken.CLAIM, FinalidadeToken.ACESSO.name())
                .build());

        var resposta = new TokenService(encoder, "issuer", 1).gerarToken(7, false);

        assertFalse(resposta.primeiroAcesso());
        verify(encoder).encode(any(JwtEncoderParameters.class));
    }
}
