package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.financeiro.EntradaFinanceiraRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.EntradaFinanceira;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.EntradaFinanceiraRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.FamiliaRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.EntradasFinanceirasService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EntradasFinanceirasServiceTests {

    private static final int ENTRADA_ID = 10;
    private static final int USUARIO_ID = 20;
    private static final int FAMILIA_ANTERIOR_ID = 30;
    private static final int FAMILIA_ID = 40;
    private static final LocalDate DATA = LocalDate.of(2026, 6, 15);
    private static final BigDecimal VALOR = new BigDecimal("125.50");

    @Mock
    private EntradaFinanceiraRepository entradas;

    @Mock
    private FamiliaRepository familias;

    @InjectMocks
    private EntradasFinanceirasService service;

    @Nested
    @DisplayName("Criar entrada")
    class CriarTeste {

        @Test
        @DisplayName("Deve criar entrada sem família com os dados normalizados e o usuário responsável")
        void deveCriarEntradaSemFamilia() {
            when(entradas.save(any(EntradaFinanceira.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

            var criada = service.criar(pedido(null), USUARIO_ID);

            assertEquals(DATA, criada.getData());
            assertEquals("Doação", criada.getDescricao());
            assertEquals("Eventos", criada.getCategoria());
            assertEquals(VALOR, criada.getValor());
            assertEquals("Pendente", criada.getStatus());
            assertEquals(USUARIO_ID, criada.getFkUsuario());
            assertNull(criada.getFkFamilia());
            verify(entradas).save(criada);
            verifyNoInteractions(familias);
        }

        @Test
        @DisplayName("Deve criar entrada vinculada a uma família existente")
        void deveCriarEntradaComFamilia() {
            when(familias.existsById(FAMILIA_ID)).thenReturn(true);
            when(entradas.save(any(EntradaFinanceira.class))).thenAnswer(invocacao -> invocacao.getArgument(0));

            var criada = service.criar(pedido(FAMILIA_ID), USUARIO_ID);

            assertEquals(FAMILIA_ID, criada.getFkFamilia());
            assertEquals(USUARIO_ID, criada.getFkUsuario());
            verify(entradas).save(criada);
        }

        @ParameterizedTest
        @CsvSource({"' ab ',Eventos", "Doação,'   '"})
        @DisplayName("Deve rejeitar descrição curta após remover espaços ou categoria em branco")
        void deveRejeitarDescricaoOuCategoriaInvalida(String descricao, String categoria) {
            var dados = new EntradaFinanceiraRequest(DATA, descricao, categoria, VALOR, "Pendente", FAMILIA_ID);

            assertErro(HttpStatus.BAD_REQUEST, "Informe descrição e categoria válidas",
                    () -> service.criar(dados, USUARIO_ID));

            verifyNoInteractions(entradas, familias);
        }

        @Test
        @DisplayName("Deve rejeitar o cadastro sem gravar quando a família não existir")
        void deveRejeitarFamiliaInexistente() {
            when(familias.existsById(FAMILIA_ID)).thenReturn(false);

            assertErro(HttpStatus.NOT_FOUND, "Família não encontrada",
                    () -> service.criar(pedido(FAMILIA_ID), USUARIO_ID));

            verifyNoInteractions(entradas);
        }
    }

    @Nested
    @DisplayName("Editar entrada")
    class EditarTeste {

        @Test
        @DisplayName("Deve atualizar os dados e a família preservando o responsável original")
        void deveAtualizarEntradaPreservandoResponsavel() {
            var entrada = entradaExistente();
            var dados = new EntradaFinanceiraRequest(DATA, " Doação ", " Eventos ", VALOR, "Recebido", FAMILIA_ID);
            when(entradas.findById(ENTRADA_ID)).thenReturn(Optional.of(entrada));
            when(familias.existsById(FAMILIA_ID)).thenReturn(true);
            when(entradas.save(entrada)).thenReturn(entrada);

            assertSame(entrada, service.editar(ENTRADA_ID, dados));

            assertEquals(DATA, entrada.getData());
            assertEquals("Doação", entrada.getDescricao());
            assertEquals("Eventos", entrada.getCategoria());
            assertEquals(VALOR, entrada.getValor());
            assertEquals("Recebido", entrada.getStatus());
            assertEquals(FAMILIA_ID, entrada.getFkFamilia());
            assertEquals(USUARIO_ID, entrada.getFkUsuario());
            verify(entradas).save(entrada);
        }

        @Test
        @DisplayName("Deve retornar HTTP 404 ao editar uma entrada inexistente")
        void deveRejeitarEdicaoDeEntradaInexistente() {
            when(entradas.findById(ENTRADA_ID)).thenReturn(Optional.empty());

            assertErro(HttpStatus.NOT_FOUND, "Entrada não encontrada",
                    () -> service.editar(ENTRADA_ID, pedido(FAMILIA_ID)));

            verificarQueApenasBuscouEntrada();
            verifyNoInteractions(familias);
        }

        @Test
        @DisplayName("Deve preservar a entrada quando o novo vínculo familiar for inválido")
        void devePreservarDadosComFamiliaInexistente() {
            var entrada = entradaExistente();
            when(entradas.findById(ENTRADA_ID)).thenReturn(Optional.of(entrada));
            when(familias.existsById(FAMILIA_ID)).thenReturn(false);

            assertErro(HttpStatus.NOT_FOUND, "Família não encontrada",
                    () -> service.editar(ENTRADA_ID, pedido(FAMILIA_ID)));

            assertEquals(DATA.minusDays(1), entrada.getData());
            assertEquals("Entrada anterior", entrada.getDescricao());
            assertEquals("Contribuições", entrada.getCategoria());
            assertEquals(BigDecimal.TEN, entrada.getValor());
            assertEquals("Pendente", entrada.getStatus());
            assertEquals(FAMILIA_ANTERIOR_ID, entrada.getFkFamilia());
            assertEquals(USUARIO_ID, entrada.getFkUsuario());
            verificarQueApenasBuscouEntrada();
        }
    }

    @Nested
    @DisplayName("Confirmar entrada")
    class ConfirmarTeste {

        @Test
        @DisplayName("Deve mudar a entrada pendente para Recebido e gravar a alteração")
        void deveConfirmarEntradaPendente() {
            var entrada = entradaExistente();
            when(entradas.findById(ENTRADA_ID)).thenReturn(Optional.of(entrada));
            when(entradas.save(entrada)).thenReturn(entrada);

            assertSame(entrada, service.confirmar(ENTRADA_ID));

            assertEquals("Recebido", entrada.getStatus());
            assertEquals(USUARIO_ID, entrada.getFkUsuario());
            verify(entradas).save(entrada);
        }

        @Test
        @DisplayName("Deve retornar HTTP 409 ao confirmar novamente uma entrada recebida")
        void deveRejeitarEntradaJaRecebida() {
            var entrada = entradaExistente();
            entrada.setStatus("Recebido");
            when(entradas.findById(ENTRADA_ID)).thenReturn(Optional.of(entrada));

            assertErro(HttpStatus.CONFLICT, "Somente entrada pendente pode ser confirmada",
                    () -> service.confirmar(ENTRADA_ID));

            assertEquals("Recebido", entrada.getStatus());
            verificarQueApenasBuscouEntrada();
        }
    }

    @Nested
    @DisplayName("Listar e excluir entradas")
    class ListarEExcluirTeste {

        @Test
        @DisplayName("Deve listar as entradas retornadas pelo repositório")
        void deveListarEntradas() {
            var encontradas = List.of(entradaExistente());
            when(entradas.findAll()).thenReturn(encontradas);

            assertEquals(encontradas, service.listar());
        }

        @Test
        @DisplayName("Deve excluir a entrada encontrada pelo ID")
        void deveExcluirEntradaEncontrada() {
            var entrada = entradaExistente();
            when(entradas.findById(ENTRADA_ID)).thenReturn(Optional.of(entrada));

            service.excluir(ENTRADA_ID);

            verify(entradas).delete(entrada);
        }

        @Test
        @DisplayName("Deve retornar HTTP 404 sem excluir quando a entrada não existir")
        void deveRejeitarExclusaoDeEntradaInexistente() {
            when(entradas.findById(ENTRADA_ID)).thenReturn(Optional.empty());

            assertErro(HttpStatus.NOT_FOUND, "Entrada não encontrada", () -> service.excluir(ENTRADA_ID));

            verificarQueApenasBuscouEntrada();
        }
    }

    private void verificarQueApenasBuscouEntrada() {
        verify(entradas).findById(ENTRADA_ID);
        verifyNoMoreInteractions(entradas);
    }

    private static void assertErro(HttpStatus status, String motivo, Executable acao) {
        var erro = assertThrows(ResponseStatusException.class, acao);
        assertEquals(status, erro.getStatusCode());
        assertEquals(motivo, erro.getReason());
    }

    private static EntradaFinanceiraRequest pedido(Integer familiaId) {
        return new EntradaFinanceiraRequest(DATA, " Doação ", " Eventos ", VALOR, "Pendente", familiaId);
    }

    private static EntradaFinanceira entradaExistente() {
        var entrada = new EntradaFinanceira();
        entrada.setData(DATA.minusDays(1));
        entrada.setDescricao("Entrada anterior");
        entrada.setCategoria("Contribuições");
        entrada.setValor(BigDecimal.TEN);
        entrada.setStatus("Pendente");
        entrada.setFkUsuario(USUARIO_ID);
        entrada.setFkFamilia(FAMILIA_ANTERIOR_ID);
        return entrada;
    }
}
