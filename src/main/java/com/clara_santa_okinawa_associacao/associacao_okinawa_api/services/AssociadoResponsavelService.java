package com.clara_santa_okinawa_associacao.associacao_okinawa_api.services;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.associado.AssociadoResponsavelResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Familia;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Pagamento;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Usuario;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.mappers.FamiliaMapper;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.AnuidadeRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.PagamentoRepository;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.repositories.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AssociadoResponsavelService {
    private final UsuarioRepository usuarios;
    private final AnuidadeRepository anuidades;
    private final PagamentoRepository pagamentos;

    public AssociadoResponsavelService(UsuarioRepository usuarios, AnuidadeRepository anuidades,
                                       PagamentoRepository pagamentos) {
        this.usuarios = usuarios;
        this.anuidades = anuidades;
        this.pagamentos = pagamentos;
    }

    @Transactional(readOnly = true)
    public AssociadoResponsavelResponse consultar(Integer usuarioId) {
        Usuario usuario = usuarios.findById(usuarioId)
                .filter(Usuario::isAtivo)
                .filter(u -> u.getFuncaoSistema() != null)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Usuário sem acesso válido"));

        Familia familia = usuario.getFamilia();
        if (familia == null) {
            return new AssociadoResponsavelResponse(null, List.of(), List.of());
        }

        List<AssociadoResponsavelResponse.MembroFamiliaResponse> membros =
                usuarios.findAllByFamilia_IdAndAtivoTrueOrderByNomeAscIdAsc(familia.getId()).stream()
                        .map(membro -> new AssociadoResponsavelResponse.MembroFamiliaResponse(
                                membro.getId(), membro.getNome(), membro.getDataNascimento(),
                                membro.getVinculo()))
                        .toList();

        Map<Integer, String> statusPorAnuidade = pagamentos.findAllByFkFamilia(familia.getId()).stream()
                .sorted(Comparator.comparing(Pagamento::getIdPagamento).reversed())
                .filter(pagamento -> pagamento.getFkAnuidade() != null)
                .filter(pagamento -> pagamento.getStatus() != null
                        && !"Recusado".equalsIgnoreCase(pagamento.getStatus()))
                .collect(Collectors.toMap(Pagamento::getFkAnuidade, Pagamento::getStatus,
                        (maisRecente, ignorado) -> maisRecente));

        List<AssociadoResponsavelResponse.AnuidadeAssociadoResponse> cobrancas = anuidades
                .findAllByOrderByAnoDesc().stream()
                .map(anuidade -> new AssociadoResponsavelResponse.AnuidadeAssociadoResponse(
                        anuidade.getIdAnuidade(), anuidade.getAno(), anuidade.getValor(),
                        anuidade.getDtVencimento(),
                        statusPorAnuidade.getOrDefault(anuidade.getIdAnuidade(), "Em aberto")))
                .toList();

        return new AssociadoResponsavelResponse(FamiliaMapper.toResponse(familia), membros, cobrancas);
    }
}
