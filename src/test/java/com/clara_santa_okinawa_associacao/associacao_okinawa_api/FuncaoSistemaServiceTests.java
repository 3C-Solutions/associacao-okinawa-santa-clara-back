package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.funcao.sistema.FuncaoSistemaCreateRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.funcao.sistema.FuncaoSistemaFuncionalidadesRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncaoSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncionalidadeSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.AlreadyExistsByNomeException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.NotExistsByIdException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RegraNegocioException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FuncaoSistemaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FuncionalidadeSistemaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.FuncaoSistemaService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FuncaoSistemaServiceTests {
    private final FuncaoSistemaRepository funcoes = mock(FuncaoSistemaRepository.class);
    private final FuncionalidadeSistemaRepository funcionalidades = mock(FuncionalidadeSistemaRepository.class);
    private final FuncaoSistemaService service = new FuncaoSistemaService(funcoes, funcionalidades);

    @Test
    void cadastraFuncaoNormalizandoNomeEAssociandoPermissoes() {
        var request = new FuncaoSistemaCreateRequest("  Diretoria ", "Gestão", Set.of(1, 2));
        when(funcionalidades.findAllById(request.idsFuncionalidades()))
                .thenReturn(List.of(funcionalidade(2, "TELA_B"), funcionalidade(1, "TELA_A")));
        when(funcoes.save(any())).thenAnswer(invocacao -> {
            FuncaoSistema funcao = invocacao.getArgument(0);
            funcao.setId(7);
            return funcao;
        });

        var resposta = service.cadastrar(request);

        assertEquals(7, resposta.id());
        assertEquals("Diretoria", resposta.nome());
        var captor = org.mockito.ArgumentCaptor.forClass(FuncaoSistema.class);
        verify(funcoes).save(captor.capture());
        assertEquals(Set.of(1, 2), captor.getValue().getFuncionalidades().stream()
                .map(FuncionalidadeSistema::getId).collect(java.util.stream.Collectors.toSet()));
    }

    @Test
    void rejeitaNomeReservadoDuplicadoEIdsDeFuncionalidadesAusentes() {
        assertThrows(RegraNegocioException.class, () -> service.cadastrar(
                new FuncaoSistemaCreateRequest("Todos", null, Set.of(1))));
        verifyNoInteractions(funcoes, funcionalidades);

        when(funcoes.existsByNomeNormalizado("Diretoria")).thenReturn(true);
        assertThrows(AlreadyExistsByNomeException.class, () -> service.cadastrar(
                new FuncaoSistemaCreateRequest("Diretoria", null, Set.of(1))));
        verifyNoInteractions(funcionalidades);

        when(funcoes.existsByNomeNormalizado("Conselho")).thenReturn(false);
        when(funcionalidades.findAllById(Set.of(1, 3))).thenReturn(List.of(funcionalidade(1, "TELA_A")));
        assertThrows(NotExistsByIdException.class, () -> service.cadastrar(
                new FuncaoSistemaCreateRequest("Conselho", null, Set.of(1, 3))));
        verify(funcoes, never()).save(any());
    }

    @Test
    void buscaDetalheComPermissoesOrdenadasEInformaAusenciaDaFuncao() {
        FuncaoSistema funcao = funcaoCom(funcionalidade(2, "TELA_B"), funcionalidade(1, "TELA_A"));
        when(funcoes.buscarComFuncionalidades(5)).thenReturn(Optional.of(funcao));

        var detalhe = service.buscar(5);

        assertEquals(2, detalhe.funcionalidades().size());
        assertEquals(1, detalhe.funcionalidades().getFirst().id());
        when(funcoes.buscarComFuncionalidades(99)).thenReturn(Optional.empty());
        assertThrows(NotExistsByIdException.class, () -> service.buscar(99));
    }

    @Test
    void atualizaColecaoGerenciadaERejeitaPermissoesOuFuncaoInexistentes() {
        FuncaoSistema funcao = funcaoCom(funcionalidade(1, "TELA_A"));
        when(funcoes.buscarComFuncionalidades(5)).thenReturn(Optional.of(funcao));
        when(funcionalidades.findAllById(Set.of(2))).thenReturn(List.of(funcionalidade(2, "TELA_B")));
        when(funcoes.saveAndFlush(any())).thenAnswer(invocacao -> invocacao.getArgument(0));

        var resposta = service.atualizarFuncionalidades(5, new FuncaoSistemaFuncionalidadesRequest(Set.of(2)));
        assertEquals(List.of(2), resposta.funcionalidades().stream()
                .map(item -> item.id()).toList());
        assertEquals(Set.of(2), funcao.getFuncionalidades().stream()
                .map(FuncionalidadeSistema::getId).collect(java.util.stream.Collectors.toSet()));

        when(funcionalidades.findAllById(Set.of(3))).thenReturn(List.of());
        assertThrows(NotExistsByIdException.class, () -> service.atualizarFuncionalidades(
                5, new FuncaoSistemaFuncionalidadesRequest(Set.of(3))));
        when(funcoes.buscarComFuncionalidades(99)).thenReturn(Optional.empty());
        assertThrows(NotExistsByIdException.class, () -> service.atualizarFuncionalidades(
                99, new FuncaoSistemaFuncionalidadesRequest(Set.of())));
    }

    @Test
    void listarRetornaListaVaziaSemRegistros() {
        when(funcoes.findAll(Sort.by("id"))).thenReturn(List.of());
        assertEquals(List.of(), service.listar());
    }

    private static FuncaoSistema funcaoCom(FuncionalidadeSistema... funcionalidades) {
        FuncaoSistema funcao = new FuncaoSistema();
        funcao.setId(5);
        funcao.setNome("Diretoria");
        funcao.setDescricao("Gestão");
        funcao.setFuncionalidades(new HashSet<>(List.of(funcionalidades)));
        return funcao;
    }

    private static FuncionalidadeSistema funcionalidade(int id, String codigo) {
        FuncionalidadeSistema funcionalidade = new FuncionalidadeSistema();
        funcionalidade.setId(id);
        funcionalidade.setNome(codigo);
        funcionalidade.setDescricao(codigo);
        funcionalidade.setCodigo(codigo);
        return funcionalidade;
    }
}
