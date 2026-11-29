package com.clara_santa_okinawa_associacao.associacao_okinawa_api.services;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.associado.AssociadoResponsavelResponse.MembroFamiliaResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.associado.DependenteCreateRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Familia;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncaoSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.AlreadyExistsByEmailException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FuncaoSistemaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.utils.SenhaProvisoriaUtil;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.utils.VinculosFamiliares;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class DependenteService {
    private static final Logger log = LoggerFactory.getLogger(DependenteService.class);
    private static final String PERMISSAO_RESPONSAVEL = "TELA_ASSOCIADO_RESPONSAVEL";
    private static final String PERMISSAO_DEPENDENTE = "TELA_ASSOCIADO_DEPENDENTE";
    private static final int TAMANHO_SENHA = 6;

    private final UsuarioRepository usuarios;
    private final FuncaoSistemaRepository funcoes;
    private final PasswordEncoder encoder;
    private final EmailService emailService;
    private final boolean emailHabilitado;

    public DependenteService(UsuarioRepository usuarios,
                             FuncaoSistemaRepository funcoes,
                             PasswordEncoder encoder,
                             EmailService emailService,
                             @Value("${app.email.enabled:true}") boolean emailHabilitado) {
        this.usuarios = usuarios;
        this.funcoes = funcoes;
        this.encoder = encoder;
        this.emailService = emailService;
        this.emailHabilitado = emailHabilitado;
    }

    @Transactional
    public MembroFamiliaResponse cadastrar(Integer responsavelId, DependenteCreateRequest request) {
        Usuario responsavel = usuarios.findById(responsavelId)
                .filter(Usuario::isAtivo)
                .filter(usuario -> usuario.getFuncaoSistema() != null)
                .filter(usuario -> usuario.getFuncaoSistema().getFuncionalidades().stream()
                        .anyMatch(funcao -> PERMISSAO_RESPONSAVEL.equals(funcao.getCodigo())))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Somente o associado responsável pode cadastrar dependentes"));

        Familia familia = responsavel.getFamilia();
        if (familia == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "O responsável não possui família vinculada");
        }

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (usuarios.existsByEmail(email)) {
            throw new AlreadyExistsByEmailException("Já existe um usuário com este e-mail " + email);
        }

        String vinculo = VinculosFamiliares.normalizar(request.vinculo());
        if (vinculo == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Vínculo familiar inválido");
        }

        FuncaoSistema funcaoDependente = funcoes
                .findAllByFuncionalidadeCodigoOrderByIdAsc(PERMISSAO_DEPENDENTE)
                .stream()
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                        "A função de dependente não está configurada no catálogo"));

        String senhaProvisoria = SenhaProvisoriaUtil.gerar(TAMANHO_SENHA);

        Usuario dependente = new Usuario();
        dependente.setNome(request.nome().trim());
        dependente.setEmail(email);
        dependente.setTelefone(request.telefone() == null || request.telefone().isBlank()
                ? null : request.telefone().trim());
        dependente.setDataNascimento(request.dataNascimento());
        dependente.setVinculo(vinculo);
        dependente.setAtivo(true);
        dependente.setFamilia(familia);
        dependente.setFuncaoSistema(funcaoDependente);
        dependente.setSenha(encoder.encode(senhaProvisoria));
        dependente.setDataCriacao(LocalDateTime.now());

        Usuario salvo = usuarios.save(dependente);

        if (emailHabilitado) {
            String mensagem = """
                    Olá, %s!

                    Seu cadastro foi realizado com sucesso.
                    Aqui está a sua senha provisória para acessar a sua conta:

                    %s
                    """.formatted(salvo.getNome(), senhaProvisoria);
            try {
                emailService.enviarEmail(email, "Senha provisória", mensagem);
            } catch (RuntimeException falha) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "Não foi possível enviar o e-mail com a senha provisória");
            }
        } else {
            log.info("Envio de e-mail desativado. Senha provisória do dependente {}: {}", email, senhaProvisoria);
        }

        return new MembroFamiliaResponse(salvo.getId(), salvo.getNome(), salvo.getDataNascimento(),
                salvo.getVinculo());
    }
}
