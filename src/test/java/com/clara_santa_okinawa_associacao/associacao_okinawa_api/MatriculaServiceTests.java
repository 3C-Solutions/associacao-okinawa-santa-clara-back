package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Departamento;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Familia;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Matricula;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RecursoNaoEncontradoException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RegraNegocioException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.DepartamentoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FamiliaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.MatriculaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.MatriculaService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class MatriculaServiceTests {
    private final MatriculaRepository matriculas = mock(MatriculaRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final FamiliaRepository familias = mock(FamiliaRepository.class);
    private final DepartamentoRepository departamentos = mock(DepartamentoRepository.class);
    private final MatriculaService service =
            new MatriculaService(matriculas, usuarios, familias, departamentos);

    @Test
    void cadastraMatriculaAtivaComRelacionamentosExistentesEComVaga() {
        var usuario = usuario(1);
        var familia = familia(2);
        var departamento = departamento(3, true, 2);
        prepararRelacionamentos(usuario, familia, departamento);
        when(matriculas.countByDepartamento_IdAndAtivoTrue(3)).thenReturn(1L);
        when(matriculas.save(any())).thenAnswer(invocacao -> invocacao.getArgument(0));
        Matricula request = matricula(usuario(1), familia(2), departamento(3, true, 2), true);

        Matricula criada = service.cadastrar(request);

        assertSame(usuario, criada.getUsuario());
        assertSame(familia, criada.getFamilia());
        assertSame(departamento, criada.getDepartamento());
        verify(matriculas).countByDepartamento_IdAndAtivoTrue(3);
    }

    @Test
    void matriculaInativaNaoOcupaVagaMesmoEmDepartamentoInativo() {
        var usuario = usuario(1);
        var familia = familia(2);
        var departamento = departamento(3, false, null);
        prepararRelacionamentos(usuario, familia, departamento);
        when(matriculas.save(any())).thenAnswer(invocacao -> invocacao.getArgument(0));

        var criada = service.cadastrar(matricula(usuario(1), familia(2), departamento(3, false, null), false));

        assertFalse(criada.getAtivo());
        verify(matriculas, never()).countByDepartamento_IdAndAtivoTrue(any());
        verify(matriculas, never()).countByDepartamento_IdAndAtivoTrueAndIdNot(any(), any());
    }

    @Test
    void rejeitaDepartamentoInativoSemVagasOuComLotacaoAtingida() {
        var usuario = usuario(1);
        var familia = familia(2);
        var inativo = departamento(3, false, 2);
        prepararRelacionamentos(usuario, familia, inativo);
        assertThrows(RegraNegocioException.class,
                () -> service.cadastrar(matricula(usuario(1), familia(2), departamento(3, false, 2), true)));

        var semVagas = departamento(4, true, 0);
        when(departamentos.findById(4)).thenReturn(Optional.of(semVagas));
        assertThrows(RegraNegocioException.class,
                () -> service.cadastrar(matricula(usuario(1), familia(2), departamento(4, true, 0), true)));

        var cheio = departamento(5, true, 1);
        when(departamentos.findById(5)).thenReturn(Optional.of(cheio));
        when(matriculas.countByDepartamento_IdAndAtivoTrue(5)).thenReturn(1L);
        assertThrows(RegraNegocioException.class,
                () -> service.cadastrar(matricula(usuario(1), familia(2), departamento(5, true, 1), true)));
        verify(matriculas, never()).save(any());
    }

    @Test
    void editaMatriculaExcluindoSeuProprioRegistroDaContagemDeVagas() {
        var existente = matricula(usuario(8), familia(8), departamento(8, true, 1), false);
        existente.setId(8);
        when(matriculas.findById(8)).thenReturn(Optional.of(existente));
        var usuario = usuario(1);
        var familia = familia(2);
        var departamento = departamento(3, true, 2);
        prepararRelacionamentos(usuario, familia, departamento);
        when(matriculas.countByDepartamento_IdAndAtivoTrueAndIdNot(3, 8)).thenReturn(1L);
        when(matriculas.save(any())).thenAnswer(invocacao -> invocacao.getArgument(0));

        var atualizado = matricula(usuario(1), familia(2), departamento(3, true, 2), true);
        atualizado.setDataInicioMatricula(LocalDate.of(2026, 12, 1));
        var resultado = service.editar(8, atualizado);

        assertSame(existente, resultado);
        assertSame(usuario, resultado.getUsuario());
        assertEquals(LocalDate.of(2026, 12, 1), resultado.getDataInicioMatricula());
        assertTrue(resultado.getAtivo());
        verify(matriculas).countByDepartamento_IdAndAtivoTrueAndIdNot(3, 8);
    }

    @Test
    void rejeitaRelacionamentosObrigatoriosAusentesOuNaoEncontrados() {
        Matricula semUsuario = new Matricula();
        assertThrows(RegraNegocioException.class, () -> service.cadastrar(semUsuario));

        Matricula usuarioAusente = matricula(usuario(99), familia(2), departamento(3, true, 1), true);
        when(usuarios.findById(99)).thenReturn(Optional.empty());
        assertThrows(RecursoNaoEncontradoException.class, () -> service.cadastrar(usuarioAusente));

        when(matriculas.findById(404)).thenReturn(Optional.empty());
        assertThrows(RecursoNaoEncontradoException.class, () -> service.buscarPorId(404));
        assertThrows(RecursoNaoEncontradoException.class,
                () -> service.editar(404, matricula(usuario(1), familia(2), departamento(3, true, 1), true)));
    }

    @Test
    void listaBuscaEExcluiMatriculaExistente() {
        Matricula matricula = matricula(usuario(1), familia(2), departamento(3, true, 1), true);
        when(matriculas.findAll()).thenReturn(List.of(matricula));
        when(matriculas.findById(1)).thenReturn(Optional.of(matricula));

        assertEquals(List.of(matricula), service.listar());
        assertSame(matricula, service.buscarPorId(1));
        service.excluir(1);
        verify(matriculas).delete(matricula);
    }

    private void prepararRelacionamentos(Usuario usuario, Familia familia, Departamento departamento) {
        when(usuarios.findById(usuario.getId())).thenReturn(Optional.of(usuario));
        when(familias.findById(familia.getId())).thenReturn(Optional.of(familia));
        when(departamentos.findById(departamento.getId())).thenReturn(Optional.of(departamento));
    }

    private static Usuario usuario(int id) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        return usuario;
    }

    private static Familia familia(int id) {
        Familia familia = new Familia();
        familia.setId(id);
        return familia;
    }

    private static Departamento departamento(int id, boolean ativo, Integer vagas) {
        Departamento departamento = new Departamento();
        departamento.setId(id);
        departamento.setAtivo(ativo);
        departamento.setQuantidadeVagas(vagas);
        return departamento;
    }

    private static Matricula matricula(Usuario usuario, Familia familia, Departamento departamento, boolean ativo) {
        Matricula matricula = new Matricula();
        matricula.setUsuario(usuario);
        matricula.setFamilia(familia);
        matricula.setDepartamento(departamento);
        matricula.setDataInicioMatricula(LocalDate.of(2026, 1, 1));
        matricula.setAtivo(ativo);
        return matricula;
    }
}
