package com.clara_santa_okinawa_associacao
        .associacao_okinawa_api.services;

import com.clara_santa_okinawa_associacao
        .associacao_okinawa_api.components.PerfilUsuario;
import com.clara_santa_okinawa_associacao
        .associacao_okinawa_api.entities.*;
import com.clara_santa_okinawa_associacao
        .associacao_okinawa_api.exceptions.*;
import com.clara_santa_okinawa_associacao
        .associacao_okinawa_api.repositories.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class SolicitacaoDepartamentoService {

    private final SolicitacaoDepartamentoRepository solicitacaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final DepartamentoRepository departamentoRepository;
    private final MatriculaRepository matriculaRepository;
    private final MatriculaService matriculaService;

    public SolicitacaoDepartamentoService(
            SolicitacaoDepartamentoRepository solicitacaoRepository,
            UsuarioRepository usuarioRepository,
            DepartamentoRepository departamentoRepository,
            MatriculaRepository matriculaRepository,
            MatriculaService matriculaService
    ) {
        this.solicitacaoRepository = solicitacaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.departamentoRepository = departamentoRepository;
        this.matriculaRepository = matriculaRepository;
        this.matriculaService = matriculaService;
    }

    @Transactional
    public SolicitacaoDepartamento solicitar(
            Integer departamentoId,
            String emailLogado
    ) {

        Usuario usuario = buscarUsuario(emailLogado);

        PerfilUsuario perfil = PerfilUsuario.de(
                usuario.getFuncaoSistema() == null
                        ? null
                        : usuario.getFuncaoSistema().getNome()
        );

        if (perfil.isDiretoria() || perfil.isResponsavelDepartamento()) {
            throw new RegraNegocioException(
                    "Somente associados podem solicitar entrada em departamentos."
            );
        }

        if (usuario.getFamilia() == null) {
            throw new RegraNegocioException(
                    "O associado precisa estar vinculado a uma família."
            );
        }

        Departamento departamento = departamentoRepository
                .findById(departamentoId)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Departamento não encontrado."
                        )
                );

        if (!Boolean.TRUE.equals(departamento.getAtivo())) {
            throw new RegraNegocioException(
                    "Este departamento não está disponível."
            );
        }

        boolean matriculado =
                matriculaRepository
                        .existsByUsuario_IdAndDepartamento_IdAndAtivoTrue(
                                usuario.getId(),
                                departamentoId
                        );

        if (matriculado) {
            throw new RegraNegocioException(
                    "Você já está matriculado neste departamento."
            );
        }

        boolean solicitacaoPendente =
                solicitacaoRepository
                        .existsByUsuario_IdAndDepartamento_IdAndStatus(
                                usuario.getId(),
                                departamentoId,
                                "PENDENTE"
                        );

        if (solicitacaoPendente) {
            throw new RegraNegocioException(
                    "Você já possui uma solicitação pendente."
            );
        }

        SolicitacaoDepartamento solicitacao =
                new SolicitacaoDepartamento();

        solicitacao.setUsuario(usuario);
        solicitacao.setFamilia(usuario.getFamilia());
        solicitacao.setDepartamento(departamento);
        solicitacao.setDataSolicitacao(LocalDateTime.now());
        solicitacao.setStatus("PENDENTE");

        return solicitacaoRepository.save(solicitacao);
    }

    @Transactional(readOnly = true)
    public List<SolicitacaoDepartamento> listarMinhas(
            String emailLogado
    ) {

        Usuario usuario = buscarUsuario(emailLogado);

        return solicitacaoRepository
                .findByUsuario_IdOrderByDataSolicitacaoDesc(
                        usuario.getId()
                );
    }

    // Base do badge de notificações do responsável.
    @Transactional(readOnly = true)
    public List<SolicitacaoDepartamento> listarPendentes(String emailLogado) {

        Usuario usuario = buscarUsuario(emailLogado);

        PerfilUsuario perfil = PerfilUsuario.de(
                usuario.getFuncaoSistema() == null
                        ? null
                        : usuario.getFuncaoSistema().getNome()
        );

        if (!perfil.isResponsavelDepartamento()) {
            throw new RegraNegocioException(
                    "Somente um responsável de departamento pode consultar pendências."
            );
        }

        return solicitacaoRepository
                .findByStatusAndDepartamento_ResponsavelDepartamento_IdOrderByDataSolicitacaoDesc(
                        "PENDENTE",
                        usuario.getId()
                );
    }

    @Transactional(readOnly = true)
    public List<SolicitacaoDepartamento> listarDoDepartamento(
            Integer departamentoId,
            String emailLogado
    ) {

        Usuario usuario = buscarUsuario(emailLogado);

        Departamento departamento = buscarDepartamento(departamentoId);

        validarResponsavel(departamento, usuario);

        return solicitacaoRepository
                .findByDepartamento_IdOrderByDataSolicitacaoDesc(
                        departamentoId
                );
    }

    @Transactional
    public SolicitacaoDepartamento aprovar(
            Integer solicitacaoId,
            String emailLogado
    ) {

        Usuario usuario = buscarUsuario(emailLogado);

        SolicitacaoDepartamento solicitacao =
                buscarSolicitacao(solicitacaoId);

        validarResponsavel(
                solicitacao.getDepartamento(),
                usuario
        );

        if (!"PENDENTE".equals(solicitacao.getStatus())) {
            throw new RegraNegocioException(
                    "Somente solicitações pendentes podem ser aprovadas."
            );
        }

        Matricula matricula = new Matricula();

        matricula.setUsuario(solicitacao.getUsuario());
        matricula.setFamilia(solicitacao.getFamilia());
        matricula.setDepartamento(solicitacao.getDepartamento());
        matricula.setDataInicioMatricula(
                java.time.LocalDate.now()
        );
        matricula.setAtivo(true);

        matriculaService.cadastrar(
                matricula,
                emailLogado
        );

        solicitacao.setStatus("APROVADA");

        return solicitacaoRepository.save(solicitacao);
    }

    @Transactional
    public SolicitacaoDepartamento recusar(
            Integer solicitacaoId,
            String emailLogado
    ) {

        Usuario usuario = buscarUsuario(emailLogado);

        SolicitacaoDepartamento solicitacao =
                buscarSolicitacao(solicitacaoId);

        validarResponsavel(
                solicitacao.getDepartamento(),
                usuario
        );

        if (!"PENDENTE".equals(solicitacao.getStatus())) {
            throw new RegraNegocioException(
                    "Somente solicitações pendentes podem ser recusadas."
            );
        }

        solicitacao.setStatus("RECUSADA");

        return solicitacaoRepository.save(solicitacao);
    }

    @Transactional
    public void cancelar(
            Integer id,
            String emailLogado
    ) {

        Usuario usuario = buscarUsuario(emailLogado);

        SolicitacaoDepartamento solicitacao =
                buscarSolicitacao(id);

        if (!solicitacao.getUsuario().getId()
                .equals(usuario.getId())) {

            throw new RegraNegocioException(
                    "Você não pode cancelar esta solicitação."
            );
        }

        if (!"PENDENTE".equals(solicitacao.getStatus())) {
            throw new RegraNegocioException(
                    "Esta solicitação não pode mais ser cancelada."
            );
        }

        solicitacao.setStatus("CANCELADA");

        solicitacaoRepository.save(solicitacao);
    }

    private Usuario buscarUsuario(String email) {

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Usuário não encontrado."
                        )
                );

        if (!usuario.isAtivo()) {
            throw new RegraNegocioException(
                    "Usuário inativo."
            );
        }

        return usuario;
    }

    private Departamento buscarDepartamento(Integer id) {

        return departamentoRepository.findById(id)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Departamento não encontrado."
                        )
                );
    }

    private SolicitacaoDepartamento buscarSolicitacao(Integer id) {

        return solicitacaoRepository.findById(id)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Solicitação não encontrada."
                        )
                );
    }

    private void validarResponsavel(
            Departamento departamento,
            Usuario usuario
    ) {

        if (departamento.getResponsavelDepartamento() == null
                || !departamento.getResponsavelDepartamento()
                .getId().equals(usuario.getId())) {

            throw new RegraNegocioException(
                    "Você não é responsável por este departamento."
            );
        }
    }
}