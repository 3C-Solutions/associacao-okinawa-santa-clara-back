package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.financeiro.DashboardFinanceiroResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.financeiro.LancamentoFinanceiroResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.financeiro.ResumoFinanceiroResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Anuidade;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Despesas;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.EntradaFinanceira;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Mensalidade;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Pagamento;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.PagamentoDepartamento;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.AnuidadeRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.DespesasRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.EntradaFinanceiraRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.MensalidadeRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.PagamentoDepartamentoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.PagamentoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.FinanceiroDashboardService;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@ExtendWith(MockitoExtension.class)
class FinanceiroDashboardTest {

    @Mock
    private DespesasRepository despesas;

    @Mock
    private PagamentoRepository pagamentos;

    @Mock
    private PagamentoDepartamentoRepository pagamentosDepartamento;

    @Mock
    private AnuidadeRepository anuidades;

    @Mock
    private MensalidadeRepository mensalidades;

    @Mock
    private EntradaFinanceiraRepository entradas;

    @Mock
    private EntradaFinanceira primeiraEntrada;

    @Mock
    private EntradaFinanceira segundaEntrada;

    @InjectMocks
    private FinanceiroDashboardService service;

    @Nested
    @DisplayName("Cálculo e ordenação do dashboard")
    class CalcularDashboardTeste {

        @Test
        @DisplayName("Deve montar o dashboard com os lançamentos financeiros e calcular os saldos")
        void deveMontarDashboardECalcularSaldosCorretamente() {
            Anuidade anuidade = criarAnuidade(1, "100.00");
            Mensalidade mensalidade = criarMensalidade(2, "50.00");

            configurarEntrada(primeiraEntrada,
                    1, LocalDate.of(2026, 11, 5), "Doação", "Doação", "30.00", "Recebido"
            );

            configurarEntrada(segundaEntrada,
                    2, LocalDate.of(2026, 11, 6), "Evento", "Evento", "40.00", "Pendente"
            );

            Despesas despesa1 = criarDespesa(
                    1, LocalDate.of(2026, 11, 7), "Material", "Compras", "20.00", "Pago"
            );

            Despesas despesa2 = criarDespesa(
                    2, LocalDate.of(2026, 10, 7), "Transporte", "Transporte", "10.00", "Pago"
            );

            Despesas despesa3 = criarDespesa(
                    3, LocalDate.of(2026, 11, 8), "Conta", "Contas", "500.00", "Pendente"
            );

            Pagamento pagamento1 = criarPagamento(
                    1, 1, 10, LocalDate.of(2026, 11, 3), "Confirmado"
            );

            Pagamento pagamento2 = criarPagamento(
                    2, 999, 11, null, "Pendente"
            );

            PagamentoDepartamento pagamentoDepartamento = criarPagamentoDepartamento(
                    1, 2, 5, LocalDate.of(2026, 11, 4), "Pago"
            );

            Mockito.when(anuidades.findAll()).thenReturn(List.of(anuidade));
            Mockito.when(mensalidades.findAll()).thenReturn(List.of(mensalidade));
            Mockito.when(entradas.findAll()).thenReturn(List.of(primeiraEntrada, segundaEntrada));
            Mockito.when(despesas.findAll()).thenReturn(List.of(despesa1, despesa2, despesa3));
            Mockito.when(pagamentos.findAll()).thenReturn(List.of(pagamento1, pagamento2));
            Mockito.when(pagamentosDepartamento.findAll()).thenReturn(List.of(pagamentoDepartamento));

            DashboardFinanceiroResponse resultado = service.dashboard(2026, 11);

            Assertions.assertEquals(new BigDecimal("160.00"), resultado.resumo().saldoMensal());
            Assertions.assertEquals(new BigDecimal("150.00"), resultado.resumo().saldoAnual());
            Assertions.assertEquals(new BigDecimal("180.00"), resultado.resumo().entradasAnuais());
            Assertions.assertEquals(new BigDecimal("30.00"), resultado.resumo().saidasAnuais());
            Assertions.assertEquals(new BigDecimal("1700.00"), resultado.resumo().variacaoMensal());
            Assertions.assertEquals(7, resultado.lancamentos().size());

            LancamentoFinanceiroResponse entradaPendente = resultado.lancamentos().get(2);
            Assertions.assertEquals("ENT-2", entradaPendente.id());
            Assertions.assertEquals("Pendente", entradaPendente.status());
            LancamentoFinanceiroResponse entradaConfirmada = resultado.lancamentos().get(3);
            Assertions.assertEquals("ENT-1", entradaConfirmada.id());
            Assertions.assertEquals("Confirmado", entradaConfirmada.status());

            LancamentoFinanceiroResponse mensalidadeLancada = resultado.lancamentos().get(4);
            Assertions.assertEquals("PDE-1", mensalidadeLancada.id());
            Assertions.assertTrue(mensalidadeLancada.bloqueado());
            Assertions.assertEquals(new BigDecimal("50.00"), mensalidadeLancada.valor());

            LancamentoFinanceiroResponse anuidadeLancada = resultado.lancamentos().get(5);
            Assertions.assertEquals("PAG-1", anuidadeLancada.id());
            Assertions.assertTrue(anuidadeLancada.bloqueado());
            Assertions.assertEquals(new BigDecimal("100.00"), anuidadeLancada.valor());
        }

        @Test
        @DisplayName("Deve ordenar os lançamentos por data decrescente e identificador crescente")
        void deveOrdenarLancamentosPorDataEDepoisPorIdentificador() {
            Mockito.when(despesas.findAll()).thenReturn(List.of(
                    criarDespesa(2, LocalDate.of(2026, 11, 10), "Despesa 2", "Outros", "10.00", "Pago"),
                    criarDespesa(1, LocalDate.of(2026, 11, 10), "Despesa 1", "Outros", "10.00", "Pago"),
                    criarDespesa(3, LocalDate.of(2026, 11, 9), "Despesa 3", "Outros", "10.00", "Pago")));

            DashboardFinanceiroResponse resultado = service.dashboard(2026, 11);

            Assertions.assertEquals(3, resultado.lancamentos().size());
            Assertions.assertEquals("DES-1", resultado.lancamentos().get(0).id());
            Assertions.assertEquals("DES-2", resultado.lancamentos().get(1).id());
            Assertions.assertEquals("DES-3", resultado.lancamentos().get(2).id());
        }

        @Test
        @DisplayName("Deve ignorar despesas e pagamentos sem data")
        void deveIgnorarDespesasEPagamentosSemData() {
            Despesas despesaSemData = criarDespesa(1, null, "Despesa", "Outros", "10.00", "Pago");

            Mockito.when(despesas.findAll()).thenReturn(List.of(despesaSemData));
            Mockito.when(pagamentos.findAll()).thenReturn(List.of(
                    criarPagamento(1, 999, 2, null, "Pendente")));
            Mockito.when(pagamentosDepartamento.findAll()).thenReturn(List.of(
                    criarPagamentoDepartamento(1, 999, 3, null, "Pendente")));

            DashboardFinanceiroResponse resultado = service.dashboard(2026, 11);

            Assertions.assertTrue(resultado.lancamentos().isEmpty());
            Assertions.assertEquals(BigDecimal.ZERO, resultado.resumo().saldoMensal());
            Assertions.assertEquals(null, resultado.resumo().variacaoMensal());
        }

        @Test
        @DisplayName("Deve calcular a variação mensal quando o saldo anterior é negativo")
        void deveCalcularVariacaoMensalQuandoSaldoAnteriorForNegativo() {
            Mockito.when(despesas.findAll()).thenReturn(List.of(
                    criarDespesa(1, LocalDate.of(2026, 10, 10), "Despesa anterior", "Outros", "20.00", "Pago"),
                    criarDespesa(2, LocalDate.of(2026, 11, 10), "Despesa atual", "Outros", "10.00", "Pago")));

            ResumoFinanceiroResponse resumo = service.dashboard(2026, 11).resumo();

            Assertions.assertEquals(new BigDecimal("-10.00"), resumo.saldoMensal());
            Assertions.assertEquals(new BigDecimal("-30.00"), resumo.saldoAnual());
            Assertions.assertEquals(new BigDecimal("50.00"), resumo.variacaoMensal());
        }

        @Test
        @DisplayName("Deve retornar variação nula quando não houver saldo no mês anterior")
        void deveRetornarVariacaoNulaQuandoSaldoAnteriorForZero() {
            Mockito.when(despesas.findAll()).thenReturn(List.of(
                    criarDespesa(1, LocalDate.of(2026, 11, 10), "Despesa", "Outros", "10.00", "Pago")));

            ResumoFinanceiroResponse resumo = service.dashboard(2026, 11).resumo();

            Assertions.assertEquals(null, resumo.variacaoMensal());
        }

        @Test
        @DisplayName("Deve considerar dezembro do ano anterior no cálculo de janeiro")
        void deveConsiderarDezembroDoAnoAnteriorNoCalculoDeJaneiro() {
            Mockito.when(despesas.findAll()).thenReturn(List.of(
                    criarDespesa(1, LocalDate.of(2025, 12, 10), "Despesa anterior", "Outros", "100.00", "Pago"),
                    criarDespesa(2, LocalDate.of(2026, 1, 10), "Despesa atual", "Outros", "50.00", "Pago")));

            ResumoFinanceiroResponse resumo = service.dashboard(2026, 1).resumo();

            Assertions.assertEquals(new BigDecimal("-50.00"), resumo.saldoMensal());
            Assertions.assertEquals(new BigDecimal("-50.00"), resumo.saldoAnual());
            Assertions.assertEquals(new BigDecimal("50.00"), resumo.variacaoMensal());
        }

        @Test
        @DisplayName("Deve incluir no saldo apenas valores confirmados do período")
        void deveConsiderarSomenteValoresConfirmadosDoPeriodo() {
            Anuidade anuidade = criarAnuidade(1, "100.10");
            Mensalidade mensalidade = criarMensalidade(2, "50.20");
            Pagamento pagamento = criarPagamento(1, 1, 10, LocalDate.of(2026, 11, 1), " Confirmado ");
            PagamentoDepartamento pagamentoDepartamento =
                    criarPagamentoDepartamento(2, 2, 5, LocalDate.of(2026, 11, 2), "Pago");
            Mockito.when(anuidades.findAll()).thenReturn(List.of(anuidade));
            Mockito.when(mensalidades.findAll()).thenReturn(List.of(mensalidade));
            Mockito.when(pagamentos.findAll()).thenReturn(List.of(pagamento));
            Mockito.when(pagamentosDepartamento.findAll()).thenReturn(List.of(pagamentoDepartamento));
            Mockito.when(despesas.findAll()).thenReturn(List.of(
                    criarDespesa(1, LocalDate.of(2026, 11, 3), "Material", "Outros", "20.05", "Pago"),
                    criarDespesa(2, LocalDate.of(2026, 10, 3), "Transporte", "Outros", "10.00", "Pago"),
                    criarDespesa(3, LocalDate.of(2026, 11, 4), "Compra", "Outros", "999.00", "Pendente"),
                    criarDespesa(4, LocalDate.of(2025, 11, 4), "Conta antiga", "Outros", "999.00", "Pago"),
                    criarDespesa(5, LocalDate.of(2026, 11, 5), "Conta recusada", "Outros", "999.00", "Recusado")));

            ResumoFinanceiroResponse resumo = service.dashboard(2026, 11).resumo();

            Assertions.assertEquals(0, new BigDecimal("130.25").compareTo(resumo.saldoMensal()));
            Assertions.assertEquals(0, new BigDecimal("120.25").compareTo(resumo.saldoAnual()));
            Assertions.assertEquals(0, new BigDecimal("150.30").compareTo(resumo.entradasAnuais()));
            Assertions.assertEquals(0, new BigDecimal("30.05").compareTo(resumo.saidasAnuais()));
            Assertions.assertEquals(0, new BigDecimal("1402.50").compareTo(resumo.variacaoMensal()));
        }

        @Test
        @DisplayName("Deve retornar saldo zero e variação nula sem movimentação")
        void deveRetornarSaldoZeroEVariacaoNulaSemMovimentacao() {
            ResumoFinanceiroResponse resumo = service.dashboard(2026, 11).resumo();

            Assertions.assertEquals(0, BigDecimal.ZERO.compareTo(resumo.saldoMensal()));
            Assertions.assertEquals(null, resumo.variacaoMensal());
        }
    }

    @Nested
    @DisplayName("Validação de período e de lançamentos")
    class ValidarDashboardTeste {

        @Test
        @DisplayName("Deve lançar exceção quando o pagamento não possuir anuidade válida")
        void deveLancarExcecaoQuandoPagamentoNaoPossuirAnuidadeValida() {
            Mockito.when(pagamentos.findAll()).thenReturn(List.of(
                    criarPagamento(8, 99, 2, LocalDate.of(2026, 11, 10), "Pago")));

            ResponseStatusException exception = Assertions.assertThrows(ResponseStatusException.class,
                    () -> service.dashboard(2026, 11));

            Assertions.assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
            Assertions.assertEquals("Pagamento sem Anuidade valida: 8", exception.getReason());
        }

        @Test
        @DisplayName("Deve lançar exceção quando o pagamento de departamento não possuir mensalidade válida")
        void deveLancarExcecaoQuandoPagamentoDepartamentoNaoPossuirMensalidadeValida() {
            Mockito.when(pagamentosDepartamento.findAll()).thenReturn(List.of(
                    criarPagamentoDepartamento(9, 99, 3, LocalDate.of(2026, 11, 10), "Pago")));

            ResponseStatusException exception = Assertions.assertThrows(ResponseStatusException.class,
                    () -> service.dashboard(2026, 11));

            Assertions.assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
            Assertions.assertEquals("PagamentoDepartamento sem Mensalidade valida: 9", exception.getReason());
        }

        @Test
        @DisplayName("Deve lançar exceção quando o ano for menor que o permitido")
        void deveLancarExcecaoQuandoAnoForMenorQueOPermitido() {
            ResponseStatusException exception = Assertions.assertThrows(ResponseStatusException.class,
                    () -> service.dashboard(1999, 1));

            Assertions.assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
            Assertions.assertEquals("Ano ou mes invalido", exception.getReason());
            verificarQueRepositoriosNaoForamConsultados();
        }

        @Test
        @DisplayName("Deve lançar exceção quando o ano for maior que o permitido")
        void deveLancarExcecaoQuandoAnoForMaiorQueOPermitido() {
            ResponseStatusException exception = Assertions.assertThrows(ResponseStatusException.class,
                    () -> service.dashboard(2101, 1));

            Assertions.assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
            verificarQueRepositoriosNaoForamConsultados();
        }

        @Test
        @DisplayName("Deve lançar exceção quando o mês for menor que o permitido")
        void deveLancarExcecaoQuandoMesForMenorQueOPermitido() {
            ResponseStatusException exception = Assertions.assertThrows(ResponseStatusException.class,
                    () -> service.dashboard(2026, 0));

            Assertions.assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
            verificarQueRepositoriosNaoForamConsultados();
        }

        @Test
        @DisplayName("Deve lançar exceção quando o mês for maior que o permitido")
        void deveLancarExcecaoQuandoMesForMaiorQueOPermitido() {
            ResponseStatusException exception = Assertions.assertThrows(ResponseStatusException.class,
                    () -> service.dashboard(2026, 13));

            Assertions.assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
            verificarQueRepositoriosNaoForamConsultados();
        }

        @Test
        @DisplayName("Deve lançar exceção quando o valor de uma entrada financeira estiver ausente")
        void deveLancarExcecaoQuandoValorDaEntradaEstiverAusente() {
            Mockito.when(primeiraEntrada.getId()).thenReturn(1);
            Mockito.when(primeiraEntrada.getData()).thenReturn(LocalDate.of(2026, 11, 10));
            Mockito.when(entradas.findAll()).thenReturn(List.of(primeiraEntrada));

            ResponseStatusException exception = Assertions.assertThrows(ResponseStatusException.class,
                    () -> service.dashboard(2026, 11));

            Assertions.assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
            Assertions.assertEquals("Valor financeiro ausente no banco", exception.getReason());
        }
    }

    @Nested
    @DisplayName("Exportação do dashboard para XLSX")
    class ExportarXlsxTeste {

        @Test
        @DisplayName("Deve exportar uma planilha com os lançamentos financeiros")
        void deveExportarPlanilhaComLancamentosFinanceiros() throws Exception {
            Despesas despesa1 = criarDespesa(
                    1, LocalDate.of(2026, 11, 10), "Compra de material", "Compras", "12.345", "Pago"
            );

            Despesas despesa2 = criarDespesa(
                    2, null, "Despesa sem data", "Outros", "20.00", "Pago"
            );

            configurarEntrada(primeiraEntrada,
                    1, LocalDate.of(2026, 11, 11), "Doação recebida", "Doação", "100.00", "Recebido"
            );

            configurarEntrada(segundaEntrada,
                    2, LocalDate.of(2026, 11, 12), "Evento", "Evento", "50.00", "Pendente"
            );

            Mockito.when(despesas.findAll()).thenReturn(List.of(despesa1, despesa2));
            Mockito.when(entradas.findAll()).thenReturn(List.of(primeiraEntrada, segundaEntrada));

            byte[] arquivo = service.exportarXlsx(2026, 11, null, null, null, null, null);

            Assertions.assertTrue(arquivo != null);
            Assertions.assertTrue(arquivo.length > 0);

            try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(arquivo))) {
                XSSFSheet planilha = workbook.getSheet("Financeiro");

                Assertions.assertTrue(planilha != null);
                Assertions.assertEquals(4, planilha.getPhysicalNumberOfRows());
                Assertions.assertEquals("Data", planilha.getRow(0).getCell(0).getStringCellValue());
                Assertions.assertEquals("Descrição", planilha.getRow(0).getCell(1).getStringCellValue());
                Assertions.assertEquals("Compra de material", planilha.getRow(1).getCell(1).getStringCellValue());
                Assertions.assertEquals(12.35, planilha.getRow(1).getCell(4).getNumericCellValue(), 0.001);
                Assertions.assertEquals("Pago", planilha.getRow(1).getCell(5).getStringCellValue());
                Assertions.assertEquals("Doação recebida", planilha.getRow(2).getCell(1).getStringCellValue());
                Assertions.assertEquals("Recebido", planilha.getRow(2).getCell(5).getStringCellValue());
                Assertions.assertEquals("Pendente", planilha.getRow(3).getCell(5).getStringCellValue());
            }
        }

        @Test
        @DisplayName("Deve filtrar a exportação por período, tipo, status e busca")
        void deveFiltrarExportacaoPorPeriodoTipoStatusEBusca() throws Exception {
            Despesas despesa1 = criarDespesa(
                    1, LocalDate.of(2026, 11, 10),
                    "Conta de água", "Utilidades", "30.00", "Pago"
            );

            Despesas despesa2 = criarDespesa(
                    2, LocalDate.of(2026, 11, 15),
                    "Compra de papel", "Administrativo", "20.00", "Pendente"
            );

            configurarEntrada(primeiraEntrada,
                    1, LocalDate.of(2026, 11, 15),
                    "Mensalidade familiar", "Anuidade", "100.00", "Recebido"
            );

            configurarEntrada(segundaEntrada,
                    2, LocalDate.of(2026, 11, 16),
                    "Doação", "Doação", "50.00", "Recebido"
            );

            Mockito.when(despesas.findAll()).thenReturn(List.of(despesa1, despesa2));
            Mockito.when(entradas.findAll()).thenReturn(List.of(primeiraEntrada, segundaEntrada));

            byte[] arquivo = service.exportarXlsx(2026, 11,
                    LocalDate.of(2026, 11, 15), LocalDate.of(2026, 11, 15),
                    " entrada ", " pago ", " ANUIDADE ");

            try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(arquivo))) {
                XSSFSheet planilha = workbook.getSheet("Financeiro");

                Assertions.assertEquals(2, planilha.getPhysicalNumberOfRows());
                Assertions.assertEquals("Mensalidade familiar", planilha.getRow(1).getCell(1).getStringCellValue());
                Assertions.assertEquals("Entrada", planilha.getRow(1).getCell(3).getStringCellValue());
                Assertions.assertEquals("Recebido", planilha.getRow(1).getCell(5).getStringCellValue());
            }
        }

        @Test
        @DisplayName("Deve filtrar a exportação por saída e status pendente")
        void deveFiltrarExportacaoPorSaidaEStatusPendente() throws Exception {
            Despesas despesa1 = criarDespesa(
                    1, LocalDate.of(2026, 11, 10), "Conta de luz", "Utilidades", "80.00", "Pendente"
            );

            Despesas despesa2 = criarDespesa(
                    2, LocalDate.of(2026, 11, 11), "Compra", "Outros", "20.00", "Pago"
            );

            configurarEntrada(primeiraEntrada,
                    1, LocalDate.of(2026, 11, 12), "Doação", "Doação", "100.00", "Pendente"
            );

            Mockito.when(despesas.findAll()).thenReturn(List.of(despesa1, despesa2));
            Mockito.when(entradas.findAll()).thenReturn(List.of(primeiraEntrada));

            byte[] arquivo = service.exportarXlsx(
                    2026, 11, null, null, "SAIDA", "PENDENTE", "lUz"
            );

            try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(arquivo))) {
                XSSFSheet planilha = workbook.getSheet("Financeiro");

                Assertions.assertEquals(2, planilha.getPhysicalNumberOfRows());
                Assertions.assertEquals("Conta de luz", planilha.getRow(1).getCell(1).getStringCellValue());
                Assertions.assertEquals("Saída", planilha.getRow(1).getCell(3).getStringCellValue());
                Assertions.assertEquals("Pendente", planilha.getRow(1).getCell(5).getStringCellValue());
            }
        }

        @Test
        @DisplayName("Deve exportar somente o cabeçalho quando não houver lançamentos correspondentes")
        void deveExportarSomenteCabecalhoQuandoNaoHouverLancamentosCorrespondentes() throws Exception {
            byte[] arquivo = service.exportarXlsx(2026, 11, null, null, "ENTRADA", null, null);

            try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(arquivo))) {
                XSSFSheet planilha = workbook.getSheet("Financeiro");

                Assertions.assertEquals(1, planilha.getPhysicalNumberOfRows());
                Assertions.assertEquals(6, planilha.getRow(0).getPhysicalNumberOfCells());
            }
        }

        @ParameterizedTest
        @CsvSource({"1999, 1", "2101, 1", "2026, 0", "2026, 13"})
        @DisplayName("Deve lançar exceção quando o ano ou mês da exportação for inválido")
        void deveLancarExcecaoQuandoAnoOuMesDaExportacaoForInvalido(int ano, int mes) {
            ResponseStatusException exception = Assertions.assertThrows(ResponseStatusException.class,
                    () -> service.exportarXlsx(ano, mes, null, null, null, null, null));

            Assertions.assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
            Assertions.assertEquals("Ano ou mes invalido", exception.getReason());
            verificarQueRepositoriosNaoForamConsultados();
        }

        @ParameterizedTest
        @CsvSource({
                "2026-11-15, , No limite, Depois do limite",
                ", 2026-11-15, Antes do limite, No limite"
        })
        @DisplayName("Deve exportar lançamentos usando apenas o limite de data informado, inclusive")
        void deveExportarComIntervaloParcial(LocalDate dataInicio, LocalDate dataFim,
                                            String primeiraDescricao, String segundaDescricao) throws Exception {
            LocalDate limite = LocalDate.of(2026, 11, 15);
            Despesas antes = criarDespesa(1, limite.minusDays(1),
                    "Antes do limite", "Utilidades", "10.00", "Pendente");
            Despesas noLimite = criarDespesa(2, limite,
                    "No limite", "Utilidades", "20.00", "Pendente");
            Despesas depois = criarDespesa(3, limite.plusDays(1),
                    "Depois do limite", "Utilidades", "30.00", "Pendente");
            Mockito.when(despesas.findAll()).thenReturn(List.of(antes, noLimite, depois));

            byte[] arquivo = service.exportarXlsx(2026, 11, dataInicio, dataFim, null, null, null);

            try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(arquivo))) {
                XSSFSheet planilha = workbook.getSheet("Financeiro");
                Assertions.assertEquals(3, planilha.getPhysicalNumberOfRows());
                Assertions.assertEquals(primeiraDescricao, planilha.getRow(1).getCell(1).getStringCellValue());
                Assertions.assertEquals(segundaDescricao, planilha.getRow(2).getCell(1).getStringCellValue());
            }
        }

        @Test
        @DisplayName("Deve ignorar filtros em branco e exportar apenas lançamentos que correspondem à busca")
        void deveIgnorarFiltrosEmBrancoEAplicarBusca() throws Exception {
            LocalDate data = LocalDate.of(2026, 11, 15);
            Despesas correspondente = criarDespesa(1, data, "Compra de livros", "Material", "20.00", "Pendente");
            Despesas semCorrespondencia = criarDespesa(2, data, "Conta de luz", "Utilidades", "30.00", "Pendente");
            configurarEntrada(primeiraEntrada, 3, data, "Doação", "Livros", "40.00", "Recebido");
            Mockito.when(despesas.findAll()).thenReturn(List.of(correspondente, semCorrespondencia));
            Mockito.when(entradas.findAll()).thenReturn(List.of(primeiraEntrada));

            byte[] arquivo = service.exportarXlsx(2026, 11, null, null, "   ", "   ", " LIVROS ");

            try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(arquivo))) {
                XSSFSheet planilha = workbook.getSheet("Financeiro");
                Assertions.assertEquals(3, planilha.getPhysicalNumberOfRows());
                Assertions.assertEquals("Compra de livros", planilha.getRow(1).getCell(1).getStringCellValue());
                Assertions.assertEquals("Doação", planilha.getRow(2).getCell(1).getStringCellValue());
            }
        }

        @Test
        @DisplayName("Deve excluir lançamentos sem status ou com status diferente ao filtrar por pendente")
        void deveExportarApenasLancamentosPendentes() throws Exception {
            LocalDate data = LocalDate.of(2026, 11, 15);
            Despesas semStatus = criarDespesa(1, data, "Despesa sem status", "Material", "10.00", null);
            Despesas paga = criarDespesa(2, data, "Despesa paga", "Material", "20.00", "Pago");
            Despesas pendente = criarDespesa(3, data, "Despesa pendente", "Material", "30.00", " pEnDeNtE ");
            Mockito.when(despesas.findAll()).thenReturn(List.of(semStatus, paga, pendente));

            byte[] arquivo = service.exportarXlsx(2026, 11, null, null, null, "PENDENTE", null);

            try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(arquivo))) {
                XSSFSheet planilha = workbook.getSheet("Financeiro");
                Assertions.assertEquals(2, planilha.getPhysicalNumberOfRows());
                Assertions.assertEquals("Despesa pendente", planilha.getRow(1).getCell(1).getStringCellValue());
            }
        }

        @Test
        @DisplayName("Deve lançar exceção quando a data inicial for posterior à data final")
        void deveLancarExcecaoQuandoDataInicialForPosteriorADataFinal() {
            ResponseStatusException exception = Assertions.assertThrows(ResponseStatusException.class,
                    () -> service.exportarXlsx(2026, 11,
                            LocalDate.of(2026, 11, 20), LocalDate.of(2026, 11, 10), null, null, null));

            Assertions.assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
            Assertions.assertEquals("Intervalo de datas invalido", exception.getReason());
            Mockito.verify(despesas, Mockito.never()).findAll();
            Mockito.verify(entradas, Mockito.never()).findAll();
        }

        @Test
        @DisplayName("Deve lançar exceção quando o tipo de lançamento for inválido")
        void deveLancarExcecaoQuandoTipoDeLancamentoForInvalido() {
            ResponseStatusException exception = Assertions.assertThrows(ResponseStatusException.class,
                    () -> service.exportarXlsx(2026, 11, null, null, "TRANSFERENCIA", null, null));

            Assertions.assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
            Assertions.assertEquals("Tipo de lancamento invalido", exception.getReason());
            Mockito.verify(despesas, Mockito.never()).findAll();
            Mockito.verify(entradas, Mockito.never()).findAll();
        }

        @Test
        @DisplayName("Deve lançar exceção quando o status do lançamento for inválido")
        void deveLancarExcecaoQuandoStatusDoLancamentoForInvalido() {
            ResponseStatusException exception = Assertions.assertThrows(ResponseStatusException.class,
                    () -> service.exportarXlsx(2026, 11, null, null, null, "CANCELADO", null));

            Assertions.assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
            Assertions.assertEquals("Status de lancamento invalido", exception.getReason());
            Mockito.verify(despesas, Mockito.never()).findAll();
            Mockito.verify(entradas, Mockito.never()).findAll();
        }
    }

    private void verificarQueRepositoriosNaoForamConsultados() {
        Mockito.verify(despesas, Mockito.never()).findAll();
        Mockito.verify(pagamentos, Mockito.never()).findAll();
        Mockito.verify(pagamentosDepartamento, Mockito.never()).findAll();
        Mockito.verify(anuidades, Mockito.never()).findAll();
        Mockito.verify(mensalidades, Mockito.never()).findAll();
        Mockito.verify(entradas, Mockito.never()).findAll();
    }

    private Despesas criarDespesa(Integer id, LocalDate data, String descricao, String categoria,
                                  String valor, String status) {
        Despesas despesa = new Despesas();
        despesa.setIdDespesas(id);
        despesa.setDtDepesa(data);
        despesa.setDescricao(descricao);
        despesa.setCategoria(categoria);
        despesa.setValor(new BigDecimal(valor));
        despesa.setStatus(status);
        despesa.setFkUsuario(7);
        despesa.setFkFamilia(3);
        return despesa;
    }

    private void configurarEntrada(EntradaFinanceira entrada, Integer id, LocalDate data, String descricao,
                                   String categoria, String valor, String status) {
        Mockito.when(entrada.getId()).thenReturn(id);
        Mockito.when(entrada.getData()).thenReturn(data);
        Mockito.when(entrada.getDescricao()).thenReturn(descricao);
        Mockito.when(entrada.getCategoria()).thenReturn(categoria);
        Mockito.when(entrada.getValor()).thenReturn(new BigDecimal(valor));
        Mockito.when(entrada.getStatus()).thenReturn(status);
        Mockito.when(entrada.getFkUsuario()).thenReturn(7);
        Mockito.when(entrada.getFkFamilia()).thenReturn(3);

    }

    private Anuidade criarAnuidade(Integer id, String valor) {
        Anuidade anuidade = new Anuidade();
        anuidade.setIdAnuidade(id);
        anuidade.setValor(new BigDecimal(valor));
        return anuidade;
    }

    private Mensalidade criarMensalidade(Integer id, String valor) {
        Mensalidade mensalidade = new Mensalidade();
        mensalidade.setIdMensalidade(id);
        mensalidade.setValor(new BigDecimal(valor));
        return mensalidade;
    }

    private Pagamento criarPagamento(Integer id, Integer idAnuidade, Integer idFamilia,
                                     LocalDate data, String status) {
        Pagamento pagamento = new Pagamento();
        pagamento.setIdPagamento(id);
        pagamento.setFkAnuidade(idAnuidade);
        pagamento.setFkFamilia(idFamilia);
        pagamento.setDtPagamento(data);
        pagamento.setStatus(status);
        return pagamento;
    }

    private PagamentoDepartamento criarPagamentoDepartamento(Integer id, Integer idMensalidade,
                                                             Integer idDepartamento, LocalDate data,
                                                             String status) {
        PagamentoDepartamento pagamento = new PagamentoDepartamento();
        pagamento.setIdPagamentoDepartamento(id);
        pagamento.setFkMensalidade(idMensalidade);
        pagamento.setFkDepartamento(idDepartamento);
        pagamento.setDtPagamento(data);
        pagamento.setStatus(status);
        return pagamento;
    }
}
