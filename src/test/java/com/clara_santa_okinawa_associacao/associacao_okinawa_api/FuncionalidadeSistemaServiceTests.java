package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncionalidadeSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FuncionalidadeSistemaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.FuncionalidadeSistemaService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class FuncionalidadeSistemaServiceTests {

    @Test
    void listaFuncionalidadesEmOrdemPorIdConvertendoTodosOsCampos() {
        FuncionalidadeSistemaRepository repository = mock(FuncionalidadeSistemaRepository.class);
        FuncionalidadeSistema funcionalidade = new FuncionalidadeSistema();
        funcionalidade.setId(3);
        funcionalidade.setNome("Financeiro");
        funcionalidade.setDescricao("Acesso financeiro");
        funcionalidade.setCodigo("TELA_FINANCEIRO");
        when(repository.findAll(Sort.by("id"))).thenReturn(List.of(funcionalidade));

        var resposta = new FuncionalidadeSistemaService(repository).listar();

        assertEquals(1, resposta.size());
        assertEquals(3, resposta.getFirst().id());
        assertEquals("Financeiro", resposta.getFirst().nome());
        assertEquals("Acesso financeiro", resposta.getFirst().descricao());
        assertEquals("TELA_FINANCEIRO", resposta.getFirst().codigo());
        verify(repository).findAll(Sort.by("id"));
    }

    @Test
    void retornaListaVaziaQuandoNaoHaFuncionalidades() {
        FuncionalidadeSistemaRepository repository = mock(FuncionalidadeSistemaRepository.class);
        when(repository.findAll(Sort.by("id"))).thenReturn(List.of());

        assertEquals(List.of(), new FuncionalidadeSistemaService(repository).listar());
    }
}
