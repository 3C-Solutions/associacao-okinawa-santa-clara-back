package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.configs.AssociadoResponsavelTesteInitializer;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.auth.LoginRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Endereco;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Familia;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncaoSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncionalidadeSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.EnderecoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FamiliaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FuncaoSistemaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FuncionalidadeSistemaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AssociadoResponsavelTesteInitializerTests {
    @Mock private UsuarioRepository usuarios;
    @Mock private FuncaoSistemaRepository funcoes;
    @Mock private FuncionalidadeSistemaRepository funcionalidades;
    @Mock private FamiliaRepository familias;
    @Mock private EnderecoRepository enderecos;
    @Mock private PasswordEncoder encoder;
    @Mock private Validator validator;

    private AssociadoResponsavelTesteInitializer initializer(String senha) {
        when(validator.validate(any(LoginRequest.class))).thenReturn(Set.of());
        return new AssociadoResponsavelTesteInitializer(usuarios, funcoes, funcionalidades, familias,
                enderecos, encoder, validator, " Associado@Example.com ", senha);
    }

    @Test
    void criaContaLocalComPerfilFamiliarEPermissaoUnica() {
        when(usuarios.existsByEmail("associado@example.com")).thenReturn(false);
        when(funcionalidades.findByCodigo("TELA_ASSOCIADO_RESPONSAVEL")).thenReturn(Optional.empty());
        when(funcionalidades.save(any())).thenAnswer(call -> call.getArgument(0));
        when(funcoes.save(any())).thenAnswer(call -> call.getArgument(0));
        when(enderecos.save(any())).thenAnswer(call -> {
            Endereco endereco = call.getArgument(0);
            endereco.setId(11);
            return endereco;
        });
        when(familias.save(any())).thenAnswer(call -> {
            Familia familia = call.getArgument(0);
            familia.setId(12);
            return familia;
        });
        when(encoder.encode("SenhaLocal123!")).thenReturn("hash");

        initializer("SenhaLocal123!").run();

        ArgumentCaptor<Usuario> conta = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(conta.capture());
        assertEquals("associado@example.com", conta.getValue().getEmail());
        assertEquals("hash", conta.getValue().getSenha());
        assertTrue(conta.getValue().isAtivo());
        assertEquals(12, conta.getValue().getFamilia().getId());
        assertEquals(Set.of("TELA_ASSOCIADO_RESPONSAVEL"),
                conta.getValue().getFuncaoSistema().getFuncionalidades().stream()
                        .map(FuncionalidadeSistema::getCodigo).collect(java.util.stream.Collectors.toSet()));
        ArgumentCaptor<FuncaoSistema> perfil = ArgumentCaptor.forClass(FuncaoSistema.class);
        verify(funcoes).save(perfil.capture());
        assertEquals("Associado responsável - teste local", perfil.getValue().getNome());
        verify(enderecos).save(any(Endereco.class));
        verify(familias).save(any(Familia.class));
    }

    @Test
    void preservaContaExistenteSemModificarPermissoesOuSenha() {
        when(usuarios.existsByEmail("associado@example.com")).thenReturn(true);

        initializer("SenhaLocal123!").run();

        verify(usuarios, never()).save(any());
        verifyNoInteractions(funcoes, funcionalidades, familias, enderecos, encoder);
    }

    @Test
    void rejeitaSenhaLongaParaBcryptAntesDeAlterarDados() {
        assertThrows(IllegalStateException.class, () -> initializer("á".repeat(37)).run());
        verifyNoInteractions(usuarios, funcoes, funcionalidades, familias, enderecos, encoder);
    }
}
