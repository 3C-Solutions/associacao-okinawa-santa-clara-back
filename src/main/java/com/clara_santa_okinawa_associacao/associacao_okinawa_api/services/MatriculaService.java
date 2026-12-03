package com.clara_santa_okinawa_associacao.associacao_okinawa_api.services;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.components.PerfilUsuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.*;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.*;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class MatriculaService {

    private final MatriculaRepository matriculaRepository;
    private final UsuarioRepository usuarioRepository;
    private final FamiliaRepository familiaRepository;
    private final DepartamentoRepository departamentoRepository;
    private final SolicitacaoDepartamentoRepository solicitacaoRepository;

    public MatriculaService(
            MatriculaRepository matriculaRepository,
            UsuarioRepository usuarioRepository,
            FamiliaRepository familiaRepository,
            DepartamentoRepository departamentoRepository, SolicitacaoDepartamentoRepository solicitacaoRepository) {

        this.matriculaRepository = matriculaRepository;
        this.usuarioRepository = usuarioRepository;
        this.familiaRepository = familiaRepository;
        this.departamentoRepository = departamentoRepository;
        this.solicitacaoRepository = solicitacaoRepository;
    }

    @Transactional
    public Matricula cadastrar(Matricula matricula) {

        validarRelacionamentos(matricula);

        validarDuplicidade(matricula, null);

        validarVagas(
                matricula.getDepartamento(),
                null,
                matricula.getAtivo()
        );

        return matriculaRepository.save(matricula);
    }

    @Transactional
    public Matricula editar(Integer id, Matricula atualizado) {

        Matricula matricula = buscarPorId(id);

        validarRelacionamentos(atualizado);

        validarDuplicidade(atualizado, id);

        validarVagas(
                atualizado.getDepartamento(),
                id,
                atualizado.getAtivo()
        );

        matricula.setUsuario(atualizado.getUsuario());
        matricula.setFamilia(atualizado.getFamilia());
        matricula.setDepartamento(atualizado.getDepartamento());

        matricula.setDataInicioMatricula(
                atualizado.getDataInicioMatricula()
        );

        matricula.setAtivo(atualizado.getAtivo());

        return matriculaRepository.save(matricula);
    }

    @Transactional(readOnly = true)
    public List<Matricula> listar() {
        return matriculaRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Matricula buscarPorId(Integer id) {

        return matriculaRepository.findById(id)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Matrícula não encontrada com o ID: " + id
                        )
                );
    }

    @Transactional
    public void excluir(Integer id) {

        Matricula matricula = buscarPorId(id);

        matriculaRepository.delete(matricula);
    }

    private void validarDuplicidade(
            Matricula matricula,
            Integer idMatricula) {

        if (!Boolean.TRUE.equals(matricula.getAtivo())) {
            return;
        }

        Integer usuarioId = matricula.getUsuario().getId();

        Integer departamentoId =
                matricula.getDepartamento().getId();

        boolean existe = idMatricula == null
                ? matriculaRepository
                .existsByUsuario_IdAndDepartamento_IdAndAtivoTrue(
                        usuarioId,
                        departamentoId
                )
                : matriculaRepository
                .existsByUsuario_IdAndDepartamento_IdAndAtivoTrueAndIdNot(
                        usuarioId,
                        departamentoId,
                        idMatricula
                );

        if (existe) {
            throw new RegraNegocioException(
                    "O associado já possui uma matrícula ativa neste departamento."
            );
        }
    }

    private void validarVagas(
            Departamento departamento,
            Integer idMatricula,
            Boolean ativo) {

        // Matrículas inativas não ocupam vagas.
        if (!Boolean.TRUE.equals(ativo)) {
            return;
        }

        if (!Boolean.TRUE.equals(departamento.getAtivo())) {
            throw new RegraNegocioException(
                    "Não é possível matricular um usuário em um departamento inativo."
            );
        }

        Integer quantidadeVagas =
                departamento.getQuantidadeVagas();

        if (quantidadeVagas == null || quantidadeVagas <= 0) {
            throw new RegraNegocioException(
                    "O departamento não possui vagas disponíveis."
            );
        }

        long matriculasAtivas;

        if (idMatricula == null) {

            matriculasAtivas = matriculaRepository
                    .countByDepartamento_IdAndAtivoTrue(
                            departamento.getId()
                    );

        } else {

            matriculasAtivas = matriculaRepository
                    .countByDepartamento_IdAndAtivoTrueAndIdNot(
                            departamento.getId(),
                            idMatricula
                    );
        }

        if (matriculasAtivas >= quantidadeVagas) {
            throw new RegraNegocioException(
                    "O departamento atingiu o limite máximo de vagas."
            );
        }
    }

    private void validarRelacionamentos(Matricula matricula) {

        if (matricula.getAtivo() == null) {
            throw new RegraNegocioException(
                    "Informe se a matrícula está ativa."
            );
        }

        if (matricula.getDataInicioMatricula() == null) {
            throw new RegraNegocioException(
                    "Informe a data de início da matrícula."
            );
        }

        if (matricula.getUsuario() == null
                || matricula.getUsuario().getId() == null) {

            throw new RegraNegocioException(
                    "É obrigatório informar o usuário da matrícula."
            );
        }

        Integer idUsuario = matricula.getUsuario().getId();

        Usuario usuario = usuarioRepository.findById(idUsuario)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Usuário não encontrado com o ID: " + idUsuario
                        )
                );

        if (!usuario.isAtivo()) {
            throw new RegraNegocioException(
                    "Não é possível matricular um associado inativo."
            );
        }

        if (matricula.getFamilia() == null
                || matricula.getFamilia().getId() == null) {

            throw new RegraNegocioException(
                    "É obrigatório informar a família da matrícula."
            );
        }

        Integer idFamilia = matricula.getFamilia().getId();

        Familia familia = familiaRepository.findById(idFamilia)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Família não encontrada com o ID: " + idFamilia
                        )
                );

        if (matricula.getDepartamento() == null
                || matricula.getDepartamento().getId() == null) {

            throw new RegraNegocioException(
                    "É obrigatório informar o departamento da matrícula."
            );
        }

        Integer idDepartamento =
                matricula.getDepartamento().getId();

        Departamento departamento = departamentoRepository
                .findById(idDepartamento)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Departamento não encontrado com o ID: "
                                        + idDepartamento
                        )
                );

        matricula.setUsuario(usuario);
        matricula.setFamilia(familia);
        matricula.setDepartamento(departamento);
    }

    @Transactional
    public Matricula cadastrar(
            Matricula matricula,
            String emailLogado
    ) {

        Usuario usuarioLogado = usuarioRepository
                .findByEmail(emailLogado)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Usuário autenticado não encontrado."
                        )
                );

        validarPermissaoDepartamento(
                matricula.getDepartamento().getId(),
                usuarioLogado
        );

        Matricula salva = cadastrar(matricula);

// Matrícula direta resolve a solicitação pendente do mesmo associado.
        List<SolicitacaoDepartamento> pendentes = solicitacaoRepository
                .findByUsuario_IdAndDepartamento_IdAndStatus(
                        matricula.getUsuario().getId(),
                        matricula.getDepartamento().getId(),
                        "PENDENTE");
        pendentes.forEach(s -> s.setStatus("APROVADA"));
        solicitacaoRepository.saveAll(pendentes);

        return salva;
    }

    private void validarPermissaoDepartamento(
            Integer departamentoId,
            Usuario usuario
    ) {

        Departamento departamento = departamentoRepository
                .findById(departamentoId)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Departamento não encontrado."
                        )
                );

        Integer responsavelId = departamento
                .getResponsavelDepartamento()
                .getId();

        if (!responsavelId.equals(usuario.getId())) {
            throw new RegraNegocioException(
                    "Você não pode matricular associados neste departamento."
            );
        }
    }

    @Transactional(readOnly = true)
    public List<Matricula> listarPorDepartamento(
            Integer departamentoId,
            String emailLogado
    ) {

        Usuario usuario = usuarioRepository.findByEmail(emailLogado)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Usuário não encontrado."
                        )
                );

        Departamento departamento = departamentoRepository
                .findById(departamentoId)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Departamento não encontrado."
                        )
                );

        if (!ehDiretoria(usuario)
                && !departamento.getResponsavelDepartamento()
                .getId().equals(usuario.getId())) {

            throw new RegraNegocioException(
                    "Você não pode visualizar os associados deste departamento."
            );
        }

        return matriculaRepository
                .findByDepartamento_IdAndAtivoTrue(departamentoId);
    }

    @Transactional
    public void excluir(
            Integer id,
            String emailLogado
    ) {

        Usuario usuario = usuarioRepository.findByEmail(emailLogado)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Usuário não encontrado."
                        )
                );

        Matricula matricula = buscarPorId(id);

        validarPermissaoDepartamento(
                matricula.getDepartamento().getId(),
                usuario
        );

        matricula.setAtivo(false);

        // Libera um novo pedido: a participação anterior foi encerrada.
        List<SolicitacaoDepartamento> aprovadas = solicitacaoRepository
                .findByUsuario_IdAndDepartamento_IdAndStatus(
                        matricula.getUsuario().getId(),
                        matricula.getDepartamento().getId(),
                        "APROVADA");
        aprovadas.forEach(s -> s.setStatus("ENCERRADA"));
        solicitacaoRepository.saveAll(aprovadas);
    }

    private boolean ehDiretoria(Usuario usuario) {

        return usuario != null
                && PerfilUsuario.de(
                        usuario.getFuncaoSistema() == null
                                ? null
                                : usuario.getFuncaoSistema().getNome()
                ).isDiretoria();
    }


}