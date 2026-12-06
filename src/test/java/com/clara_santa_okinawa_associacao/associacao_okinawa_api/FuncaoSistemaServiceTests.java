package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.funcao.sistema.FuncaoSistemaCreateRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.funcao.sistema.FuncaoSistemaFuncionalidadesRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.funcao.sistema.FuncaoSistemaResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.funcionalidade.sistema.FuncionalidadeSistemaResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncaoSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncionalidadeSistema;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.AlreadyExistsByNomeException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.NotExistsByIdException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RegraNegocioException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FuncaoSistemaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FuncionalidadeSistemaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.FuncaoSistemaService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FuncaoSistemaServiceTests {

    private static final int FUNCAO_ID = 10;
    private static final String NOME = "Diretoria";
    private static final String DESCRICAO = "Administração da associação";

    @Mock
    private FuncaoSistemaRepository funcoes;

    @Mock
    private FuncionalidadeSistemaRepository funcionalidades;

    @InjectMocks
    private FuncaoSistemaService service;

    @Nested
    @DisplayName("Cadastrar função")
    class CadastrarTeste {

        @Test
        @DisplayName("Deve salvar a função com o nome sem espaços nas pontas e vincular as funcionalidades")
        void deveCadastrarFuncaoComFuncionalidades() {
            var agenda = funcionalidade(1, "Agenda");
            var noticias = funcionalidade(2, "Notícias");
            var pedido = new FuncaoSistemaCreateRequest(" Diretoria ", DESCRICAO, Set.of(1, 2));
            when(funcionalidades.findAllById(pedido.idsFuncionalidades())).thenReturn(List.of(noticias, agenda));
            when(funcoes.save(any(FuncaoSistema.class))).thenAnswer(invocacao -> {
                FuncaoSistema cadastrada = invocacao.getArgument(0);
                cadastrada.setId(FUNCAO_ID);
                return cadastrada;
            });

            var resposta = service.cadastrar(pedido);

            assertEquals(new FuncaoSistemaResponse(FUNCAO_ID, NOME, DESCRICAO), resposta);
            verify(funcoes).existsByNomeNormalizado(NOME);
            var captor = ArgumentCaptor.forClass(FuncaoSistema.class);
            verify(funcoes).save(captor.capture());
            assertEquals(NOME, captor.getValue().getNome());
            assertEquals(Set.of(agenda, noticias), captor.getValue().getFuncionalidades());
        }

        @Test
        @DisplayName("Deve rejeitar o nome reservado Todos mesmo com espaços e letras em caixa diferente")
        void deveRejeitarNomeReservado() {
            var pedido = new FuncaoSistemaCreateRequest(" tOdOs ", DESCRICAO, Set.of(1));

            assertThrows(RegraNegocioException.class, () -> service.cadastrar(pedido));

            verifyNoInteractions(funcoes, funcionalidades);
        }

        @Test
        @DisplayName("Deve rejeitar nome duplicado antes de buscar funcionalidades ou gravar a função")
        void deveRejeitarNomeDuplicado() {
            var pedido = new FuncaoSistemaCreateRequest(" Diretoria ", DESCRICAO, Set.of(1));
            when(funcoes.existsByNomeNormalizado(NOME)).thenReturn(true);

            assertThrows(AlreadyExistsByNomeException.class, () -> service.cadastrar(pedido));

            verify(funcoes).existsByNomeNormalizado(NOME);
            verifyNoMoreInteractions(funcoes);
            verifyNoInteractions(funcionalidades);
        }

        @Test
        @DisplayName("Deve informar os IDs ausentes em ordem e impedir a gravação")
        void deveRejeitarFuncionalidadesInexistentes() {
            var pedido = new FuncaoSistemaCreateRequest(NOME, DESCRICAO, Set.of(9, 1, 3));
            when(funcionalidades.findAllById(pedido.idsFuncionalidades()))
                    .thenReturn(List.of(funcionalidade(1, "Agenda")));

            var erro = assertThrows(NotExistsByIdException.class, () -> service.cadastrar(pedido));

            assertEquals("Funcionalidades não encontradas: [3, 9]", erro.getMessage());
            verify(funcoes).existsByNomeNormalizado(NOME);
            verifyNoMoreInteractions(funcoes);
        }
    }

    @Nested
    @DisplayName("Consultar funções")
    class ConsultarTeste {

        @Test
        @DisplayName("Deve solicitar a listagem por ID e retornar as funções encontradas")
        void deveListarFuncoesPorId() {
            var diretoria = funcao();
            var tesouraria = new FuncaoSistema();
            tesouraria.setId(20);
            tesouraria.setNome("Tesouraria");
            when(funcoes.findAll(Sort.by("id"))).thenReturn(List.of(diretoria, tesouraria));

            assertEquals(List.of(
                    new FuncaoSistemaResponse(FUNCAO_ID, NOME, DESCRICAO),
                    new FuncaoSistemaResponse(20, "Tesouraria", null)
            ), service.listar());
            verify(funcoes).findAll(Sort.by("id"));
        }

        @Test
        @DisplayName("Deve retornar a função com as funcionalidades ordenadas pelo ID")
        void deveDetalharFuncaoComFuncionalidadesOrdenadas() {
            var funcao = funcao(funcionalidade(2, "Notícias"), funcionalidade(1, "Agenda"));
            when(funcoes.buscarComFuncionalidades(FUNCAO_ID)).thenReturn(Optional.of(funcao));

            var resposta = service.buscar(FUNCAO_ID);

            assertEquals(FUNCAO_ID, resposta.id());
            assertEquals(NOME, resposta.nome());
            assertEquals(DESCRICAO, resposta.descricao());
            assertEquals(List.of(
                    new FuncionalidadeSistemaResponse(1, "Agenda", "Acesso a Agenda", "PERMISSAO_1"),
                    new FuncionalidadeSistemaResponse(2, "Notícias", "Acesso a Notícias", "PERMISSAO_2")
            ), resposta.funcionalidades());
        }

        @Test
        @DisplayName("Deve informar quando a função consultada não existir")
        void deveInformarFuncaoInexistente() {
            when(funcoes.buscarComFuncionalidades(FUNCAO_ID)).thenReturn(Optional.empty());

            var erro = assertThrows(NotExistsByIdException.class, () -> service.buscar(FUNCAO_ID));

            assertEquals("Função do sistema não encontrada: " + FUNCAO_ID, erro.getMessage());
        }
    }

    @Nested
    @DisplayName("Atualizar funcionalidades da função")
    class AtualizarFuncionalidadesTeste {

        @Test
        @DisplayName("Deve preservar a coleção sem alterar os vínculos quando os IDs forem os mesmos")
        void deveManterColecaoComOsMesmosIds() {
            var agenda = funcionalidade(1, "Agenda");
            var noticias = funcionalidade(2, "Notícias");
            var funcao = funcao();
            var colecao = Set.of(agenda, noticias);
            funcao.setFuncionalidades(colecao);
            var pedido = new FuncaoSistemaFuncionalidadesRequest(Set.of(1, 2));
            configurarAtualizacao(funcao, pedido, List.of(noticias, agenda));

            var resposta = service.atualizarFuncionalidades(FUNCAO_ID, pedido);

            assertSame(colecao, funcao.getFuncionalidades());
            assertEquals(List.of(1, 2),
                    resposta.funcionalidades().stream().map(FuncionalidadeSistemaResponse::id).toList());
            verify(funcoes).saveAndFlush(funcao);
        }

        @Test
        @DisplayName("Deve atualizar os vínculos na mesma coleção quando os IDs mudarem")
        void deveSubstituirVinculosNaMesmaColecao() {
            var agenda = funcionalidade(1, "Agenda");
            var noticias = funcionalidade(2, "Notícias");
            var financeiro = funcionalidade(3, "Financeiro");
            var funcao = funcao(agenda, noticias);
            var colecao = funcao.getFuncionalidades();
            var pedido = new FuncaoSistemaFuncionalidadesRequest(Set.of(2, 3));
            configurarAtualizacao(funcao, pedido, List.of(financeiro, noticias));

            var resposta = service.atualizarFuncionalidades(FUNCAO_ID, pedido);

            assertSame(colecao, funcao.getFuncionalidades());
            assertEquals(Set.of(noticias, financeiro), colecao);
            assertEquals(List.of(2, 3),
                    resposta.funcionalidades().stream().map(FuncionalidadeSistemaResponse::id).toList());
            verify(funcoes).saveAndFlush(funcao);
        }

        @Test
        @DisplayName("Deve remover todos os vínculos quando receber um conjunto vazio")
        void deveRemoverTodasAsFuncionalidades() {
            var funcao = funcao(funcionalidade(1, "Agenda"));
            var colecao = funcao.getFuncionalidades();
            var pedido = new FuncaoSistemaFuncionalidadesRequest(Set.of());
            configurarAtualizacao(funcao, pedido, List.of());

            var resposta = service.atualizarFuncionalidades(FUNCAO_ID, pedido);

            assertSame(colecao, funcao.getFuncionalidades());
            assertTrue(colecao.isEmpty());
            assertTrue(resposta.funcionalidades().isEmpty());
            verify(funcoes).saveAndFlush(funcao);
        }

        @Test
        @DisplayName("Deve rejeitar a atualização sem alterar os vínculos quando faltarem funcionalidades")
        void deveRejeitarAtualizacaoComIdsInexistentes() {
            var agenda = funcionalidade(1, "Agenda");
            var noticias = funcionalidade(2, "Notícias");
            var funcao = funcao(agenda);
            var colecao = funcao.getFuncionalidades();
            var pedido = new FuncaoSistemaFuncionalidadesRequest(Set.of(9, 2, 3));
            when(funcoes.buscarComFuncionalidades(FUNCAO_ID)).thenReturn(Optional.of(funcao));
            when(funcionalidades.findAllById(pedido.idsFuncionalidades())).thenReturn(List.of(noticias));

            var erro = assertThrows(NotExistsByIdException.class,
                    () -> service.atualizarFuncionalidades(FUNCAO_ID, pedido));

            assertEquals("Funcionalidades não encontradas: [3, 9]", erro.getMessage());
            assertSame(colecao, funcao.getFuncionalidades());
            assertEquals(Set.of(agenda), colecao);
            verify(funcoes).buscarComFuncionalidades(FUNCAO_ID);
            verifyNoMoreInteractions(funcoes);
        }

        @Test
        @DisplayName("Deve rejeitar função inexistente antes de buscar ou gravar vínculos")
        void deveRejeitarAtualizacaoDeFuncaoInexistente() {
            var pedido = new FuncaoSistemaFuncionalidadesRequest(Set.of(1));
            when(funcoes.buscarComFuncionalidades(FUNCAO_ID)).thenReturn(Optional.empty());

            var erro = assertThrows(NotExistsByIdException.class,
                    () -> service.atualizarFuncionalidades(FUNCAO_ID, pedido));

            assertEquals("Função do sistema não encontrada: " + FUNCAO_ID, erro.getMessage());
            verify(funcoes).buscarComFuncionalidades(FUNCAO_ID);
            verifyNoMoreInteractions(funcoes);
            verifyNoInteractions(funcionalidades);
        }

        private void configurarAtualizacao(FuncaoSistema funcao, FuncaoSistemaFuncionalidadesRequest pedido,
                                          List<FuncionalidadeSistema> encontradas) {
            when(funcoes.buscarComFuncionalidades(FUNCAO_ID)).thenReturn(Optional.of(funcao));
            when(funcionalidades.findAllById(pedido.idsFuncionalidades())).thenReturn(encontradas);
            when(funcoes.saveAndFlush(funcao)).thenReturn(funcao);
        }
    }

    private static FuncaoSistema funcao(FuncionalidadeSistema... funcionalidades) {
        var funcao = new FuncaoSistema();
        funcao.setId(FUNCAO_ID);
        funcao.setNome(NOME);
        funcao.setDescricao(DESCRICAO);
        funcao.setFuncionalidades(new LinkedHashSet<>(List.of(funcionalidades)));
        return funcao;
    }

    private static FuncionalidadeSistema funcionalidade(int id, String nome) {
        var funcionalidade = new FuncionalidadeSistema();
        funcionalidade.setId(id);
        funcionalidade.setNome(nome);
        funcionalidade.setDescricao("Acesso a " + nome);
        funcionalidade.setCodigo("PERMISSAO_" + id);
        return funcionalidade;
    }
}
