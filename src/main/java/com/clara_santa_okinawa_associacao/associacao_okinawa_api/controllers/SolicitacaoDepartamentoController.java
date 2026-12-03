package com.clara_santa_okinawa_associacao
        .associacao_okinawa_api.controllers;

import com.clara_santa_okinawa_associacao
        .associacao_okinawa_api.dtos.solicitacao.*;

import com.clara_santa_okinawa_associacao
        .associacao_okinawa_api.entities.SolicitacaoDepartamento;

import com.clara_santa_okinawa_associacao
        .associacao_okinawa_api.services.SolicitacaoDepartamentoService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/solicitacoes-departamento")
public class SolicitacaoDepartamentoController {

    private final SolicitacaoDepartamentoService service;

    public SolicitacaoDepartamentoController(
            SolicitacaoDepartamentoService service
    ) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<SolicitacaoDepartamentoResponse> solicitar(
            @Valid @RequestBody SolicitacaoDepartamentoRequest dto,
            Authentication authentication
    ) {

        SolicitacaoDepartamento solicitacao =
                service.solicitar(
                        dto.fkDepartamento(),
                        authentication.getName()
                );

        return ResponseEntity.status(201)
                .body(toResponse(solicitacao));
    }

    @GetMapping("/minhas")
    public ResponseEntity<List<SolicitacaoDepartamentoResponse>> minhas(
            Authentication authentication
    ) {

        List<SolicitacaoDepartamentoResponse> resultado =
                service.listarMinhas(authentication.getName())
                        .stream()
                        .map(this::toResponse)
                        .toList();

        return ResponseEntity.ok(resultado);
    }

    // Pendências de todos os departamentos do responsável (badge de notificações).
    @GetMapping("/pendentes")
    public ResponseEntity<List<SolicitacaoDepartamentoResponse>> pendentes(
            Authentication authentication
    ) {

        List<SolicitacaoDepartamentoResponse> resultado =
                service.listarPendentes(authentication.getName())
                        .stream()
                        .map(this::toResponse)
                        .toList();

        return ResponseEntity.ok(resultado);
    }

    @GetMapping("/departamento/{id}")
    public ResponseEntity<List<SolicitacaoDepartamentoResponse>>
    listarDepartamento(
            @PathVariable Integer id,
            Authentication authentication
    ) {

        List<SolicitacaoDepartamentoResponse> resultado =
                service.listarDoDepartamento(
                                id,
                                authentication.getName()
                        )
                        .stream()
                        .map(this::toResponse)
                        .toList();

        return ResponseEntity.ok(resultado);
    }

    @PatchMapping("/{id}/aprovar")
    public ResponseEntity<SolicitacaoDepartamentoResponse> aprovar(
            @PathVariable Integer id,
            Authentication authentication
    ) {

        SolicitacaoDepartamento resultado =
                service.aprovar(id, authentication.getName());

        return ResponseEntity.ok(toResponse(resultado));
    }

    @PatchMapping("/{id}/recusar")
    public ResponseEntity<SolicitacaoDepartamentoResponse> recusar(
            @PathVariable Integer id,
            Authentication authentication
    ) {

        SolicitacaoDepartamento resultado =
                service.recusar(id, authentication.getName());

        return ResponseEntity.ok(toResponse(resultado));
    }

    @PatchMapping("/{id}/cancelar")
    public ResponseEntity<Void> cancelar(
            @PathVariable Integer id,
            Authentication authentication
    ) {

        service.cancelar(id, authentication.getName());

        return ResponseEntity.noContent().build();
    }

    private SolicitacaoDepartamentoResponse toResponse(
            SolicitacaoDepartamento s
    ) {

        return new SolicitacaoDepartamentoResponse(
                s.getId(),
                s.getUsuario().getId(),
                s.getUsuario().getNome(),
                s.getFamilia().getId(),
                s.getDepartamento().getId(),
                s.getDepartamento().getNome(),
                s.getDataSolicitacao(),
                s.getStatus(),
                s.getFamilia().getNome()

        );
    }
}