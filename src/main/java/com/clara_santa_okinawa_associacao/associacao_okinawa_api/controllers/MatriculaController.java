package com.clara_santa_okinawa_associacao
        .associacao_okinawa_api.controllers;

import com.clara_santa_okinawa_associacao
        .associacao_okinawa_api.dtos.matricula.*;

import com.clara_santa_okinawa_associacao
        .associacao_okinawa_api.entities.Matricula;

import com.clara_santa_okinawa_associacao
        .associacao_okinawa_api.mappers.MatriculaMapper;

import com.clara_santa_okinawa_associacao
        .associacao_okinawa_api.services.MatriculaService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/matriculas")
public class MatriculaController {

    private final MatriculaService matriculaService;

    public MatriculaController(
            MatriculaService matriculaService
    ) {
        this.matriculaService = matriculaService;
    }

    @PostMapping
    public ResponseEntity<MatriculaResponse> cadastrar(
            @Valid @RequestBody MatriculaRequest dto,
            Authentication authentication
    ) {

        Matricula matricula = MatriculaMapper.toEntity(dto);

        Matricula cadastrada = matriculaService.cadastrar(
                matricula,
                authentication.getName()
        );

        return ResponseEntity.status(201)
                .body(MatriculaMapper.toResponse(cadastrada));
    }

    @GetMapping("/departamento/{id}")
    public ResponseEntity<List<MatriculaResponse>> listarPorDepartamento(
            @PathVariable Integer id,
            Authentication authentication
    ) {

        List<Matricula> matriculas =
                matriculaService.listarPorDepartamento(
                        id,
                        authentication.getName()
                );

        return ResponseEntity.ok(
                MatriculaMapper.toResponse(matriculas)
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(
            @PathVariable Integer id,
            Authentication authentication
    ) {

        matriculaService.excluir(
                id,
                authentication.getName()
        );

        return ResponseEntity.noContent().build();
    }
}