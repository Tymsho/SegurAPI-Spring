package com.first.api.first_api.services;

import com.first.api.first_api.dtorequest.UsuarioRequest;
import com.first.api.first_api.dtoresponse.UsuarioResponse;
import com.first.api.first_api.exceptions.BusinessRuleException;
import com.first.api.first_api.exceptions.DuplicateResourceException;
import com.first.api.first_api.exceptions.ResourceNotFoundException;
import com.first.api.first_api.models.Rol;
import com.first.api.first_api.models.Usuario;
import com.first.api.first_api.repositories.UsuarioRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

@Service
public class UsuarioService {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private EmailService emailService;

    @Transactional
    public Usuario registrarUsuario(UsuarioRequest dto) {
        if (usuarioRepository.findByEmail(dto.getEmail()).isPresent()) {
            throw new DuplicateResourceException("El email ya se encuentra registrado");
        }

        Usuario nuevo = new Usuario();
        nuevo.setNombre(dto.getNombre());
        nuevo.setEmail(dto.getEmail());
        nuevo.setPassword(passwordEncoder.encode(dto.getPassword()));
        
        // Asignación directa del Enum
        nuevo.setRol(Rol.PRODUCTOR); 
        
        // Nace inactivo para el futuro sistema de correos
        nuevo.setActivo(false); 

        // Generar código de verificación aleatorio (6 dígitos)
        String codigo = String.format("%06d", new Random().nextInt(1000000));
        nuevo.setCodigoVerificacion(codigo);
        nuevo.setCodigoVencimiento(LocalDateTime.now().plusMinutes(15));
        
        Usuario usuarioGuardado = usuarioRepository.save(nuevo);

        // Enviar el correo de verificación
        emailService.enviarCorreoVerificacion(usuarioGuardado.getEmail(), codigo);
        
        return usuarioGuardado;
    }

    @Transactional
    public void verificarUsuario(String email, String codigo) {
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("El usuario con email " + email + " no existe."));

        if (usuario.isActivo()) {
            throw new BusinessRuleException("La cuenta ya se encuentra activa.");
        }

        if (usuario.getCodigoVerificacion() == null || !usuario.getCodigoVerificacion().equals(codigo)) {
            throw new BusinessRuleException("Código de verificación incorrecto.");
        }

        if (usuario.getCodigoVencimiento() == null || usuario.getCodigoVencimiento().isBefore(LocalDateTime.now())) {
            throw new BusinessRuleException("El código de verificación ha expirado.");
        }

        // Activar la cuenta y limpiar los campos temporales de verificación
        usuario.setActivo(true);
        usuario.setCodigoVerificacion(null);
        usuario.setCodigoVencimiento(null);
        usuarioRepository.save(usuario);
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponse> listarUsuarios() {
        return usuarioRepository.findAll().stream()
                .sorted(Comparator.comparing(Usuario::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .map(this::mapToUsuarioResponse)
                .toList();
    }

    @Transactional
    public UsuarioResponse crearProductorPorAdmin(UsuarioRequest dto) {
        if (usuarioRepository.findByEmail(dto.getEmail()).isPresent()) {
            throw new DuplicateResourceException("El email ya se encuentra registrado");
        }

        Usuario nuevo = new Usuario();
        nuevo.setNombre(dto.getNombre());
        nuevo.setEmail(dto.getEmail());
        nuevo.setPassword(passwordEncoder.encode(dto.getPassword()));
        nuevo.setRol(Rol.PRODUCTOR);
        nuevo.setPlan("BASICO");
        nuevo.setActivo(true);

        Usuario guardado = usuarioRepository.save(nuevo);
        return mapToUsuarioResponse(guardado);
    }

    @Transactional
    public UsuarioResponse cambiarEstadoActivo(Long id, boolean nuevoEstado) {
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("El usuario con id " + id + " no existe."));

        Authentication auth = SecurityContextHolder.getContext() != null
                ? SecurityContextHolder.getContext().getAuthentication()
                : null;
        String emailAdminLogueado = (auth != null) ? auth.getName() : null;

        if (emailAdminLogueado != null && usuario.getEmail() != null
                && usuario.getEmail().equalsIgnoreCase(emailAdminLogueado) && !nuevoEstado) {
            throw new BusinessRuleException("No puedes desactivar tu propia cuenta de administrador.");
        }

        usuario.setActivo(nuevoEstado);
        Usuario guardado = usuarioRepository.save(usuario);
        return mapToUsuarioResponse(guardado);
    }

    @Transactional
    public void resetearPasswordPorAdmin(Long id, String nuevaPassword) {
        if (nuevaPassword == null || nuevaPassword.trim().length() < 6) {
            throw new BusinessRuleException("La nueva contraseña debe tener al menos 6 caracteres.");
        }

        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("El usuario con id " + id + " no existe."));

        usuario.setPassword(passwordEncoder.encode(nuevaPassword.trim()));
        usuarioRepository.save(usuario);
    }

    private UsuarioResponse mapToUsuarioResponse(Usuario u) {
        UsuarioResponse resp = new UsuarioResponse();
        resp.setId(u.getId());
        resp.setNombre(u.getNombre());
        resp.setEmail(u.getEmail());
        resp.setRol(u.getRol());
        resp.setActivo(u.isActivo());
        resp.setPlan(u.getPlan());
        return resp;
    }
}