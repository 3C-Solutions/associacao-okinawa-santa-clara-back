package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.noticia.NoticiaRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Imagem;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Noticia;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Noticia.Status;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RecursoNaoEncontradoException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RegraNegocioException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FuncaoSistemaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.ImagemConteudoRepository.Arquivo;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.NoticiaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.ImagemService;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.NoticiaService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NoticiaServiceTests {

    private static final int USUARIO_ID = 10;
    private static final int NOTICIA_ID = 20;
    private static final String FUNCAO = "Diretoria";
    private static final String TITULO_ANTERIOR = "Comunicado anterior";
    private static final LocalDate DATA_CRIACAO = LocalDate.of(2026, 6, 1);

    @Mock
    private NoticiaRepository noticias;

    @Mock
    private ImagemService imagens;

    @Mock
    private FuncaoSistemaRepository funcoes;

    @Mock
    private UsuarioRepository usuarios;

    @InjectMocks
    private NoticiaService service;

    @Nested
    @DisplayName("Consultar notícias e capas")
    class ConsultarTeste {

        @Test
        @DisplayName("Deve listar Todos como primeira opção de público")
        void deveListarPublicosComTodosPrimeiro() {
            when(funcoes.listarNomesParaNoticias()).thenReturn(List.of(FUNCAO, "Tesouraria"));

            assertEquals(List.of(Noticia.TODOS, FUNCAO, "Tesouraria"), service.listarPublicos());
        }

        @Test
        @DisplayName("Deve listar sem filtro explícito de status e manter a paginação da consulta")
        void deveListarSemFiltroDeStatus() {
            configurarFuncaoAtiva();
            var pagina = PageRequest.of(1, 2);
            var publicada = noticia();
            publicada.setStatus(Status.PUBLICADO);
            var resultados = new PageImpl<>(List.of(publicada), pagina, 3);
            when(noticias.listar(FUNCAO, false, false, Status.PUBLICADO, "Comunicado", pagina))
                    .thenReturn(resultados);

            var resposta = service.listar(USUARIO_ID, false, null, " Comunicado ", pagina);

            assertEquals(1, resposta.pagina());
            assertEquals(2, resposta.tamanho());
            assertEquals(2, resposta.totalPaginas());
            assertEquals(3, resposta.totalItens());
            var item = resposta.itens().getFirst();
            assertEquals(NOTICIA_ID, item.id());
            assertEquals(TITULO_ANTERIOR, item.titulo());
            assertEquals(Status.PUBLICADO, item.status());
            assertNull(item.imagemUrl());
        }

        @Test
        @DisplayName("Deve encaminhar o status explícito e o indicador de gestor ao repositório")
        void deveListarComFiltroDeStatus() {
            configurarFuncaoAtiva();
            var pagina = PageRequest.of(0, 5);
            when(noticias.listar(FUNCAO, true, true, Status.RASCUNHO, "", pagina))
                    .thenReturn(Page.empty(pagina));

            var resposta = service.listar(USUARIO_ID, true, Status.RASCUNHO, "   ", pagina);

            assertTrue(resposta.itens().isEmpty());
            assertEquals(0, resposta.totalItens());
        }

        @Test
        @DisplayName("Deve retornar a notícia visível com o endereço da capa")
        void deveConsultarNoticiaVisivelComCapa() {
            configurarFuncaoAtiva();
            var noticia = noticia();
            noticia.setStatus(Status.PUBLICADO);
            noticia.setImagem(new Imagem());
            when(noticias.buscarVisivel(NOTICIA_ID, FUNCAO, false)).thenReturn(Optional.of(noticia));

            var resposta = service.consultar(USUARIO_ID, false, NOTICIA_ID);

            assertEquals(NOTICIA_ID, resposta.id());
            assertEquals(DATA_CRIACAO, resposta.dataCriacao());
            assertEquals(TITULO_ANTERIOR, resposta.titulo());
            assertEquals("/noticias/" + NOTICIA_ID + "/imagem", resposta.imagemUrl());
        }

        @Test
        @DisplayName("Deve informar quando a notícia não estiver disponível para o usuário")
        void deveRejeitarConsultaDeNoticiaIndisponivel() {
            configurarFuncaoAtiva();
            when(noticias.buscarVisivel(NOTICIA_ID, FUNCAO, false)).thenReturn(Optional.empty());

            assertThrows(RecursoNaoEncontradoException.class,
                    () -> service.consultar(USUARIO_ID, false, NOTICIA_ID));
        }

        @Test
        @DisplayName("Deve retornar o arquivo da capa encontrado pela consulta de visibilidade")
        void deveCarregarCapaVisivel() {
            configurarFuncaoAtiva();
            var arquivo = mock(Arquivo.class);
            when(noticias.buscarCapa(NOTICIA_ID, FUNCAO, true)).thenReturn(Optional.of(arquivo));

            assertSame(arquivo, service.carregarCapa(USUARIO_ID, true, NOTICIA_ID));
        }

        @Test
        @DisplayName("Deve informar quando a capa não estiver disponível para o usuário")
        void deveRejeitarCapaIndisponivel() {
            configurarFuncaoAtiva();
            when(noticias.buscarCapa(NOTICIA_ID, FUNCAO, false)).thenReturn(Optional.empty());

            assertThrows(RecursoNaoEncontradoException.class,
                    () -> service.carregarCapa(USUARIO_ID, false, NOTICIA_ID));
        }

        @Test
        @DisplayName("Deve retornar HTTP 401 para conta sem acesso antes de consultar a capa")
        void deveRejeitarContaSemAcesso() {
            when(usuarios.buscarNomeFuncaoAtiva(USUARIO_ID)).thenReturn(Optional.empty());

            var erro = assertThrows(ResponseStatusException.class,
                    () -> service.carregarCapa(USUARIO_ID, false, NOTICIA_ID));

            assertEquals(HttpStatus.UNAUTHORIZED, erro.getStatusCode());
            verifyNoInteractions(noticias, imagens);
        }
    }

    @Nested
    @DisplayName("Cadastrar notícia")
    class CadastrarTeste {

        @Test
        @DisplayName("Deve cadastrar sem capa e normalizar o público Todos")
        void deveCadastrarParaTodosSemCapa() {
            when(noticias.save(any(Noticia.class))).thenReturn(noticia());

            assertEquals(NOTICIA_ID, service.cadastrar(dados(" tOdOs ", null), null));

            var cadastrada = capturarNoticiaGravada();
            assertEquals(Noticia.TODOS, cadastrada.getPublico());
            assertEquals("Novo comunicado", cadastrada.getTitulo());
            assertEquals("Aviso", cadastrada.getClassificacao());
            assertEquals("Conteúdo atualizado", cadastrada.getConteudo());
            assertEquals(Status.PUBLICADO, cadastrada.getStatus());
            assertNull(cadastrada.getImagem());
            verifyNoInteractions(imagens, funcoes);
        }

        @Test
        @DisplayName("Deve cadastrar a capa e gravar a notícia com o nome canônico da função")
        void deveCadastrarComCapaEPublicoPorFuncao() {
            var arquivo = arquivoDeCapa();
            var capa = new Imagem();
            when(funcoes.buscarNomeCanonico("diretoria")).thenReturn(Optional.of(FUNCAO));
            when(imagens.cadastrar(arquivo)).thenReturn(capa);
            when(noticias.save(any(Noticia.class))).thenReturn(noticia());

            assertEquals(NOTICIA_ID, service.cadastrar(dados(" diretoria ", false), arquivo));

            var cadastrada = capturarNoticiaGravada();
            assertEquals(FUNCAO, cadastrada.getPublico());
            assertSame(capa, cadastrada.getImagem());
        }

        @Test
        @DisplayName("Deve rejeitar público inexistente sem cadastrar a capa ou gravar a notícia")
        void deveRejeitarPublicoInvalido() {
            when(funcoes.buscarNomeCanonico("Inexistente")).thenReturn(Optional.empty());

            assertThrows(RegraNegocioException.class,
                    () -> service.cadastrar(dados("Inexistente", false), arquivoDeCapa()));

            verifyNoInteractions(noticias, imagens);
        }

        @Test
        @DisplayName("Deve rejeitar pedido de remoção de capa no cadastro")
        void deveRejeitarRemocaoDeCapaNoCadastro() {
            assertThrows(RegraNegocioException.class, () -> service.cadastrar(dados(Noticia.TODOS, true), null));

            verifyNoInteractions(noticias, imagens, funcoes);
        }

        private Noticia capturarNoticiaGravada() {
            var captor = ArgumentCaptor.forClass(Noticia.class);
            verify(noticias).save(captor.capture());
            return captor.getValue();
        }
    }

    @Nested
    @DisplayName("Editar notícia e alterar status")
    class EditarTeste {

        @Test
        @DisplayName("Deve atualizar os dados e preservar a capa quando não houver mudança de imagem")
        void devePreservarCapaAtual() {
            var capa = new Imagem();
            var noticia = noticia();
            noticia.setImagem(capa);
            configurarNoticiaParaAlterar(noticia);

            service.editar(USUARIO_ID, NOTICIA_ID, dados(Noticia.TODOS, false), null);

            assertEquals("Novo comunicado", noticia.getTitulo());
            assertEquals("Aviso", noticia.getClassificacao());
            assertEquals("Conteúdo atualizado", noticia.getConteudo());
            assertEquals(Status.PUBLICADO, noticia.getStatus());
            assertSame(capa, noticia.getImagem());
            verificarQueApenasBuscouNoticiaParaAlterar();
            verifyNoInteractions(imagens);
        }

        @Test
        @DisplayName("Deve incluir capa sem solicitar limpeza quando não havia imagem anterior")
        void deveIncluirPrimeiraCapa() {
            var noticia = noticia();
            var arquivo = arquivoDeCapa();
            var capa = new Imagem();
            configurarNoticiaParaAlterar(noticia);
            when(imagens.cadastrar(arquivo)).thenReturn(capa);

            service.editar(USUARIO_ID, NOTICIA_ID, dados(Noticia.TODOS, false), arquivo);

            assertSame(capa, noticia.getImagem());
            verify(imagens).cadastrar(arquivo);
            verifyNoMoreInteractions(imagens);
            verificarQueApenasBuscouNoticiaParaAlterar();
        }

        @Test
        @DisplayName("Deve substituir a capa e solicitar a limpeza da anterior depois do flush")
        void deveSubstituirCapa() {
            var anterior = new Imagem();
            var noticia = noticia();
            noticia.setImagem(anterior);
            var arquivo = arquivoDeCapa();
            var nova = new Imagem();
            configurarNoticiaParaAlterar(noticia);
            when(imagens.cadastrar(arquivo)).thenReturn(nova);

            service.editar(USUARIO_ID, NOTICIA_ID, dados(Noticia.TODOS, false), arquivo);

            assertSame(nova, noticia.getImagem());
            var ordem = inOrder(imagens, noticias);
            ordem.verify(imagens).cadastrar(arquivo);
            ordem.verify(noticias).flush();
            ordem.verify(imagens).excluirOrfa(anterior);
        }

        @Test
        @DisplayName("Deve remover a capa e solicitar sua limpeza depois do flush")
        void deveRemoverCapa() {
            var capa = new Imagem();
            var noticia = noticia();
            noticia.setImagem(capa);
            configurarNoticiaParaAlterar(noticia);

            service.editar(USUARIO_ID, NOTICIA_ID, dados(Noticia.TODOS, true), null);

            assertNull(noticia.getImagem());
            var ordem = inOrder(noticias, imagens);
            ordem.verify(noticias).flush();
            ordem.verify(imagens).excluirOrfa(capa);
            verifyNoMoreInteractions(imagens);
        }

        @Test
        @DisplayName("Deve preservar os dados e a capa se o pedido combinar envio e remoção")
        void deveRejeitarEnvioComRemocao() {
            var capa = new Imagem();
            var noticia = noticia();
            noticia.setImagem(capa);
            configurarNoticiaParaAlterar(noticia);

            assertThrows(RegraNegocioException.class,
                    () -> service.editar(USUARIO_ID, NOTICIA_ID, dados(Noticia.TODOS, true), arquivoDeCapa()));

            assertEquals(TITULO_ANTERIOR, noticia.getTitulo());
            assertEquals("Informativo", noticia.getClassificacao());
            assertEquals("Conteúdo anterior", noticia.getConteudo());
            assertEquals(Status.RASCUNHO, noticia.getStatus());
            assertEquals(FUNCAO, noticia.getPublico());
            assertSame(capa, noticia.getImagem());
            verificarQueApenasBuscouNoticiaParaAlterar();
            verifyNoInteractions(imagens, funcoes);
        }

        @Test
        @DisplayName("Deve alterar o status sem tocar na capa")
        void deveAlterarStatus() {
            var noticia = noticia();
            var capa = new Imagem();
            noticia.setImagem(capa);
            configurarNoticiaParaAlterar(noticia);

            service.alterarStatus(USUARIO_ID, NOTICIA_ID, Status.PUBLICADO);

            assertEquals(Status.PUBLICADO, noticia.getStatus());
            assertSame(capa, noticia.getImagem());
            verificarQueApenasBuscouNoticiaParaAlterar();
            verifyNoInteractions(imagens);
        }

        private void verificarQueApenasBuscouNoticiaParaAlterar() {
            verify(noticias).buscarParaAlterar(NOTICIA_ID, FUNCAO);
            verifyNoMoreInteractions(noticias);
        }
    }

    @Nested
    @DisplayName("Excluir notícia")
    class ExcluirTeste {

        @Test
        @DisplayName("Deve excluir a notícia sem capa sem acionar o serviço de imagem")
        void deveExcluirNoticiaSemCapa() {
            var noticia = noticia();
            configurarNoticiaParaAlterar(noticia);

            service.excluir(USUARIO_ID, NOTICIA_ID);

            verify(noticias).buscarParaAlterar(NOTICIA_ID, FUNCAO);
            verify(noticias).delete(noticia);
            verifyNoMoreInteractions(noticias);
            verifyNoInteractions(imagens);
        }

        @Test
        @DisplayName("Deve excluir a notícia e fazer flush antes de solicitar a limpeza da capa")
        void deveExcluirNoticiaComCapa() {
            var capa = new Imagem();
            var noticia = noticia();
            noticia.setImagem(capa);
            configurarNoticiaParaAlterar(noticia);

            service.excluir(USUARIO_ID, NOTICIA_ID);

            var ordem = inOrder(noticias, imagens);
            ordem.verify(noticias).delete(noticia);
            ordem.verify(noticias).flush();
            ordem.verify(imagens).excluirOrfa(capa);
        }
    }

    private void configurarFuncaoAtiva() {
        when(usuarios.buscarNomeFuncaoAtiva(USUARIO_ID)).thenReturn(Optional.of(FUNCAO));
    }

    private void configurarNoticiaParaAlterar(Noticia noticia) {
        configurarFuncaoAtiva();
        when(noticias.buscarParaAlterar(NOTICIA_ID, FUNCAO)).thenReturn(Optional.of(noticia));
    }

    private static Noticia noticia() {
        var noticia = new Noticia(DATA_CRIACAO);
        ReflectionTestUtils.setField(noticia, "id", NOTICIA_ID);
        noticia.atualizar(TITULO_ANTERIOR, "Informativo", "Conteúdo anterior", Status.RASCUNHO, FUNCAO);
        return noticia;
    }

    private static NoticiaRequest dados(String publico, Boolean removerImagem) {
        return new NoticiaRequest(" Novo comunicado ", " Aviso ", " Conteúdo atualizado ", Status.PUBLICADO,
                publico, removerImagem);
    }

    private static MockMultipartFile arquivoDeCapa() {
        return new MockMultipartFile("imagem", "capa.png", "image/png", new byte[]{1});
    }
}
