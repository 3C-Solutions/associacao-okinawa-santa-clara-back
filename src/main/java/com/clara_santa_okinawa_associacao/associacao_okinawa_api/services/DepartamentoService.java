package com.clara_santa_okinawa_associacao.associacao_okinawa_api.services;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.components.PerfilUsuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.*;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.*;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

@Service
public class DepartamentoService {

    private final DepartamentoRepository departamentoRepository;
    private final MatriculaRepository matriculaRepository;
    private final SolicitacaoDepartamentoRepository solicitacaoDepartamentoRepository;
    private final PagamentoDepartamentoRepository pagamentoDepartamentoRepository;
    private final UsuarioRepository usuarioRepository;
    private final FamiliaRepository familiaRepository;
    private final ImagemService imagemService;


    public DepartamentoService(
            DepartamentoRepository departamentoRepository,
            MatriculaRepository matriculaRepository,
            SolicitacaoDepartamentoRepository solicitacaoDepartamentoRepository,
            PagamentoDepartamentoRepository pagamentoDepartamentoRepository,
            UsuarioRepository usuarioRepository,
            FamiliaRepository familiaRepository,
            ImagemService imagemService, SolicitacaoDepartamentoRepository solicitacaoRepository
    ) {
        this.departamentoRepository = departamentoRepository;
        this.matriculaRepository = matriculaRepository;
        this.solicitacaoDepartamentoRepository = solicitacaoDepartamentoRepository;
        this.pagamentoDepartamentoRepository = pagamentoDepartamentoRepository;
        this.usuarioRepository = usuarioRepository;
        this.familiaRepository = familiaRepository;
        this.imagemService = imagemService;
    }

    // CADASTRO: somente Diretoria/ADM.
    @Transactional
    public Departamento cadastrar(
            Departamento departamento,
            MultipartFile imagem,
            String emailLogado
    ) {

        Usuario usuario = buscarUsuarioLogado(emailLogado);

        exigirDiretoria(usuario);

        validarDados(departamento, null);
        validarResponsavelEFamilia(departamento);

// Departamento inativo nunca fica publicado no site.
        if (!Boolean.TRUE.equals(departamento.getAtivo())) {
            departamento.setExibirSite(false);
        }

        if (imagem != null && !imagem.isEmpty()) {
            departamento.setImagem(imagemService.cadastrar(imagem));
        }

        return departamentoRepository.save(departamento);
    }

    // EDIÇÃO: Diretoria ou responsável do departamento.
    @Transactional
    public Departamento editar(
            Integer id,
            Departamento atualizado,
            MultipartFile imagem,
            String emailLogado
    ) {

        Usuario usuario = buscarUsuarioLogado(emailLogado);

        Departamento atual = buscarPorId(id);

        boolean diretoria = ehDiretoria(usuario);

        boolean responsavel = atual
                .getResponsavelDepartamento()
                .getId()
                .equals(usuario.getId());

        if (!diretoria && !responsavel) {
            throw new RegraNegocioException(
                    "Você não tem permissão para editar este departamento."
            );
        }

        // O responsável não pode trocar a propriedade
        // do departamento nem alterar a visibilidade.
        if (!diretoria) {
            atualizado.setResponsavelDepartamento(
                    atual.getResponsavelDepartamento()
            );

            atualizado.setFamilia(atual.getFamilia());

            atualizado.setAtivo(atual.getAtivo());

            atualizado.setExibirSite(atual.getExibirSite());
        }

        validarDados(atualizado, id);
        validarResponsavelEFamilia(atualizado);

        long matriculasAtivas =
                matriculaRepository
                        .countByDepartamento_IdAndAtivoTrue(id);

        if (atualizado.getQuantidadeVagas() < matriculasAtivas) {
            throw new RegraNegocioException(
                    "O limite de inscritos não pode ser menor que o total de matrículas ativas ("
                            + matriculasAtivas + ")."
            );
        }

        atual.setNome(atualizado.getNome().trim());
        atual.setDescricao(atualizado.getDescricao());
        atual.setDiaSemana(atualizado.getDiaSemana());
        atual.setHorario(atualizado.getHorario());
        atual.setProfessor(atualizado.getProfessor());
        atual.setEscola(atualizado.getEscola());
        atual.setValorMensal(atualizado.getValorMensal());
        atual.setQuantidadeVagas(atualizado.getQuantidadeVagas());

        if (diretoria) {
            validarResponsavelEFamilia(atualizado);

            atual.setResponsavelDepartamento(
                    atualizado.getResponsavelDepartamento()
            );

            atual.setFamilia(atualizado.getFamilia());

            atual.setAtivo(atualizado.getAtivo());
            atual.setExibirSite(
                    Boolean.TRUE.equals(atualizado.getAtivo())
                            && Boolean.TRUE.equals(atualizado.getExibirSite()));
        }

        // A imagem anterior é mantida se não houver substituição.
        if (imagem != null && !imagem.isEmpty()) {

            if (atual.getImagem() != null) {
                imagemService.editar(
                        atual.getImagem().getId(),
                        imagem
                );
            } else {
                atual.setImagem(
                        imagemService.cadastrar(imagem)
                );
            }
        }

        return departamentoRepository.save(atual);
    }

    // ATIVO: exclusivamente Diretoria. Não altera a publicação no site.
    @Transactional
    public Departamento alterarAtivo(
            Integer id,
            Boolean ativo,
            String emailLogado
    ) {

        Usuario usuario = buscarUsuarioLogado(emailLogado);

        exigirDiretoria(usuario);

        Departamento departamento = buscarPorId(id);

// Reativar também respeita a regra de um departamento ativo por dia/horário.
        if (Boolean.TRUE.equals(ativo)
                && departamentoRepository.existsByDiaSemanaIgnoreCaseAndHorarioAndAtivoTrueAndIdNot(
                departamento.getDiaSemana(), departamento.getHorario(), id)) {
            throw new RegraNegocioException("Já existe um departamento ativo nesse dia e horário.");
        }

        departamento.setAtivo(ativo);
        if (!Boolean.TRUE.equals(ativo)) {
            departamento.setExibirSite(false);
        }

        return departamentoRepository.save(departamento);
    }

    // SITE INSTITUCIONAL: exclusivamente Diretoria. Não altera o estado ativo.
    @Transactional
    public Departamento alterarExibicaoSite(
            Integer id,
            Boolean exibirSite,
            String emailLogado
    ) {

        Usuario usuario = buscarUsuarioLogado(emailLogado);

        exigirDiretoria(usuario);

        Departamento departamento = buscarPorId(id);

        boolean publicar = Boolean.TRUE.equals(exibirSite);
        if (publicar && !Boolean.TRUE.equals(departamento.getAtivo())) {
            throw new RegraNegocioException("Ative o departamento antes de publicá-lo no site.");
        }
        departamento.setExibirSite(publicar);

        return departamentoRepository.save(departamento);
    }

    @Transactional(readOnly = true)
    public List<Departamento> listar(String emailLogado) {

        Usuario usuario = buscarUsuarioLogado(emailLogado);

        exigirDiretoria(usuario);

        return departamentoRepository.findAll();
    }

    @Transactional(readOnly = true)
    public List<Departamento> listarPorResponsavel(
            String emailLogado
    ) {

        Usuario usuario = buscarUsuarioLogado(emailLogado);

        exigirResponsavel(usuario);

        return departamentoRepository
                .findByResponsavelDepartamento_IdOrderByNomeAsc(
                        usuario.getId()
                );
    }


    @Transactional(readOnly = true)
    public Departamento buscarPorId(Integer id) {

        return departamentoRepository.findById(id)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Departamento não encontrado com o ID: " + id
                        )
                );
    }

    // Exclusão definitiva: somente sem matrículas, solicitações ou pagamentos.
    @Transactional
    public void excluir(
            Integer id,
            String emailLogado
    ) {

        Usuario usuario = buscarUsuarioLogado(emailLogado);

        Departamento departamento = buscarPorId(id);

        boolean diretoria = ehDiretoria(usuario);

        boolean responsavel = departamento
                .getResponsavelDepartamento()
                .getId()
                .equals(usuario.getId());

        if (!diretoria && !responsavel) {
            throw new RegraNegocioException(
                    "Você não tem permissão para excluir este departamento."
            );
        }
        if (matriculaRepository.existsByDepartamento_Id(id)
                || solicitacaoDepartamentoRepository.existsByDepartamento_Id(id)
                || pagamentoDepartamentoRepository.existsByFkDepartamento(id)) {
            throw new RecursoEmUsoException(
                    "Departamentos com matrículas, solicitações ou pagamentos vinculados "
                            + "não podem ser excluídos. Desative o departamento.");
        }

        Imagem imagem = departamento.getImagem();
        departamentoRepository.delete(departamento);

// Remove a capa se mais ninguém a usa (o repositório faz flush antes da consulta).
        if (imagem != null) {
            imagemService.excluirOrfa(imagem);
        }
    }

    private Usuario buscarUsuarioLogado(String email) {

        return usuarioRepository.findByEmail(email)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Usuário autenticado não encontrado."
                        )
                );
    }

    private String normalizar(String valor) {

        if (valor == null) {
            return "";
        }

        return Normalizer.normalize(
                valor.trim().toLowerCase(Locale.ROOT),
                Normalizer.Form.NFD
        ).replaceAll("\\p{M}", "");
    }

    private boolean ehDiretoria(Usuario usuario) {

        return usuario != null
                && PerfilUsuario.de(
                        usuario.getFuncaoSistema() == null
                                ? null
                                : usuario.getFuncaoSistema().getNome()
                ).isDiretoria();
    }

    private void exigirDiretoria(Usuario usuario) {

        if (!ehDiretoria(usuario)) {
            throw new RegraNegocioException(
                    "Somente a Diretoria pode realizar esta ação."
            );
        }
    }

    private void exigirResponsavel(Usuario usuario) {

        boolean responsavel = usuario != null
                && PerfilUsuario.de(
                        usuario.getFuncaoSistema() == null
                                ? null
                                : usuario.getFuncaoSistema().getNome()
                ).isResponsavelDepartamento();

        if (!responsavel) {
            throw new RegraNegocioException(
                    "Somente um responsável de departamento pode realizar esta ação."
            );
        }
    }

    private void validarDados(
            Departamento d,
            Integer id
    ) {

        if (d.getNome() == null || d.getNome().isBlank()) {
            throw new RegraNegocioException(
                    "O nome do departamento é obrigatório."
            );
        }

        boolean nomeExiste = id == null
                ? departamentoRepository.existsByNomeIgnoreCase(
                d.getNome().trim())
                : departamentoRepository.existsByNomeIgnoreCaseAndIdNot(
                d.getNome().trim(), id);

        if (nomeExiste) {
            throw new RegraNegocioException(
                    "Já existe um departamento cadastrado com esse nome."
            );
        }

        if (d.getDescricao() == null || d.getDescricao().isBlank()) {
            throw new RegraNegocioException(
                    "A descrição do departamento é obrigatória."
            );
        }

        if (d.getDiaSemana() == null ||
                !normalizar(d.getDiaSemana()).matches(
                        "segunda-feira|terca-feira|quarta-feira|quinta-feira|sexta-feira|sabado|domingo"
                )) {

            throw new RegraNegocioException(
                    "Informe um dia da semana válido."
            );
        }

        if (d.getHorario() == null) {
            throw new RegraNegocioException(
                    "Informe um horário válido."
            );
        }

        if (d.getValorMensal() == null ||
                d.getValorMensal().compareTo(BigDecimal.ZERO) < 0) {

            throw new RegraNegocioException(
                    "A mensalidade não pode ser negativa."
            );
        }

        if (d.getQuantidadeVagas() == null ||
                d.getQuantidadeVagas() <= 0) {

            throw new RegraNegocioException(
                    "O limite de inscritos deve ser maior que zero."
            );
        }

        if (Boolean.TRUE.equals(d.getAtivo())) {

            boolean conflito = id == null
                    ? departamentoRepository
                    .existsByDiaSemanaIgnoreCaseAndHorarioAndAtivoTrue(
                            d.getDiaSemana(), d.getHorario())
                    : departamentoRepository
                    .existsByDiaSemanaIgnoreCaseAndHorarioAndAtivoTrueAndIdNot(
                            d.getDiaSemana(), d.getHorario(), id);

            if (conflito) {
                throw new RegraNegocioException(
                        "Já existe um departamento ativo nesse dia e horário."
                );
            }
        }
    }

    private void validarResponsavelEFamilia(Departamento d) {

        if (d.getResponsavelDepartamento() == null ||
                d.getResponsavelDepartamento().getId() == null) {

            throw new RegraNegocioException(
                    "É obrigatório informar o responsável."
            );
        }

        Integer idResponsavel =
                d.getResponsavelDepartamento().getId();

        Usuario responsavel = usuarioRepository.findById(idResponsavel)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Responsável não encontrado."
                        )
                );

        if (!responsavel.isAtivo()) {
            throw new RegraNegocioException(
                    "O responsável selecionado está inativo."
            );
        }

        PerfilUsuario perfil = PerfilUsuario.de(
                responsavel.getFuncaoSistema() == null
                        ? null
                        : responsavel.getFuncaoSistema().getNome()
        );

        if (!perfil.isDiretoria() && !perfil.isResponsavelDepartamento()) {

            throw new RegraNegocioException(
                    "O usuário selecionado não pode ser responsável por departamento."
            );
        }

        if (d.getFamilia() == null ||
                d.getFamilia().getId() == null) {

            throw new RegraNegocioException(
                    "É obrigatório informar a família do departamento."
            );
        }

        Integer idFamilia = d.getFamilia().getId();

        Familia familia = familiaRepository.findById(idFamilia)
                .orElseThrow(() ->
                        new RecursoNaoEncontradoException(
                                "Família não encontrada."
                        )
                );

        d.setResponsavelDepartamento(responsavel);
        d.setFamilia(familia);
    }

    @Transactional(readOnly = true)
    public List<Departamento> listarAtivos() {
        return departamentoRepository
                .findByAtivoTrueAndExibirSiteTrueOrderByNomeAsc();
    }

    @Transactional(readOnly = true)
    public List<Departamento> listarDisponiveis(String emailLogado) {

        Usuario usuario = buscarUsuarioLogado(emailLogado);

        if (!usuario.isAtivo()) {
            throw new RegraNegocioException(
                    "Usuário inativo não pode consultar departamentos."
            );
        }

        return departamentoRepository
                .findByAtivoTrueOrderByNomeAsc();
    }

    @Transactional(readOnly = true)
    public List<Usuario> listarAssociadosDisponiveis(Integer departamentoId, String emailLogado) {

        Usuario usuario = buscarUsuarioLogado(emailLogado);
        Departamento departamento = buscarPorId(departamentoId);

        boolean responsavel = departamento.getResponsavelDepartamento() != null
                && departamento.getResponsavelDepartamento().getId().equals(usuario.getId());

        if (!ehDiretoria(usuario) && !responsavel) {
            throw new RegraNegocioException(
                    "Você não pode consultar os associados deste departamento.");
        }

        return usuarioRepository.buscarDisponiveisParaMatricula(departamentoId);
    }
}