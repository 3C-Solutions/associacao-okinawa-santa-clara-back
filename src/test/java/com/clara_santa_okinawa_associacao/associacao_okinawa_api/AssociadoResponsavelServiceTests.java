package com.clara_santa_okinawa_associacao.associacao_okinawa_api;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Anuidade;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Familia;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Pagamento;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.AnuidadeRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.PagamentoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.AssociadoResponsavelService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class AssociadoResponsavelServiceTests {
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final AnuidadeRepository anuidades = mock(AnuidadeRepository.class);
    private final PagamentoRepository pagamentos = mock(PagamentoRepository.class);
    private final AssociadoResponsavelService servico =
            new AssociadoResponsavelService(usuarios, anuidades, pagamentos);

    @Test
    void consultaMembrosEAnuidadesDerivandoAFamiliaDoUsuarioAutenticado() {
        Familia familia = new Familia();
        familia.setId(12);
        familia.setNome("Família de teste");

        Usuario responsavel = new Usuario();
        responsavel.setId(3);
        responsavel.setAtivo(true);
        responsavel.setFamilia(familia);
        responsavel.setFuncaoSistema(new com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncaoSistema());
        when(usuarios.findById(3)).thenReturn(Optional.of(responsavel));

        Usuario membro = new Usuario();
        membro.setId(4);
        membro.setNome("Membro");
        membro.setDataNascimento(LocalDate.of(2010, 5, 1));
        when(usuarios.findAllByFamilia_IdAndAtivoTrueOrderByNomeAscIdAsc(12)).thenReturn(List.of(membro));

        Anuidade anuidade = new Anuidade();
        anuidade.setIdAnuidade(2026);
        anuidade.setAno(2026);
        anuidade.setValor(new BigDecimal("120.00"));
        anuidade.setDtVencimento(LocalDate.of(2026, 3, 31));
        when(anuidades.findAllByOrderByAnoDesc()).thenReturn(List.of(anuidade));
        Pagamento pagamento = new Pagamento();
        pagamento.setIdPagamento(7);
        pagamento.setFkFamilia(12);
        pagamento.setFkAnuidade(2026);
        pagamento.setStatus("Pago");
        when(pagamentos.findAllByFkFamilia(12)).thenReturn(List.of(pagamento));

        var resposta = servico.consultar(3);

        assertEquals(12, resposta.familia().id());
        assertEquals(List.of(4), resposta.membros().stream().map(m -> m.id()).toList());
        assertEquals("Pago", resposta.anuidades().getFirst().status());
        verify(pagamentos).findAllByFkFamilia(12);
        verify(usuarios, never()).findAllByFamilia_IdAndAtivoTrueOrderByNomeAscIdAsc(999);
    }

    @Test
    void usuarioSemFamiliaRecebeColecoesVazias() {
        Usuario usuario = new Usuario();
        usuario.setAtivo(true);
        usuario.setFuncaoSistema(new com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.FuncaoSistema());
        when(usuarios.findById(3)).thenReturn(Optional.of(usuario));

        var resposta = servico.consultar(3);

        assertEquals(null, resposta.familia());
        assertEquals(List.of(), resposta.membros());
        assertEquals(List.of(), resposta.anuidades());
        verifyNoInteractions(anuidades, pagamentos);
    }
}
