package com.clara_santa_okinawa_associacao.associacao_okinawa_api.configs;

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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;

@Component
@Profile("dev")
@ConditionalOnProperty(name = "app.bootstrap.associado.enabled", havingValue = "true")
public class AssociadoResponsavelTesteInitializer implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(AssociadoResponsavelTesteInitializer.class);
    private final UsuarioRepository usuarios;
    private final FuncaoSistemaRepository funcoes;
    private final FuncionalidadeSistemaRepository funcionalidades;
    private final FamiliaRepository familias;
    private final EnderecoRepository enderecos;
    private final PasswordEncoder encoder;
    private final Validator validator;
    private final String email;
    private final String senha;

    public AssociadoResponsavelTesteInitializer(
            UsuarioRepository usuarios,
            FuncaoSistemaRepository funcoes,
            FuncionalidadeSistemaRepository funcionalidades,
            FamiliaRepository familias,
            EnderecoRepository enderecos,
            PasswordEncoder encoder,
            Validator validator,
            @Value("${app.bootstrap.associado.email}") String email,
            @Value("${app.bootstrap.associado.password}") String senha) {
        this.usuarios = usuarios;
        this.funcoes = funcoes;
        this.funcionalidades = funcionalidades;
        this.familias = familias;
        this.enderecos = enderecos;
        this.encoder = encoder;
        this.validator = validator;
        this.email = email.trim().toLowerCase(Locale.ROOT);
        this.senha = senha;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!validator.validate(new LoginRequest(email, senha)).isEmpty()
                || senha.length() < 8 || senha.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("Informe APP_BOOTSTRAP_ASSOCIADO_EMAIL válido e "
                    + "APP_BOOTSTRAP_ASSOCIADO_PASSWORD com 8 a 72 bytes.");
        }
        if (usuarios.existsByEmail(email)) {
            log.info("Conta local do associado responsável já cadastrada; dados e permissões preservados.");
            return;
        }

        FuncionalidadeSistema funcionalidade = funcionalidades.findByCodigo("TELA_ASSOCIADO_RESPONSAVEL")
                .orElseGet(() -> {
                    FuncionalidadeSistema nova = new FuncionalidadeSistema();
                    nova.setCodigo("TELA_ASSOCIADO_RESPONSAVEL");
                    nova.setNome("Visão do associado responsável");
                    nova.setDescricao("Consultar os dados da própria família e anuidades");
                    return funcionalidades.save(nova);
                });

        FuncaoSistema funcao = new FuncaoSistema();
        funcao.setNome("Associado responsável - teste local");
        funcao.setDescricao("Perfil criado pela carga inicial do ambiente dev");
        funcao.getFuncionalidades().add(funcionalidade);
        funcao = funcoes.save(funcao);

        Endereco endereco = new Endereco();
        endereco.setRua("Rua de teste do associado responsável");
        endereco.setBairro("Bairro de teste");
        endereco.setCidade("São Paulo");
        endereco.setNumero("0");
        endereco.setUf("SP");
        endereco.setCep("00000000");
        endereco.setComplemento("Dados fictícios para testes locais");
        endereco = enderecos.save(endereco);

        Familia familia = new Familia();
        familia.setNome("Família de teste do associado responsável");
        familia.setEndereco(endereco);
        familia = familias.save(familia);

        Usuario usuario = new Usuario();
        usuario.setNome("Associado responsável de teste");
        usuario.setEmail(email);
        usuario.setSenha(encoder.encode(senha));
        usuario.setTelefone("11999999998");
        usuario.setDataNascimento(LocalDate.of(1990, 1, 1));
        usuario.setFamilia(familia);
        usuario.setAtivo(true);
        usuario.setFuncaoSistema(funcao);
        usuario.setDataCriacao(LocalDateTime.now());
        usuarios.save(usuario);
        log.info("Conta local do associado responsável criada para o ambiente dev.");
    }
}
