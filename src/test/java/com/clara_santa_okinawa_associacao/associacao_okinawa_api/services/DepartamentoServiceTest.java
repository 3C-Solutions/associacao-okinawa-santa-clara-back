package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.*;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RecursoEmUsoException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RegraNegocioException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.*;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.DepartamentoService;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.ImagemService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DepartamentoServiceTests {

    private static final String DIRETORIA = "diretoria@teste.com";
    private static final String RESPONSAVEL = "responsavel@teste.com";

    @Mock
    DepartamentoRepository departamentoRepository;

    @Mock
    MatriculaRepository matriculaRepository;

    @Mock
    SolicitacaoDepartamentoRepository solicitacaoDepartamentoRepository;

    @Mock
    PagamentoDepartamentoRepository pagamentoDepartamentoRepository;

    @Mock
    UsuarioRepository usuarioRepository;

    @Mock
    FamiliaRepository familiaRepository;

    @Mock
    ImagemService imagemService;

    @Mock SolicitacaoDepartamentoRepository solicitacaoRepository;

    @InjectMocks
    DepartamentoService service;

    private Usuario usuario(Integer id, String funcao) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setAtivo(true);
        FuncaoSistema f = new FuncaoSistema();
        f.setNome(funcao);
        u.setFuncaoSistema(f);
        return u;
    }

    private Departamento departamento() {
        Departamento d = new Departamento();

        d.setNome("Sanshin");
        d.setDescricao("Aulas de música tradicional");
        d.setDiaSemana("quarta-feira");
        d.setHorario(LocalTime.of(19, 0));
        d.setValorMensal(BigDecimal.ZERO);
        d.setQuantidadeVagas(20);
        d.setAtivo(true);
        d.setExibirSite(false);

        d.setResponsavelDepartamento(usuario(1, "Responsável de departamento"));

        Familia fam = new Familia();
        fam.setId(2);
        d.setFamilia(fam);

        return d;
    }

    private void prepararRelacionamentos(Departamento d) {
        lenient().when(usuarioRepository.findById(1))
                .thenReturn(Optional.of(d.getResponsavelDepartamento()));
        lenient().when(familiaRepository.findById(2))
                .thenReturn(Optional.of(d.getFamilia()));
        lenient().when(departamentoRepository.save(any(Departamento.class)))
                .thenAnswer(i -> i.getArgument(0));
        lenient().when(departamentoRepository.existsByNomeIgnoreCase("Sanshin"))
                .thenReturn(false);
        lenient().when(departamentoRepository
                        .existsByDiaSemanaIgnoreCaseAndHorarioAndAtivoTrue(
                                "quarta-feira", LocalTime.of(19, 0)))
                .thenReturn(false);
    }

    private void prepararUsuarioLogado(String email, Integer id, String funcao) {
        when(usuarioRepository.findByEmail(email))
                .thenReturn(Optional.of(usuario(id, funcao)));
    }

    @Test
    void deveCadastrarComoDiretoriaComImagem() {
        Departamento d = departamento();
        prepararRelacionamentos(d);
        prepararUsuarioLogado(DIRETORIA, 99, "Diretoria");

        MultipartFile imagem = mock(MultipartFile.class);
        when(imagem.isEmpty()).thenReturn(false);

        Departamento salvo = service.cadastrar(d, imagem, DIRETORIA);

        assertEquals("Sanshin", salvo.getNome());
        verify(imagemService).cadastrar(imagem);
    }


    @Test
    void deveImpedirCadastroPorResponsavel() {
        Departamento d = departamento();
        prepararRelacionamentos(d);
        prepararUsuarioLogado(RESPONSAVEL, 1, "Responsável de departamento");

        assertThrows(RegraNegocioException.class,
                () -> service.cadastrar(d, null, RESPONSAVEL));
    }

    @Test
    void deveImpedirNomeDuplicado() {
        Departamento d = departamento();
        when(departamentoRepository.existsByNomeIgnoreCase("Sanshin"))
                .thenReturn(true);
        prepararUsuarioLogado(DIRETORIA, 99, "Diretoria");

        assertThrows(RegraNegocioException.class,
                () -> service.cadastrar(d, null, DIRETORIA));

        verify(departamentoRepository, never()).save(any());
    }

    @Test
    void deveImpedirMensalidadeNegativa() {
        Departamento d = departamento();
        d.setValorMensal(new BigDecimal("-1"));
        prepararUsuarioLogado(DIRETORIA, 99, "Diretoria");

        assertThrows(RegraNegocioException.class,
                () -> service.cadastrar(d, null, DIRETORIA));
    }

    @Test
    void deveImpedirLimiteZero() {
        Departamento d = departamento();
        d.setQuantidadeVagas(0);
        prepararUsuarioLogado(DIRETORIA, 99, "Diretoria");

        assertThrows(RegraNegocioException.class,
                () -> service.cadastrar(d, null, DIRETORIA));
    }

    @Test
    void deveExcluirDefinitivamenteDepartamentoSemVinculos() {
        Departamento d = departamento();
        d.setId(9);

        when(departamentoRepository.findById(9)).thenReturn(Optional.of(d));
        prepararUsuarioLogado(DIRETORIA, 99, "Diretoria");

        service.excluir(9, DIRETORIA);

        verify(departamentoRepository).delete(d);
        verify(departamentoRepository, never()).save(any());
    }

    @Test
    void deveBloquearExclusaoComMatriculas() {
        Departamento d = departamento();
        d.setId(9);

        when(departamentoRepository.findById(9)).thenReturn(Optional.of(d));
        when(matriculaRepository.existsByDepartamento_Id(9)).thenReturn(true);
        prepararUsuarioLogado(DIRETORIA, 99, "Diretoria");

        assertThrows(RegraNegocioException.class,
                () -> service.excluir(9, DIRETORIA));

        verify(departamentoRepository, never()).delete(any());
    }

    @Test
    void deveBloquearExclusaoComSolicitacoes() {
        Departamento d = departamento();
        d.setId(9);

        when(departamentoRepository.findById(9)).thenReturn(Optional.of(d));
        when(solicitacaoDepartamentoRepository.existsByDepartamento_Id(9))
                .thenReturn(true);
        prepararUsuarioLogado(DIRETORIA, 99, "Diretoria");

        assertThrows(RegraNegocioException.class,
                () -> service.excluir(9, DIRETORIA));

        verify(departamentoRepository, never()).delete(any());
    }

    @Test
    void deveBloquearExclusaoComPagamentos() {
        Departamento d = departamento();
        d.setId(9);

        when(departamentoRepository.findById(9)).thenReturn(Optional.of(d));
        when(pagamentoDepartamentoRepository.existsByFkDepartamento(9))
                .thenReturn(true);
        prepararUsuarioLogado(DIRETORIA, 99, "Diretoria");

        assertThrows(RegraNegocioException.class,
                () -> service.excluir(9, DIRETORIA));

        verify(departamentoRepository, never()).delete(any());
    }


    @Test
    void deveImpedirExclusaoPorOutroResponsavel() {
        Departamento d = departamento();
        d.setId(9);

        when(departamentoRepository.findById(9)).thenReturn(Optional.of(d));
        prepararUsuarioLogado("outro@teste.com", 77, "Responsável de departamento");

        assertThrows(RegraNegocioException.class,
                () -> service.excluir(9, "outro@teste.com"));
    }

    @Test
    void deveBloquearReducaoDoLimiteAbaixoDasMatriculasAtivas() {
        Departamento d = departamento();
        d.setId(9);

        Departamento atualizado = departamento();
        atualizado.setQuantidadeVagas(2);

        when(departamentoRepository.findById(9)).thenReturn(Optional.of(d));
        lenient().when(departamentoRepository
                        .existsByNomeIgnoreCaseAndIdNot("Sanshin", 9))
                .thenReturn(false);
        lenient().when(departamentoRepository
                        .existsByDiaSemanaIgnoreCaseAndHorarioAndAtivoTrueAndIdNot(
                                "quarta-feira", LocalTime.of(19, 0), 9))
                .thenReturn(false);
        lenient().when(usuarioRepository.findById(1))
                .thenReturn(Optional.of(d.getResponsavelDepartamento()));
        lenient().when(familiaRepository.findById(2))
                .thenReturn(Optional.of(d.getFamilia()));
        when(matriculaRepository.countByDepartamento_IdAndAtivoTrue(9))
                .thenReturn(3L);
        prepararUsuarioLogado(RESPONSAVEL, 1, "Responsável de departamento");

        assertThrows(RegraNegocioException.class,
                () -> service.editar(9, atualizado, null, RESPONSAVEL));
    }

    @Test
    void deveAlterarExibicaoSiteSomenteDiretoria() {
        Departamento d = departamento();
        d.setId(9);

        when(departamentoRepository.findById(9)).thenReturn(Optional.of(d));
        when(departamentoRepository.save(any(Departamento.class)))
                .thenAnswer(i -> i.getArgument(0));
        prepararUsuarioLogado(DIRETORIA, 99, "Diretoria");

        Departamento salvo = service.alterarExibicaoSite(9, true, DIRETORIA);

        assertTrue(salvo.getExibirSite());
        assertTrue(salvo.getAtivo());
        verify(departamentoRepository).save(d);
    }

    @Test
    void deveImpedirResponsavelAlterarExibicaoSite() {
        prepararUsuarioLogado(RESPONSAVEL, 1, "Responsável de departamento");

        assertThrows(RegraNegocioException.class,
                () -> service.alterarExibicaoSite(9, true, RESPONSAVEL));

        verify(departamentoRepository, never()).save(any());
    }

    @Test
    void deveImpedirResponsavelAlterarEstadoAtivo() {
        prepararUsuarioLogado(RESPONSAVEL, 1, "Responsável de departamento");

        assertThrows(RegraNegocioException.class,
                () -> service.alterarAtivo(9, false, RESPONSAVEL));
    }

    @Test
    void deveCadastrarSemImagem() {
        Departamento d = departamento();
        prepararRelacionamentos(d);
        prepararUsuarioLogado(DIRETORIA, 99, "Diretoria");

        Departamento salvo = service.cadastrar(d, null, DIRETORIA);

        assertEquals("Sanshin", salvo.getNome());
        assertNull(salvo.getImagem());
        verify(imagemService, never()).cadastrar(any());
    }


    @Test
    void deveExcluirDefinitivamenteSemVinculos() {
        Departamento d = departamento();
        d.setId(9);
        when(departamentoRepository.findById(9)).thenReturn(Optional.of(d));
        prepararUsuarioLogado(DIRETORIA, 99, "Diretoria");

        service.excluir(9, DIRETORIA);

        verify(departamentoRepository).delete(d);
    }

    @Test
    void devePermitirResponsavelExcluirSeuDepartamentoSemVinculos() {
        Departamento d = departamento();
        d.setId(9);
        when(departamentoRepository.findById(9)).thenReturn(Optional.of(d));
        prepararUsuarioLogado(RESPONSAVEL, 1, "Responsável de departamento");

        service.excluir(9, RESPONSAVEL);

        verify(departamentoRepository).delete(d);
    }

    @Test
    void deveImpedirPublicarDepartamentoInativo() {
        Departamento d = departamento();
        d.setId(9);
        d.setAtivo(false);
        when(departamentoRepository.findById(9)).thenReturn(Optional.of(d));
        prepararUsuarioLogado(DIRETORIA, 99, "Diretoria");

        assertThrows(RegraNegocioException.class,
                () -> service.alterarExibicaoSite(9, true, DIRETORIA));

        verify(departamentoRepository, never()).save(any());
    }
}
