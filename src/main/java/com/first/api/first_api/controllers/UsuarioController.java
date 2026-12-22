package com.first.api.first_api.controllers;

import com.first.api.first_api.dtorequest.UsuarioRequest;
import com.first.api.first_api.dtoresponse.UsuarioResponse;
import com.first.api.first_api.services.UsuarioService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    @Autowired
    private UsuarioService usuarioService;

    @PostMapping("/registro")
    public ResponseEntity<String> registrarUsuario(@Valid @RequestBody UsuarioRequest usuarioDTO) {
        usuarioService.registrarUsuario(usuarioDTO);
        return new ResponseEntity<>(
                "Registro exitoso. Se ha enviado un código de verificación a tu correo.", 
                HttpStatus.CREATED
        );
    }

    @PostMapping("/verificar")
    public ResponseEntity<String> verificarCorreo(
            @RequestParam("email") String email, 
            @RequestParam("codigo") String codigo) {
        usuarioService.verificarUsuario(email, codigo);
        return new ResponseEntity<>("Cuenta verificada exitosamente. Ahora puedes iniciar sesión.", HttpStatus.OK);
    }

    @GetMapping
    public ResponseEntity<List<UsuarioResponse>> listarUsuarios() {
        return ResponseEntity.ok(usuarioService.listarUsuarios());
    }

    @PostMapping("/admin/crear")
    public ResponseEntity<UsuarioResponse> crearProductorPorAdmin(@Valid @RequestBody UsuarioRequest usuarioDTO) {
        UsuarioResponse creado = usuarioService.crearProductorPorAdmin(usuarioDTO);
        return new ResponseEntity<>(creado, HttpStatus.CREATED);
    }

    @PutMapping("/{id}/estado")
    public ResponseEntity<UsuarioResponse> cambiarEstado(
            @PathVariable("id") Long id, 
            @RequestParam("activo") boolean activo) {
        UsuarioResponse actualizado = usuarioService.cambiarEstadoActivo(id, activo);
        return ResponseEntity.ok(actualizado);
    }

    @PutMapping("/{id}/password")
    public ResponseEntity<Map<String, String>> resetearPassword(
            @PathVariable("id") Long id, 
            @RequestBody Map<String, String> body) {
        String nuevaPassword = body != null ? body.get("password") : null;
        usuarioService.resetearPasswordPorAdmin(id, nuevaPassword);
        return ResponseEntity.ok(Map.of("message", "Contraseña actualizada correctamente"));
    }
}