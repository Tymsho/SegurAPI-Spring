package com.first.api.first_api.controllers;

import com.first.api.first_api.dtorequest.UsuarioRequest;
import com.first.api.first_api.models.Usuario;
import com.first.api.first_api.repositories.UsuarioRepository;
import com.first.api.first_api.security.JwtUtils;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCK_DURATION_MS = 15 * 60 * 1000L; // 15 minutos

    private final ConcurrentHashMap<String, LoginAttempt> loginAttempts = new ConcurrentHashMap<>();

    private static class LoginAttempt {
        int count;
        long firstAttemptTime;

        LoginAttempt(int count, long firstAttemptTime) {
            this.count = count;
            this.firstAttemptTime = firstAttemptTime;
        }
    }

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private JwtUtils jwtUtils;
    
    @Autowired
    private UsuarioRepository usuarioRepository;

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody UsuarioRequest loginRequest, HttpServletRequest request) {
        String emailKey = (loginRequest.getEmail() != null ? loginRequest.getEmail().trim().toLowerCase() : "unknown")
                + "|" + getClientIp(request);

        verificarRateLimit(emailKey);

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(loginRequest.getEmail(), loginRequest.getPassword()));
            loginAttempts.remove(emailKey);
        } catch (AuthenticationException ex) {
            registrarIntentoFallido(emailKey);
            throw ex;
        }

        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        String token = jwtUtils.generarToken(userDetails);
        
        Usuario usuario = usuarioRepository.findByEmail(userDetails.getUsername())
            .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));

        Map<String, Object> response = new HashMap<>();
        response.put("token", token);
        
        Map<String, Object> userMap = new HashMap<>();
        userMap.put("id", usuario.getId());
        userMap.put("nombre", usuario.getNombre());
        userMap.put("email", usuario.getEmail());
        userMap.put("rol", usuario.getRol() != null ? usuario.getRol().name() : "PRODUCTOR");
        userMap.put("plan", usuario.getPlan() != null ? usuario.getPlan() : "BASICO");
        
        response.put("user", userMap);
        return response;
    }

    private void verificarRateLimit(String key) {
        LoginAttempt attempt = loginAttempts.get(key);
        if (attempt != null) {
            long now = System.currentTimeMillis();
            if (now - attempt.firstAttemptTime > LOCK_DURATION_MS) {
                loginAttempts.remove(key);
            } else if (attempt.count >= MAX_FAILED_ATTEMPTS) {
                throw new LockedException("Demasiados intentos fallidos de inicio de sesión. Por favor, intente nuevamente en 15 minutos.");
            }
        }
    }

    private void registrarIntentoFallido(String key) {
        long now = System.currentTimeMillis();
        loginAttempts.compute(key, (k, existing) -> {
            if (existing == null || (now - existing.firstAttemptTime > LOCK_DURATION_MS)) {
                return new LoginAttempt(1, now);
            }
            existing.count++;
            return existing;
        });
    }

    private String getClientIp(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
    }

    @GetMapping("/me")
    public Map<String, Object> getCurrentUser(Authentication authentication) {
        String email = authentication != null ? authentication.getName() : null;
        if (email == null) {
            email = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication().getName();
        }

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));

        Map<String, Object> userMap = new HashMap<>();
        userMap.put("id", usuario.getId());
        userMap.put("nombre", usuario.getNombre());
        userMap.put("email", usuario.getEmail());
        userMap.put("rol", usuario.getRol() != null ? usuario.getRol().name() : "PRODUCTOR");
        userMap.put("plan", usuario.getPlan() != null ? usuario.getPlan() : "BASICO");

        return userMap;
    }
}
