package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.configs.UsuarioTesteInitializer;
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
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

@ExtendWith(MockitoExtension.class)
class UsuarioTesteInitializerTests {

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private FuncaoSistemaRepository funcoes;

    @Mock
    private FuncionalidadeSistemaRepository funcionalidades;

    @Mock
    private FamiliaRepository familias;

    @Mock
    private EnderecoRepository enderecos;

    @Mock
    private PasswordEncoder encoder;

    @Mock
    private Validator validator;

    @Test
    @DisplayName("Deve criar a conta ativa com senha codificada, família e permissões")
    void deveCriarContaAtivaComSenhaCodificadaFamiliaEPermissoes() {
        UsuarioTesteInitializer inicializador = inicializador("SenhaLocal123!");
        Mockito.when(validator.validate(Mockito.any(LoginRequest.class))).thenReturn(Set.of());
        Mockito.when(funcionalidades.save(Mockito.any(FuncionalidadeSistema.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));
        Mockito.when(funcoes.save(Mockito.any(FuncaoSistema.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));
        Mockito.when(encoder.encode("SenhaLocal123!")).thenReturn("hash-bcrypt");
        Mockito.when(enderecos.save(Mockito.any(Endereco.class))).thenAnswer(invocacao -> {
            Endereco endereco = invocacao.getArgument(0);
            Assertions.assertTrue(endereco.getRua() != null);
            Assertions.assertTrue(endereco.getBairro() != null);
            Assertions.assertTrue(endereco.getCidade() != null);
            Assertions.assertTrue(endereco.getNumero() != null);
            Assertions.assertTrue(endereco.getUf() != null);
            Assertions.assertTrue(endereco.getCep() != null);
            Assertions.assertTrue(endereco.getComplemento() != null);
            endereco.setId(10);
            return endereco;
        });
        Mockito.when(familias.save(Mockito.any(Familia.class))).thenAnswer(invocacao -> {
            Familia familia = invocacao.getArgument(0);
            Assertions.assertTrue(familia.getNome() != null);
            Assertions.assertEquals(10, familia.getEndereco().getId());
            familia.setId(20);
            return familia;
        });
        Mockito.when(usuarios.save(Mockito.any(Usuario.class))).thenAnswer(invocacao -> {
            Usuario usuario = invocacao.getArgument(0);
            Assertions.assertEquals("swagger@example.com", usuario.getEmail());
            Assertions.assertEquals("hash-bcrypt", usuario.getSenha());
            Assertions.assertTrue(usuario.isAtivo());
            Assertions.assertTrue(usuario.isPrimeiroAcesso());
            Assertions.assertTrue(usuario.getDataCriacao() != null);
            Assertions.assertTrue(usuario.getTelefone() != null && !usuario.getTelefone().isBlank());
            Assertions.assertTrue(usuario.getDataNascimento() != null
                    && usuario.getDataNascimento().isBefore(LocalDate.now()));
            Assertions.assertEquals(20, usuario.getFamilia().getId());

            Set<String> permissoes = new HashSet<>();
            for (FuncionalidadeSistema funcionalidade : usuario.getFuncaoSistema().getFuncionalidades()) {
                permissoes.add(funcionalidade.getCodigo());
            }
            Assertions.assertEquals(Set.of("TELA_USUARIOS", "TELA_FUNCOES_SISTEMA"), permissoes);
            return usuario;
        });

        inicializador.run();

        Mockito.verify(usuarios).save(Mockito.any(Usuario.class));
    }

    @Test
    @DisplayName("Deve preservar uma conta já cadastrada")
    void devePreservarContaJaCadastrada() {
        UsuarioTesteInitializer inicializador = inicializador("SenhaLocal123!");
        Mockito.when(validator.validate(Mockito.any(LoginRequest.class))).thenReturn(Set.of());
        Mockito.when(usuarios.existsByEmail("swagger@example.com")).thenReturn(true);

        inicializador.run();

        Mockito.verify(usuarios, Mockito.never()).save(Mockito.any());
        Mockito.verify(funcoes, Mockito.never()).save(Mockito.any());
        Mockito.verify(funcionalidades, Mockito.never()).findByCodigo(Mockito.any());
        Mockito.verify(funcionalidades, Mockito.never()).save(Mockito.any());
        Mockito.verify(familias, Mockito.never()).save(Mockito.any());
        Mockito.verify(enderecos, Mockito.never()).save(Mockito.any());
        Mockito.verify(encoder, Mockito.never()).encode(Mockito.any());
    }

    @Test
    @DisplayName("Deve reutilizar as permissões já cadastradas")
    void deveReutilizarPermissoesJaCadastradas() {
        UsuarioTesteInitializer inicializador = inicializador("SenhaLocal123!");
        FuncionalidadeSistema usuariosExistente = new FuncionalidadeSistema();
        usuariosExistente.setCodigo("TELA_USUARIOS");
        FuncionalidadeSistema funcoesExistente = new FuncionalidadeSistema();
        funcoesExistente.setCodigo("TELA_FUNCOES_SISTEMA");
        Mockito.when(validator.validate(Mockito.any(LoginRequest.class))).thenReturn(Set.of());
        Mockito.when(funcionalidades.findByCodigo("TELA_USUARIOS")).thenReturn(Optional.of(usuariosExistente));
        Mockito.when(funcionalidades.findByCodigo("TELA_FUNCOES_SISTEMA")).thenReturn(Optional.of(funcoesExistente));
        Mockito.when(funcoes.save(Mockito.any(FuncaoSistema.class))).thenAnswer(invocacao -> {
            FuncaoSistema funcao = invocacao.getArgument(0);
            Assertions.assertTrue(funcao.getFuncionalidades().contains(usuariosExistente));
            Assertions.assertTrue(funcao.getFuncionalidades().contains(funcoesExistente));
            return funcao;
        });

        inicializador.run();

        Mockito.verify(funcionalidades, Mockito.never()).save(Mockito.any());
        Mockito.verify(funcoes).save(Mockito.any(FuncaoSistema.class));
    }

    @Test
    @DisplayName("Deve rejeitar senha curta antes de consultar ou gravar a conta")
    void deveRejeitarSenhaCurtaAntesDeConsultarOuGravarConta() {
        UsuarioTesteInitializer inicializador = inicializador("curta");
        Mockito.when(validator.validate(Mockito.any(LoginRequest.class))).thenReturn(Set.of());

        Assertions.assertThrows(IllegalStateException.class, () -> inicializador.run());

        Mockito.verify(usuarios, Mockito.never()).existsByEmail(Mockito.any());
        Mockito.verify(usuarios, Mockito.never()).save(Mockito.any());
        Mockito.verify(funcoes, Mockito.never()).save(Mockito.any());
        Mockito.verify(funcionalidades, Mockito.never()).findByCodigo(Mockito.any());
        Mockito.verify(funcionalidades, Mockito.never()).save(Mockito.any());
        Mockito.verify(familias, Mockito.never()).save(Mockito.any());
        Mockito.verify(enderecos, Mockito.never()).save(Mockito.any());
        Mockito.verify(encoder, Mockito.never()).encode(Mockito.any());
    }

    private UsuarioTesteInitializer inicializador(String senha) {
        return new UsuarioTesteInitializer(usuarios, funcoes, funcionalidades, familias, enderecos, encoder, validator,
                " Swagger@Example.com ", senha);
    }
}
