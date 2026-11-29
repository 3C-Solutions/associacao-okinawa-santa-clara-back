package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.components.PermissoesJwtConverter;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.configs.JwtConfig;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.configs.SecurityConfig;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.controllers.AssociadoResponsavelController;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.associado.AssociadoResponsavelResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncionalidadeSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncaoSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.GlobalExceptionHandler;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.AssociadoResponsavelService;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.DependenteService;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.TokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = AssociadoResponsavelPermissoesTests.TestConfig.class, properties = {
        "app.jwt.secret=MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE=",
        "app.jwt.issuer=associacao-api",
        "app.jwt.expiration-minutes=15"
})
@AutoConfigureMockMvc
class AssociadoResponsavelPermissoesTests {

    @Configuration(proxyBeanMethods = false)
    @TestComponent
    @EnableAutoConfiguration(excludeName = {
            "org.springframework.boot.mail.autoconfigure.MailSenderAutoConfiguration",
            "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
            "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
            "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration"
    })
    @Import({SecurityConfig.class, JwtConfig.class, PermissoesJwtConverter.class,
            TokenService.class, GlobalExceptionHandler.class,
            AssociadoResponsavelController.class})
    static class TestConfig {
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private TokenService tokenService;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    @MockitoBean
    private AssociadoResponsavelService associadoResponsavelService;

    @MockitoBean
    private DependenteService dependenteService;

    private Usuario usuario;

    @BeforeEach
    void prepararUsuario() {
        FuncionalidadeSistema permissao = new FuncionalidadeSistema();
        permissao.setCodigo("TELA_USUARIOS");
        FuncaoSistema funcao = new FuncaoSistema();
        funcao.setId(2);
        funcao.setNome("Diretoria");
        funcao.setDescricao("Administração da associação");
        funcao.getFuncionalidades().add(permissao);
        usuario = new Usuario();
        usuario.setId(1);
        usuario.setNome("João da Silva");
        usuario.setEmail("teste@example.com");
        usuario.setSenha(passwordEncoder.encode("SenhaDeTeste123!"));
        usuario.setAtivo(true);
        usuario.concluirPrimeiroAcesso();
        usuario.setFuncaoSistema(funcao);
        when(usuarioRepository.buscarComPermissoes(1)).thenReturn(Optional.of(usuario));
    }

    @Test
    void visaoDoAssociadoUsaSomenteIdDoTokenEExigePermissaoEspecifica() throws Exception {
        when(associadoResponsavelService.consultar(1))
                .thenReturn(new AssociadoResponsavelResponse(null, List.of(), List.of()));
        String token = tokenService.gerarToken(1, false).accesToken();

        mvc.perform(get("/minha-visao"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/minha-visao").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        adicionarPermissao("TELA_ASSOCIADO_RESPONSAVEL");
        mvc.perform(get("/minha-visao").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.membros").isArray())
                .andExpect(jsonPath("$.anuidades").isArray());
        verify(associadoResponsavelService).consultar(1);
    }

    @Test
    void visaoDoAssociadoAceitaPermissaoDeDependente() throws Exception {
        when(associadoResponsavelService.consultar(1))
                .thenReturn(new AssociadoResponsavelResponse(null, List.of(), List.of()));
        String token = tokenService.gerarToken(1, false).accesToken();

        adicionarPermissao("TELA_ASSOCIADO_DEPENDENTE");
        mvc.perform(get("/minha-visao").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.membros").isArray());
        verify(associadoResponsavelService).consultar(1);
    }

    @Test
    void cadastroDeDependenteExigePermissaoDeResponsavel() throws Exception {
        String token = tokenService.gerarToken(1, false).accesToken();
        String corpo = """
                {"nome":"Maria da Silva","email":"maria@example.com","telefone":"11999999999",
                 "dataNascimento":"10/05/2015","vinculo":"Filho(a)"}
                """;

        adicionarPermissao("TELA_ASSOCIADO_DEPENDENTE");
        mvc.perform(post("/minha-visao/dependentes").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isForbidden());
        verifyNoInteractions(dependenteService);
    }

    @Test
    void cadastroDeDependenteComResponsavelRetornaCriado() throws Exception {
        when(dependenteService.cadastrar(eq(1), any()))
                .thenReturn(new AssociadoResponsavelResponse.MembroFamiliaResponse(
                        42, "Maria da Silva", LocalDate.of(2015, 5, 10), "Filho(a)"));
        String token = tokenService.gerarToken(1, false).accesToken();
        String corpo = """
                {"nome":"Maria da Silva","email":"maria@example.com","telefone":"11999999999",
                 "dataNascimento":"10/05/2015","vinculo":"Filho(a)"}
                """;

        adicionarPermissao("TELA_ASSOCIADO_RESPONSAVEL");
        mvc.perform(post("/minha-visao/dependentes").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.vinculo").value("Filho(a)"));
    }

    private void adicionarPermissao(String codigo) {
        FuncionalidadeSistema permissao = new FuncionalidadeSistema();
        permissao.setCodigo(codigo);
        usuario.getFuncaoSistema().getFuncionalidades().add(permissao);
    }
}
