package com.first.api.first_api.controllers;

import com.first.api.first_api.dtorequest.PolizaRequest;
import com.first.api.first_api.dtoresponse.PolizaResponse;
import com.first.api.first_api.services.PolizaService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import com.first.api.first_api.services.FileStorageService;

@RestController
@RequestMapping("/api/polizas")
public class PolizaController {

    @Autowired
    private PolizaService polizaService;

    @Autowired
    private FileStorageService fileStorageService;

    @PostMapping
    public ResponseEntity<PolizaResponse> crearPoliza(@Valid @RequestBody PolizaRequest polizaDTO) {
        PolizaResponse nuevaPoliza = polizaService.guardarPoliza(polizaDTO);
        return new ResponseEntity<>(nuevaPoliza, HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<Page<PolizaResponse>> obtenerMisPolizas(
            @RequestParam(required = false) String nroPza,
            @RequestParam(required = false) Long clienteId,
            @RequestParam(required = false) Long companiaId,
            @RequestParam(required = false) Long ramoId,
            @RequestParam(required = false) Boolean ocultarPremioCero,
            @RequestParam(required = false, defaultValue = "ACTIVAS") String estado,
            @PageableDefault(size = 10, sort = {"premio", "id"}, direction = Sort.Direction.DESC) Pageable pageable) {
        
        if (pageable.getSort().isUnsorted()) {
            pageable = PageRequest.of(
                pageable.getPageNumber(),
                pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "premio").and(Sort.by(Sort.Direction.DESC, "id"))
            );
        }

        Page<PolizaResponse> polizas = polizaService.obtenerMisPolizasActivas(nroPza, clienteId, companiaId, ramoId, ocultarPremioCero, estado, pageable);
        return ResponseEntity.ok(polizas);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PolizaResponse> obtenerPolizaPorId(@PathVariable("id") Long id) {
        return polizaService.buscarPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{id}")
    public ResponseEntity<PolizaResponse> actualizarPoliza(
            @PathVariable("id") Long id, 
            @Valid @RequestBody PolizaRequest polizaDTO) {
        PolizaResponse actualizada = polizaService.actualizarPoliza(id, polizaDTO);
        return ResponseEntity.ok(actualizada);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> anularPoliza(@PathVariable("id") Long id) {
        polizaService.anularPoliza(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/archivo")
    public ResponseEntity<PolizaResponse> subirDocumentoPoliza(@PathVariable("id") Long id, @RequestParam("file") MultipartFile file) {
        polizaService.verificarPropiedadPoliza(id);
        String storedUri = fileStorageService.guardarArchivo(file);
        String fileDownloadUri = (storedUri.startsWith("http://") || storedUri.startsWith("https://") || storedUri.startsWith("/archivos/"))
                ? storedUri
                : "/archivos/" + storedUri;
        PolizaResponse actualizada = polizaService.actualizarDocumento(id, fileDownloadUri);
        return ResponseEntity.ok(actualizada);
    }
}