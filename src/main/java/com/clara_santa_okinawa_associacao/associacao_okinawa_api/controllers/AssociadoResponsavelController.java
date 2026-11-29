package com.clara_santa_okinawa_associacao.associacao_okinawa_api.controllers;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.associado.AssociadoResponsavelResponse;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.associado.DependenteCreateRequest;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.AssociadoResponsavelService;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.DependenteService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/minha-visao")
public class AssociadoResponsavelController {
    private final AssociadoResponsavelService servico;
    private final DependenteService dependenteService;

    public AssociadoResponsavelController(AssociadoResponsavelService servico,
                                          DependenteService dependenteService) {
        this.servico = servico;
        this.dependenteService = dependenteService;
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('TELA_ASSOCIADO_RESPONSAVEL','TELA_ASSOCIADO_DEPENDENTE')")
    public AssociadoResponsavelResponse consultar(JwtAuthenticationToken autenticacao) {
        Integer usuarioId = Integer.valueOf(autenticacao.getToken().getSubject());
        return servico.consultar(usuarioId);
    }

    @PostMapping("/dependentes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('TELA_ASSOCIADO_RESPONSAVEL')")
    public AssociadoResponsavelResponse.MembroFamiliaResponse cadastrarDependente(
            JwtAuthenticationToken autenticacao,
            @Valid @RequestBody DependenteCreateRequest request) {
        Integer usuarioId = Integer.valueOf(autenticacao.getToken().getSubject());
        return dependenteService.cadastrar(usuarioId, request);
    }
}
