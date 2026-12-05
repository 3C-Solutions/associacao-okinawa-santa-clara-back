package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Departamento;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Familia;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Imagem;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RecursoEmUsoException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RecursoNaoEncontradoException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RegraNegocioException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.DepartamentoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FamiliaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.MatriculaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.DepartamentoService;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.ImagemService;
import org.junit.jupiter.api.Test;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DepartamentoServiceTests {
    private final DepartamentoRepository departamentos = mock(DepartamentoRepository.class);
    private final MatriculaRepository matriculas = mock(MatriculaRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final FamiliaRepository familias = mock(FamiliaRepository.class);
    private final ImagemService imagens = mock(ImagemService.class);
    private final DepartamentoService service =
            new DepartamentoService(departamentos, matriculas, usuarios, familias, imagens);

    @Test
    void cadastraDepartamentoValidandoRelacionamentosEImagemObrigatoria() {
        prepararRelacionamentos();
        Imagem imagem = imagem(30);
        MultipartFile arquivo = mock(MultipartFile.class);
        when(imagens.cadastrar(arquivo)).thenReturn(imagem);
        when(departamentos.save(any())).thenAnswer(invocacao -> invocacao.getArgument(0));
        Departamento novo = departamento("Karate", true, 10);

        Departamento salvo = service.cadastrar(novo, arquivo);

        assertSame(imagem, salvo.getImagem());
        assertEquals(1, salvo.getResponsavelDepartamento().getId());
        assertEquals(2, salvo.getFamilia().getId());
        verify(departamentos).save(novo);
    }

    @Test
    void recusaNomeObrigatorioOuDuplicadoEConflitoDeDiaHorario() {
        Departamento semNome = departamento(" ", true, 5);
        assertThrows(RegraNegocioException.class, () -> service.cadastrar(semNome, mock(MultipartFile.class)));

        when(departamentos.existsByNomeIgnoreCase("Karate")).thenReturn(true);
        assertThrows(RegraNegocioException.class,
                () -> service.cadastrar(departamento(" Karate ", true, 5), mock(MultipartFile.class)));

        when(departamentos.existsByNomeIgnoreCase("Karate")).thenReturn(false);
        when(departamentos.existsByDiaSemanaIgnoreCaseAndHorarioAndAtivoTrue("Quarta", LocalTime.of(18, 0)))
                .thenReturn(true);
        assertThrows(RegraNegocioException.class,
                () -> service.cadastrar(departamento("Karate", true, 5), mock(MultipartFile.class)));
        verifyNoInteractions(imagens);
        verify(departamentos, never()).save(any());
    }

    @Test
    void validaVagasResponsavelEFamiliaAntesDePersistir() {
        prepararRelacionamentos();
        Departamento semVagas = departamento("Karate", true, 0);
        assertThrows(RegraNegocioException.class,
                () -> service.cadastrar(semVagas, mock(MultipartFile.class)));

        Departamento semResponsavel = departamento("Karate", true, 5);
        semResponsavel.setResponsavelDepartamento(null);
        assertThrows(RegraNegocioException.class,
                () -> service.cadastrar(semResponsavel, mock(MultipartFile.class)));

        when(usuarios.findById(1)).thenReturn(Optional.empty());
        assertThrows(RecursoNaoEncontradoException.class,
                () -> service.cadastrar(departamento("Karate", true, 5), mock(MultipartFile.class)));
        verify(departamentos, never()).save(any());
    }

    @Test
    void editarMantemImagemAtualQuandoNaoRecebeNovoArquivo() {
        Departamento atual = departamento("Karate", true, 5);
        atual.setId(8);
        Imagem existente = imagem(40);
        atual.setImagem(existente);
        when(departamentos.findById(8)).thenReturn(Optional.of(atual));
        prepararRelacionamentos();
        when(departamentos.save(any())).thenAnswer(invocacao -> invocacao.getArgument(0));
        Departamento alterado = departamento("Karatê", true, 7);
        alterado.setDescricao("Aulas avançadas");

        Departamento salvo = service.editar(8, alterado, null);

        assertSame(existente, salvo.getImagem());
        assertEquals("Karatê", salvo.getNome());
        assertEquals("Aulas avançadas", salvo.getDescricao());
        verify(imagens, never()).editar(any(), any());
        verify(imagens, never()).cadastrar(any());
    }

    @Test
    void editarSubstituiImagemExistenteOuCadastraQuandoNaoHaviaImagem() {
        MultipartFile arquivo = mock(MultipartFile.class);
        when(arquivo.isEmpty()).thenReturn(false);
        prepararRelacionamentos();
        when(departamentos.save(any())).thenAnswer(invocacao -> invocacao.getArgument(0));

        Departamento comImagem = departamento("Karate", true, 5);
        comImagem.setId(8);
        comImagem.setImagem(imagem(40));
        when(departamentos.findById(8)).thenReturn(Optional.of(comImagem));
        service.editar(8, departamento("Karate", true, 5), arquivo);
        verify(imagens).editar(40, arquivo);

        Departamento semImagem = departamento("Karate", true, 5);
        semImagem.setId(9);
        when(departamentos.findById(9)).thenReturn(Optional.of(semImagem));
        Imagem nova = imagem(41);
        when(imagens.cadastrar(arquivo)).thenReturn(nova);
        assertSame(nova, service.editar(9, departamento("Karate", true, 5), arquivo).getImagem());
    }

    @Test
    void impedeExclusaoComMatriculasEExcluiImagemOrfaAposRemoverDepartamento() {
        Departamento departamento = departamento("Karate", true, 5);
        departamento.setId(8);
        departamento.setImagem(imagem(40));
        when(departamentos.findById(8)).thenReturn(Optional.of(departamento));
        when(matriculas.existsByDepartamento_Id(8)).thenReturn(true);
        assertThrows(RecursoEmUsoException.class, () -> service.excluir(8));
        verify(departamentos, never()).delete(any(Departamento.class));

        when(matriculas.existsByDepartamento_Id(8)).thenReturn(false);
        service.excluir(8);
        verify(departamentos).delete(departamento);
        verify(imagens).excluirOrfa(departamento.getImagem());
    }

    @Test
    void buscarListarAtivosEAusenciaDoDepartamento() {
        Departamento departamento = departamento("Karate", true, 5);
        departamento.setId(8);
        when(departamentos.findAll()).thenReturn(List.of(departamento));
        when(departamentos.findByAtivoTrueOrderByNomeAsc()).thenReturn(List.of(departamento));
        when(departamentos.findById(8)).thenReturn(Optional.of(departamento));
        when(departamentos.findById(99)).thenReturn(Optional.empty());

        assertEquals(List.of(departamento), service.listar());
        assertEquals(List.of(departamento), service.listarAtivos());
        assertSame(departamento, service.buscarPorId(8));
        assertThrows(RecursoNaoEncontradoException.class, () -> service.buscarPorId(99));
    }

    private void prepararRelacionamentos() {
        Usuario responsavel = new Usuario();
        responsavel.setId(1);
        Familia familia = new Familia();
        familia.setId(2);
        when(usuarios.findById(1)).thenReturn(Optional.of(responsavel));
        when(familias.findById(2)).thenReturn(Optional.of(familia));
    }

    private static Departamento departamento(String nome, boolean ativo, int vagas) {
        Usuario responsavel = new Usuario();
        responsavel.setId(1);
        Familia familia = new Familia();
        familia.setId(2);
        Departamento departamento = new Departamento();
        departamento.setNome(nome);
        departamento.setDescricao("Aulas");
        departamento.setDiaSemana("Quarta");
        departamento.setHorario(LocalTime.of(18, 0));
        departamento.setAtivo(ativo);
        departamento.setQuantidadeVagas(vagas);
        departamento.setResponsavelDepartamento(responsavel);
        departamento.setFamilia(familia);
        return departamento;
    }

    private static Imagem imagem(int id) {
        Imagem imagem = new Imagem();
        imagem.setId(id);
        return imagem;
    }
}
