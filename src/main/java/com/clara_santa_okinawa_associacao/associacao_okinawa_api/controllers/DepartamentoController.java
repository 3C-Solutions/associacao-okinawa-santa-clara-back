package com.clara_santa_okinawa_associacao.associacao_okinawa_api.controllers;

import com.clara_santa_okinawa_associacao.associacao_okinawa_api.dtos.departamento.*;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.entities.Departamento;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.mappers.DepartamentoMapper;
import com.clara_santa_okinawa_associacao.associacao_okinawa_api.services.DepartamentoService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/departamentos")
public class DepartamentoController {

    private final DepartamentoService departamentoService;

    public DepartamentoController(
            DepartamentoService departamentoService
    ) {
        this.departamentoService = departamentoService;
    }

    // Somente Diretoria.
    @GetMapping
    public ResponseEntity<List<DepartamentoResponse>> listar(
            Authentication authentication
    ) {

        List<Departamento> departamentos =
                departamentoService.listar(authentication.getName());

        return ResponseEntity.ok(
                DepartamentoMapper.toResponse(departamentos)
        );
    }

    // Responsável: somente seus departamentos.
    @GetMapping("/meus")
    public ResponseEntity<List<DepartamentoResponse>> listarMeus(
            Authentication authentication
    ) {

        List<Departamento> departamentos =
                departamentoService.listarPorResponsavel(
                        authentication.getName()
                );

        return ResponseEntity.ok(
                DepartamentoMapper.toResponse(departamentos)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<DepartamentoResponse> buscarPorId(
            @PathVariable Integer id
    ) {

        Departamento departamento =
                departamentoService.buscarPorId(id);

        return ResponseEntity.ok(
                DepartamentoMapper.toResponse(departamento)
        );
    }

    // Cadastro exclusivo da Diretoria.
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DepartamentoResponse> cadastrar(
            @Valid @RequestPart("dados") DepartamentoRequest dto,
            @RequestPart(value = "imagem", required = false)
            MultipartFile imagem,
            Authentication authentication
    ) {

        Departamento departamento =
                DepartamentoMapper.toEntity(dto);

        Departamento cadastrado =
                departamentoService.cadastrar(
                        departamento,
                        imagem,
                        authentication.getName()
                );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(DepartamentoMapper.toResponse(cadastrado));
    }

    // Diretoria ou responsável proprietário.
    @PutMapping(
            value = "/{id}",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<DepartamentoResponse> editar(
            @PathVariable Integer id,
            @Valid @RequestPart("dados") DepartamentoRequest dto,
            @RequestPart(value = "imagem", required = false)
            MultipartFile imagem,
            Authentication authentication
    ) {

        Departamento departamento =
                DepartamentoMapper.toEntity(dto);

        Departamento atualizado =
                departamentoService.editar(
                        id,
                        departamento,
                        imagem,
                        authentication.getName()
                );

        return ResponseEntity.ok(
                DepartamentoMapper.toResponse(atualizado)
        );
    }

    // Estado ativo: exclusivo da Diretoria.
    @PatchMapping({"/{id}/visibilidade", "/{id}/ativo"})
    public ResponseEntity<DepartamentoResponse> alterarAtivo(
            @PathVariable Integer id,
            @RequestParam Boolean ativo,
            Authentication authentication
    ) {

        Departamento departamento =
                departamentoService.alterarAtivo(
                        id,
                        ativo,
                        authentication.getName()
                );

        return ResponseEntity.ok(
                DepartamentoMapper.toResponse(departamento)
        );
    }

    // Publicação no site institucional: exclusiva da Diretoria.
    @PatchMapping("/{id}/exibir-site")
    public ResponseEntity<DepartamentoResponse> alterarExibicaoSite(
            @PathVariable Integer id,
            @RequestParam Boolean exibirSite,
            Authentication authentication
    ) {

        Departamento departamento =
                departamentoService.alterarExibicaoSite(
                        id,
                        exibirSite,
                        authentication.getName()
                );

        return ResponseEntity.ok(
                DepartamentoMapper.toResponse(departamento)
        );
    }

    // Exclusão definitiva (bloqueada quando há vínculos).
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(
            @PathVariable Integer id,
            Authentication authentication
    ) {

        departamentoService.excluir(
                id,
                authentication.getName()
        );

        return ResponseEntity.noContent().build();
    }

    @GetMapping("/disponiveis")
    public ResponseEntity<List<DepartamentoResponse>> listarDisponiveis(
            Authentication authentication
    ) {

        List<Departamento> departamentos =
                departamentoService.listarDisponiveis(
                        authentication.getName()
                );

        return ResponseEntity.ok(
                DepartamentoMapper.toResponse(departamentos)
        );
    }

    // Candidatos à matrícula: o responsável não precisa de TELA_USUARIOS.
    @GetMapping("/{id}/associados-disponiveis")
    public ResponseEntity<List<AssociadoDisponivelResponse>> listarAssociadosDisponiveis(
            @PathVariable Integer id,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                departamentoService.listarAssociadosDisponiveis(id, authentication.getName())
                        .stream()
                        .map(AssociadoDisponivelResponse::de)
                        .toList());
    }
}