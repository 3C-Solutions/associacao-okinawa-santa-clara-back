package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.usuario.UsuarioCreateRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.usuario.UsuarioResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Familia;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncaoSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.AlreadyExistsByEmailException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.NotExistsByIdException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FamiliaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FuncaoSistemaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.EmailService;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.UsuarioService;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class UsuarioCadastroTests {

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
    private UsuarioService usuarioService;

    @Test
    @DisplayName("Deve cadastrar o usuário ativo com os vínculos e enviar a senha provisória")
    void deveCadastrarUsuarioComVinculosEEnviarSenhaProvisoria() {
        UsuarioCreateRequest pedido = dados("joao@example.com");
        Familia familia = new Familia();
        familia.setId(2);
        FuncaoSistema funcao = new FuncaoSistema();
        funcao.setId(3);
        List<String> senhasCodificadas = new ArrayList<>();

        Mockito.when(familias.findById(2)).thenReturn(Optional.of(familia));
        Mockito.when(funcoes.findById(3)).thenReturn(Optional.of(funcao));
        Mockito.when(encoder.encode(Mockito.any(CharSequence.class))).thenAnswer(invocacao -> {
            CharSequence senha = invocacao.getArgument(0);
            Assertions.assertTrue(senha.toString().matches("[A-Z0-9]{6}"));
            senhasCodificadas.add(senha.toString());
            return "hash-senha-provisoria";
        });
        Mockito.when(usuarios.save(Mockito.any(Usuario.class))).thenAnswer(invocacao -> {
            Usuario usuario = invocacao.getArgument(0);
            Assertions.assertTrue(usuario.isAtivo());
            Assertions.assertTrue(usuario.isPrimeiroAcesso());
            Assertions.assertTrue(usuario.getDataCriacao() != null);
            Assertions.assertEquals("hash-senha-provisoria", usuario.getSenha());
            usuario.setId(42);
            return usuario;
        });

        UsuarioResponse resposta = usuarioService.cadastrar(pedido);

        Assertions.assertEquals(42, resposta.id());
        Assertions.assertEquals("João da Silva", resposta.nome());
        Assertions.assertEquals("joao@example.com", resposta.email());
        Assertions.assertEquals(2, resposta.familia().id());
        Assertions.assertEquals(3, resposta.funcaoSistema().id());
        Assertions.assertEquals(1, senhasCodificadas.size());
        Mockito.verify(emails).enviarEmail(Mockito.eq("joao@example.com"), Mockito.eq("Senha provisória"),
                Mockito.contains(senhasCodificadas.getFirst()));
    }

    @Test
    @DisplayName("Deve rejeitar e-mail já cadastrado após normalizá-lo")
    void deveRejeitarEmailJaCadastrado() {
        UsuarioCreateRequest pedido = dados(" Joao@Example.com ");
        Mockito.when(usuarios.existsByEmail("joao@example.com")).thenReturn(true);

        Assertions.assertThrows(AlreadyExistsByEmailException.class, () -> usuarioService.cadastrar(pedido));

        Mockito.verify(usuarios, Mockito.never()).save(Mockito.any());
        Mockito.verify(familias, Mockito.never()).findById(Mockito.any());
        Mockito.verify(funcoes, Mockito.never()).findById(Mockito.any());
        Mockito.verify(encoder, Mockito.never()).encode(Mockito.any());
        Mockito.verify(emails, Mockito.never()).enviarEmail(Mockito.any(), Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("Deve rejeitar família inexistente sem salvar nem enviar e-mail")
    void deveRejeitarFamiliaInexistente() {
        UsuarioCreateRequest pedido = dados("joao@example.com");
        Mockito.when(familias.findById(2)).thenReturn(Optional.empty());

        Assertions.assertThrows(NotExistsByIdException.class, () -> usuarioService.cadastrar(pedido));

        Mockito.verify(usuarios, Mockito.never()).save(Mockito.any());
        Mockito.verify(funcoes, Mockito.never()).findById(Mockito.any());
        Mockito.verify(encoder, Mockito.never()).encode(Mockito.any());
        Mockito.verify(emails, Mockito.never()).enviarEmail(Mockito.any(), Mockito.any(), Mockito.any());
    }

    @Test
    @DisplayName("Deve rejeitar função inexistente sem salvar nem enviar e-mail")
    void deveRejeitarFuncaoInexistente() {
        UsuarioCreateRequest pedido = dados("joao@example.com");
        Mockito.when(familias.findById(2)).thenReturn(Optional.of(new Familia()));
        Mockito.when(funcoes.findById(3)).thenReturn(Optional.empty());

        Assertions.assertThrows(NotExistsByIdException.class, () -> usuarioService.cadastrar(pedido));

        Mockito.verify(usuarios, Mockito.never()).save(Mockito.any());
        Mockito.verify(encoder, Mockito.never()).encode(Mockito.any());
        Mockito.verify(emails, Mockito.never()).enviarEmail(Mockito.any(), Mockito.any(), Mockito.any());
    }

    private UsuarioCreateRequest dados(String email) {
        return new UsuarioCreateRequest(2, "João da Silva", email, "11999999999",
                LocalDate.of(1999, 9, 19), 3);
    }
}
