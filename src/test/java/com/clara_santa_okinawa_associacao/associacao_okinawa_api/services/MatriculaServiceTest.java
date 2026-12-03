package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.*;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RegraNegocioException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.*;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.MatriculaService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MatriculaServiceTests {

    @Mock
    MatriculaRepository matriculaRepository;

    @Mock
    UsuarioRepository usuarioRepository;

    @Mock
    FamiliaRepository familiaRepository;

    @Mock
    DepartamentoRepository departamentoRepository;

    @Mock SolicitacaoDepartamentoRepository solicitacaoRepository;

    @InjectMocks
    MatriculaService service;

    private Matricula nova() {

        Usuario u = new Usuario();
        u.setId(1);
        u.setAtivo(true);

        Familia f = new Familia();
        f.setId(2);

        Departamento d = new Departamento();
        d.setId(3);
        d.setAtivo(true);
        d.setQuantidadeVagas(5);

        Matricula m = new Matricula();

        m.setUsuario(u);
        m.setFamilia(f);
        m.setDepartamento(d);
        m.setDataInicioMatricula(LocalDate.now());
        m.setAtivo(true);

        return m;
    }

    private void preparar(Matricula m) {

        lenient().when(usuarioRepository.findById(1))
                .thenReturn(Optional.of(m.getUsuario()));

        lenient().when(familiaRepository.findById(2))
                .thenReturn(Optional.of(m.getFamilia()));

        when(departamentoRepository.findById(3))
                .thenReturn(Optional.of(m.getDepartamento()));
    }

    @Test
    void deveCadastrarMatriculaQuandoHaVaga() {

        Matricula m = nova();

        preparar(m);

        when(matriculaRepository
                .existsByUsuario_IdAndDepartamento_IdAndAtivoTrue(1, 3))
                .thenReturn(false);

        when(matriculaRepository
                .countByDepartamento_IdAndAtivoTrue(3))
                .thenReturn(2L);

        when(matriculaRepository.save(any(Matricula.class)))
                .thenAnswer(i -> i.getArgument(0));

        assertNotNull(service.cadastrar(m));

        verify(matriculaRepository).save(m);
    }

    @Test
    void deveBloquearQuandoLimiteAtingido() {

        Matricula m = nova();

        preparar(m);

        when(matriculaRepository
                .existsByUsuario_IdAndDepartamento_IdAndAtivoTrue(1, 3))
                .thenReturn(false);

        when(matriculaRepository
                .countByDepartamento_IdAndAtivoTrue(3))
                .thenReturn(5L);

        assertThrows(
                RegraNegocioException.class,
                () -> service.cadastrar(m)
        );

        verify(matriculaRepository, never()).save(any());
    }

    @Test
    void deveBloquearMatriculaAtivaDuplicada() {

        Matricula m = nova();

        preparar(m);

        when(matriculaRepository
                .existsByUsuario_IdAndDepartamento_IdAndAtivoTrue(1, 3))
                .thenReturn(true);

        assertThrows(
                RegraNegocioException.class,
                () -> service.cadastrar(m)
        );

        verify(matriculaRepository, never()).save(any());
    }

    @Test
    void deveBloquearMatriculaEmDepartamentoInativo() {

        Matricula m = nova();

        m.getDepartamento().setAtivo(false);

        preparar(m);

        when(matriculaRepository
                .existsByUsuario_IdAndDepartamento_IdAndAtivoTrue(1, 3))
                .thenReturn(false);

        assertThrows(
                RegraNegocioException.class,
                () -> service.cadastrar(m)
        );
    }

    @Test
    void deveBloquearAssociadoInativo() {

        Matricula m = nova();

        m.getUsuario().setAtivo(false);

        preparar(m);

        assertThrows(
                RegraNegocioException.class,
                () -> service.cadastrar(m)
        );
    }

    @Test
    void deveImpedirMatriculaQuandoNaoEhResponsavelDoDepartamento() {

        Matricula m = nova();

        preparar(m);

        Usuario outro = new Usuario();
        outro.setId(77);
        outro.setAtivo(true);
        FuncaoSistema funcao = new FuncaoSistema();
        funcao.setNome("Diretoria");
        outro.setFuncaoSistema(funcao);

        when(usuarioRepository.findByEmail("outro@teste.com"))
                .thenReturn(Optional.of(outro));

        assertThrows(
                RegraNegocioException.class,
                () -> service.cadastrar(m, "outro@teste.com")
        );

        verify(matriculaRepository, never()).save(any());
    }
}