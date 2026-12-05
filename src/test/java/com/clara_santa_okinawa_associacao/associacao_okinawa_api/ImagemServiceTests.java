package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Imagem;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.ImagemConteudo;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RecursoEmUsoException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RecursoNaoEncontradoException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.exceptions.RegraNegocioException;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.DepartamentoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.ImagemConteudoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.ImagemConteudoRepository.Arquivo;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.ImagemRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.NoticiaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.ImagemService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImagemServiceTests {

    private static final int IMAGEM_ID = 10;
    private static final int UM_MIB = 1024 * 1024;
    private static final String URL = "/imagens/" + IMAGEM_ID + "/arquivo";

    @Mock
    private ImagemRepository imagens;

    @Mock
    private ImagemConteudoRepository conteudos;

    @Mock
    private DepartamentoRepository departamentos;

    @Mock
    private NoticiaRepository noticias;

    @InjectMocks
    private ImagemService service;

    @Nested
    @DisplayName("Cadastrar imagem")
    class CadastrarTeste {

        @ParameterizedTest
        @CsvSource({"capa.png, image/png", "capa.jpg, image/jpeg", "capa.webp, image/webp"})
        @DisplayName("Deve gravar os metadados, a URL e os bytes de PNG, JPEG e WebP")
        void deveCadastrarFormatoPermitido(String nome, String tipo) {
            byte[] bytes = {1, 2, 3};
            var arquivo = new MockMultipartFile("imagem", nome, tipo, bytes);
            configurarIdNoCadastro();

            var imagem = service.cadastrar(arquivo);

            assertEquals(IMAGEM_ID, imagem.getId());
            assertEquals(nome, imagem.getNomeOriginal());
            assertEquals(tipo, imagem.getTipoConteudo());
            assertEquals((long) bytes.length, imagem.getTamanho());
            assertNull(imagem.getNomeArquivo());
            assertEquals(URL, imagem.getUrl());
            var captor = ArgumentCaptor.forClass(ImagemConteudo.class);
            var ordem = inOrder(imagens, conteudos);
            ordem.verify(imagens).save(imagem);
            ordem.verify(conteudos).save(captor.capture());
            assertConteudo(captor.getValue(), imagem, bytes);
        }

        @Test
        @DisplayName("Deve aceitar arquivo com exatamente 1 MiB")
        void deveAceitarTamanhoMaximo() {
            byte[] bytes = new byte[UM_MIB];
            var arquivo = arquivoPng(bytes);
            configurarIdNoCadastro();

            var imagem = service.cadastrar(arquivo);

            assertEquals((long) UM_MIB, imagem.getTamanho());
            var captor = ArgumentCaptor.forClass(ImagemConteudo.class);
            verify(conteudos).save(captor.capture());
            assertConteudo(captor.getValue(), imagem, bytes);
        }

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        @DisplayName("Deve rejeitar arquivo ausente ou vazio antes de gravar")
        void deveRejeitarArquivoAusenteOuVazio(boolean semArquivo) {
            var arquivo = semArquivo ? null : arquivoPng(new byte[0]);

            assertArquivoInvalido(arquivo, "O arquivo da imagem é obrigatório.");
        }

        @Test
        @DisplayName("Deve rejeitar arquivo com um byte acima do limite")
        void deveRejeitarArquivoAcimaDoLimite() {
            var arquivo = arquivoPng(new byte[UM_MIB + 1]);

            assertArquivoInvalido(arquivo, "A imagem deve ter no máximo 1 MB.");
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = "image/gif")
        @DisplayName("Deve rejeitar tipo MIME ausente ou não permitido")
        void deveRejeitarTipoInvalido(String tipo) {
            var arquivo = new MockMultipartFile("imagem", "capa", tipo, new byte[]{1});

            assertArquivoInvalido(arquivo, "Formato inválido. Use PNG, JPG ou WebP.");
        }

        @Test
        @DisplayName("Deve propagar a falha de leitura sem gravar os metadados nem os bytes")
        void deveRejeitarArquivoComFalhaDeLeitura() throws IOException {
            var arquivo = mock(MultipartFile.class);
            var causa = new IOException("falha simulada de leitura");
            when(arquivo.getSize()).thenReturn(3L);
            when(arquivo.getContentType()).thenReturn("image/png");
            when(arquivo.getBytes()).thenThrow(causa);

            var erro = assertThrows(UncheckedIOException.class, () -> service.cadastrar(arquivo));

            assertSame(causa, erro.getCause());
            verifyNoInteractions(imagens, conteudos);
        }

        private void configurarIdNoCadastro() {
            when(imagens.save(any(Imagem.class))).thenAnswer(invocacao -> {
                Imagem imagem = invocacao.getArgument(0);
                imagem.setId(IMAGEM_ID);
                return imagem;
            });
        }

        private void assertArquivoInvalido(MultipartFile arquivo, String mensagem) {
            var erro = assertThrows(RegraNegocioException.class, () -> service.cadastrar(arquivo));
            assertEquals(mensagem, erro.getMessage());
            verifyNoInteractions(imagens, conteudos);
        }
    }

    @Nested
    @DisplayName("Editar imagem")
    class EditarTeste {

        @Test
        @DisplayName("Deve atualizar os metadados e substituir os bytes do conteúdo existente")
        void deveSubstituirConteudoExistente() {
            var imagem = imagemExistente();
            var conteudo = new ImagemConteudo(imagem, new byte[]{1});
            byte[] bytes = {2, 3};
            when(imagens.findById(IMAGEM_ID)).thenReturn(Optional.of(imagem));
            when(conteudos.findById(IMAGEM_ID)).thenReturn(Optional.of(conteudo));

            assertSame(imagem, service.editar(IMAGEM_ID, arquivoPng(bytes)));

            assertEquals("capa.png", imagem.getNomeOriginal());
            assertEquals("image/png", imagem.getTipoConteudo());
            assertEquals((long) bytes.length, imagem.getTamanho());
            assertNull(imagem.getNomeArquivo());
            assertEquals(URL, imagem.getUrl());
            assertConteudo(conteudo, imagem, bytes);
            verify(conteudos).findById(IMAGEM_ID);
            verifyNoMoreInteractions(conteudos);
        }

        @Test
        @DisplayName("Deve gravar os bytes quando o cadastro legado só tiver metadados")
        void deveCriarConteudoDeImagemLegada() {
            var imagem = imagemExistente();
            byte[] bytes = {2, 3};
            when(imagens.findById(IMAGEM_ID)).thenReturn(Optional.of(imagem));
            when(conteudos.findById(IMAGEM_ID)).thenReturn(Optional.empty());

            assertSame(imagem, service.editar(IMAGEM_ID, arquivoPng(bytes)));

            var captor = ArgumentCaptor.forClass(ImagemConteudo.class);
            verify(conteudos).save(captor.capture());
            assertConteudo(captor.getValue(), imagem, bytes);
        }

        @Test
        @DisplayName("Deve bloquear a edição direta de imagem vinculada a notícia")
        void deveBloquearEdicaoDeCapa() {
            when(noticias.existsByImagem_Id(IMAGEM_ID)).thenReturn(true);

            assertThrows(RecursoEmUsoException.class, () -> service.editar(IMAGEM_ID, arquivoPng(new byte[]{1})));

            verifyNoInteractions(imagens, conteudos);
        }

        @Test
        @DisplayName("Deve informar quando a edição receber um ID inexistente")
        void deveRejeitarEdicaoDeImagemInexistente() {
            when(imagens.findById(IMAGEM_ID)).thenReturn(Optional.empty());

            assertThrows(RecursoNaoEncontradoException.class,
                    () -> service.editar(IMAGEM_ID, arquivoPng(new byte[]{1})));

            verifyNoInteractions(conteudos);
        }
    }

    @Nested
    @DisplayName("Consultar imagens")
    class ConsultarTeste {

        @Test
        @DisplayName("Deve listar imagens pela consulta que exclui capas de notícias")
        void deveListarSemCapasDeNoticias() {
            var encontradas = List.of(imagemExistente());
            when(imagens.listarSemCapasDeNoticias()).thenReturn(encontradas);

            assertEquals(encontradas, service.listar());
        }

        @Test
        @DisplayName("Deve retornar os metadados da imagem disponível para consulta")
        void deveBuscarImagemDisponivel() {
            var imagem = imagemExistente();
            when(imagens.buscarSemCapasDeNoticias(IMAGEM_ID)).thenReturn(Optional.of(imagem));

            assertSame(imagem, service.buscarPorId(IMAGEM_ID));
        }

        @Test
        @DisplayName("Deve informar quando a imagem não estiver disponível para consulta")
        void deveRejeitarConsultaDeImagemIndisponivel() {
            when(imagens.buscarSemCapasDeNoticias(IMAGEM_ID)).thenReturn(Optional.empty());

            assertThrows(RecursoNaoEncontradoException.class, () -> service.buscarPorId(IMAGEM_ID));
        }

        @Test
        @DisplayName("Deve retornar o arquivo disponibilizado pelo repositório")
        void deveCarregarArquivoDisponivel() {
            var arquivo = mock(Arquivo.class);
            when(conteudos.buscar(IMAGEM_ID)).thenReturn(Optional.of(arquivo));

            assertSame(arquivo, service.carregar(IMAGEM_ID));
        }

        @Test
        @DisplayName("Deve informar quando o arquivo não estiver disponível")
        void deveRejeitarArquivoIndisponivel() {
            when(conteudos.buscar(IMAGEM_ID)).thenReturn(Optional.empty());

            assertThrows(RecursoNaoEncontradoException.class, () -> service.carregar(IMAGEM_ID));
        }
    }

    @Nested
    @DisplayName("Excluir imagem e limpar órfãs")
    class ExcluirTeste {

        @Test
        @DisplayName("Deve excluir os bytes antes dos metadados quando a imagem estiver sem vínculos")
        void deveExcluirImagemSemVinculos() {
            var imagem = imagemExistente();
            when(imagens.findById(IMAGEM_ID)).thenReturn(Optional.of(imagem));

            service.excluir(IMAGEM_ID);

            verify(noticias).existsByImagem_Id(IMAGEM_ID);
            verify(departamentos).existsByImagem_Id(IMAGEM_ID);
            verificarOrdemDaExclusao(imagem);
        }

        @Test
        @DisplayName("Deve bloquear a exclusão direta de imagem vinculada a departamento")
        void deveBloquearExclusaoComDepartamento() {
            when(imagens.findById(IMAGEM_ID)).thenReturn(Optional.of(imagemExistente()));
            when(departamentos.existsByImagem_Id(IMAGEM_ID)).thenReturn(true);

            assertThrows(RecursoEmUsoException.class, () -> service.excluir(IMAGEM_ID));

            verify(imagens).findById(IMAGEM_ID);
            verifyNoMoreInteractions(imagens);
            verifyNoInteractions(conteudos);
        }

        @Test
        @DisplayName("Deve bloquear a exclusão direta de capa de notícia")
        void deveBloquearExclusaoDeCapa() {
            when(noticias.existsByImagem_Id(IMAGEM_ID)).thenReturn(true);

            assertThrows(RecursoEmUsoException.class, () -> service.excluir(IMAGEM_ID));

            verifyNoInteractions(imagens, conteudos, departamentos);
        }

        @Test
        @DisplayName("Deve informar quando o ID de exclusão não existir")
        void deveRejeitarExclusaoDeImagemInexistente() {
            when(imagens.findById(IMAGEM_ID)).thenReturn(Optional.empty());

            assertThrows(RecursoNaoEncontradoException.class, () -> service.excluir(IMAGEM_ID));

            verify(imagens).findById(IMAGEM_ID);
            verifyNoMoreInteractions(imagens);
            verifyNoInteractions(conteudos, departamentos);
        }

        @Test
        @DisplayName("Deve preservar imagem ainda vinculada a departamento durante a limpeza de órfãs")
        void devePreservarImagemDeDepartamento() {
            when(departamentos.existsByImagem_Id(IMAGEM_ID)).thenReturn(true);

            service.excluirOrfa(imagemExistente());

            verifyNoInteractions(imagens, conteudos);
        }

        @Test
        @DisplayName("Deve preservar imagem ainda vinculada a notícia durante a limpeza de órfãs")
        void devePreservarImagemDeNoticia() {
            when(noticias.existsByImagem_Id(IMAGEM_ID)).thenReturn(true);

            service.excluirOrfa(imagemExistente());

            verifyNoInteractions(imagens, conteudos);
        }

        @Test
        @DisplayName("Deve excluir os bytes e depois os metadados da imagem órfã")
        void deveExcluirImagemOrfa() {
            var imagem = imagemExistente();

            service.excluirOrfa(imagem);

            verify(departamentos).existsByImagem_Id(IMAGEM_ID);
            verify(noticias).existsByImagem_Id(IMAGEM_ID);
            verificarOrdemDaExclusao(imagem);
        }

        private void verificarOrdemDaExclusao(Imagem imagem) {
            var ordem = inOrder(conteudos, imagens);
            ordem.verify(conteudos).excluirConteudo(IMAGEM_ID);
            ordem.verify(imagens).delete(imagem);
        }
    }

    private static void assertConteudo(ImagemConteudo conteudo, Imagem imagem, byte[] bytes) {
        assertSame(imagem, ReflectionTestUtils.getField(conteudo, "imagem"));
        assertArrayEquals(bytes, (byte[]) ReflectionTestUtils.getField(conteudo, "conteudo"));
    }

    private static Imagem imagemExistente() {
        var imagem = new Imagem();
        imagem.setId(IMAGEM_ID);
        imagem.setNomeArquivo("arquivo-legado.jpg");
        imagem.setNomeOriginal("antiga.jpg");
        imagem.setTipoConteudo("image/jpeg");
        imagem.setTamanho(1L);
        imagem.setUrl(URL);
        return imagem;
    }

    private static MockMultipartFile arquivoPng(byte[] bytes) {
        return new MockMultipartFile("imagem", "capa.png", "image/png", bytes);
    }
}
