package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.associado.DependenteCreateRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Familia;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncaoSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncionalidadeSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.AlreadyExistsByEmailException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FuncaoSistemaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.DependenteService;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class DependenteServiceTests {
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final FuncaoSistemaRepository funcoes = mock(FuncaoSistemaRepository.class);
    private final EmailService emailService = mock(EmailService.class);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();

    private Familia familia;
    private FuncaoSistema funcaoResponsavel;
    private FuncaoSistema funcaoDependente;
    private DependenteCreateRequest request;

    @BeforeEach
    void preparar() {
        familia = new Familia();
        familia.setId(12);
        familia.setNome("Família de teste");

        funcionalidade("TELA_ASSOCIADO_RESPONSAVEL");
        funcaoResponsavel = new FuncaoSistema();
        funcaoResponsavel.setId(7);
        funcaoResponsavel.getFuncionalidades().add(funcionalidade("TELA_ASSOCIADO_RESPONSAVEL"));

        funcaoDependente = new FuncaoSistema();
        funcaoDependente.setId(9);
        funcaoDependente.getFuncionalidades().add(funcionalidade("TELA_ASSOCIADO_DEPENDENTE"));

        request = new DependenteCreateRequest(
                "  Maria da Silva  ", "  MARIA@EXAMPLE.COM  ", " 11999999999 ",
                LocalDate.of(2015, 5, 10), "filho(a)");
    }

    private FuncionalidadeSistema funcionalidade(String codigo) {
        FuncionalidadeSistema funcionalidade = new FuncionalidadeSistema();
        funcionalidade.setCodigo(codigo);
        return funcionalidade;
    }

    private Usuario responsavel() {
        Usuario responsavel = new Usuario();
        responsavel.setId(3);
        responsavel.setAtivo(true);
        responsavel.setFamilia(familia);
        responsavel.setFuncaoSistema(funcaoResponsavel);
        return responsavel;
    }

    private DependenteService servico(boolean emailHabilitado) {
        return new DependenteService(usuarios, funcoes, encoder, emailService, emailHabilitado);
    }

    @Test
    void cadastraDependenteDerivandoFamiliaEFuncaoDoResponsavel() {
        when(usuarios.findById(3)).thenReturn(Optional.of(responsavel()));
        when(usuarios.existsByEmail("maria@example.com")).thenReturn(false);
        when(funcoes.findAllByFuncionalidadeCodigoOrderByIdAsc("TELA_ASSOCIADO_DEPENDENTE"))
                .thenReturn(List.of(funcaoDependente));
        when(usuarios.save(any(Usuario.class))).thenAnswer(invocacao -> {
            Usuario salvo = invocacao.getArgument(0);
            salvo.setId(42);
            return salvo;
        });

        var resposta = servico(false).cadastrar(3, request);

        assertEquals(42, resposta.id());
        assertEquals("Maria da Silva", resposta.nome());
        assertEquals("Filho(a)", resposta.vinculo());
        verify(emailService, never()).enviarEmail(anyString(), anyString(), anyString());

        var capturado = org.mockito.ArgumentCaptor.forClass(Usuario.class);
        verify(usuarios).save(capturado.capture());
        Usuario dependente = capturado.getValue();
        assertSame(familia, dependente.getFamilia());
        assertSame(funcaoDependente, dependente.getFuncaoSistema());
        assertEquals("maria@example.com", dependente.getEmail());
        assertEquals("11999999999", dependente.getTelefone());
        assertTrue(dependente.getSenha().startsWith("$2"), "a senha deve ser armazenada como hash BCrypt");
        assertTrue(dependente.isAtivo());
    }

    @Test
    void rejeitaEmailJaCadastrado() {
        when(usuarios.findById(3)).thenReturn(Optional.of(responsavel()));
        when(usuarios.existsByEmail("maria@example.com")).thenReturn(true);

        assertThrows(AlreadyExistsByEmailException.class, () -> servico(false).cadastrar(3, request));
        verify(usuarios, never()).save(any());
    }

    @Test
    void rejeitaResponsavelSemPermissao() {
        Usuario semPermissao = responsavel();
        semPermissao.setFuncaoSistema(new FuncaoSistema());
        when(usuarios.findById(3)).thenReturn(Optional.of(semPermissao));

        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> servico(false).cadastrar(3, request));

        assertEquals(HttpStatus.FORBIDDEN, erro.getStatusCode());
        verify(usuarios, never()).save(any());
    }

    @Test
    void rejeitaVinculoForaDaLista() {
        when(usuarios.findById(3)).thenReturn(Optional.of(responsavel()));
        when(usuarios.existsByEmail("maria@example.com")).thenReturn(false);
        DependenteCreateRequest invalido = new DependenteCreateRequest(
                "Maria", "maria@example.com", null, LocalDate.of(2015, 5, 10), "Primo");

        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> servico(false).cadastrar(3, invalido));

        assertEquals(HttpStatus.BAD_REQUEST, erro.getStatusCode());
        verify(usuarios, never()).save(any());
    }

    @Test
    void falhaNoEnvioDeEmailRetornaErroParaDesfazerOCadastro() {
        when(usuarios.findById(3)).thenReturn(Optional.of(responsavel()));
        when(usuarios.existsByEmail("maria@example.com")).thenReturn(false);
        when(funcoes.findAllByFuncionalidadeCodigoOrderByIdAsc("TELA_ASSOCIADO_DEPENDENTE"))
                .thenReturn(List.of(funcaoDependente));
        when(usuarios.save(any(Usuario.class))).thenAnswer(invocacao -> {
            Usuario salvo = invocacao.getArgument(0);
            salvo.setId(42);
            return salvo;
        });
        doThrow(new RuntimeException("SMTP fora do ar"))
                .when(emailService).enviarEmail(anyString(), anyString(), anyString());

        ResponseStatusException erro = assertThrows(ResponseStatusException.class,
                () -> servico(true).cadastrar(3, request));

        assertEquals(HttpStatus.BAD_GATEWAY, erro.getStatusCode());
        verify(emailService).enviarEmail(eq("maria@example.com"), anyString(), anyString());
    }
}
