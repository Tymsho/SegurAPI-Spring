package com.first.api.first_api.services;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.first.api.first_api.dtorequest.UsuarioRequest;
import com.first.api.first_api.exceptions.BusinessRuleException;
import com.first.api.first_api.models.Rol;
import com.first.api.first_api.models.Usuario;
import com.first.api.first_api.repositories.UsuarioRepository;

@SuppressWarnings("null")
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private EmailService emailService;

    @InjectMocks
    private UsuarioService usuarioService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    void shouldRegistrarUsuarioConPasswordCodificadaInactivoYCodigoVerificacion() {
        // ARRANGE
        UsuarioRequest request = new UsuarioRequest();
        request.setNombre("Carlos Gomez");
        request.setEmail("carlos@mail.com");
        request.setPassword("password123");

        when(usuarioRepository.findByEmail("carlos@mail.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("password123")).thenReturn("encodedPassword123");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // ACT
        Usuario resultado = usuarioService.registrarUsuario(request);

        // ASSERT
        assertNotNull(resultado);
        assertEquals("encodedPassword123", resultado.getPassword());
        assertFalse(resultado.isActivo());
        assertEquals(Rol.PRODUCTOR, resultado.getRol());
        assertNotNull(resultado.getCodigoVerificacion());
        assertEquals(6, resultado.getCodigoVerificacion().length());
        assertTrue(resultado.getCodigoVerificacion().matches("\\d{6}"));
        assertNotNull(resultado.getCodigoVencimiento());

        verify(passwordEncoder, times(1)).encode("password123");
        verify(emailService, times(1)).enviarCorreoVerificacion(eq("carlos@mail.com"), eq(resultado.getCodigoVerificacion()));
        verify(usuarioRepository, times(1)).save(any(Usuario.class));
    }

    @Test
    void shouldVerificarUsuarioExitoso() {
        // ARRANGE
        Usuario usuario = new Usuario();
        usuario.setEmail("carlos@mail.com");
        usuario.setActivo(false);
        usuario.setCodigoVerificacion("123456");
        usuario.setCodigoVencimiento(LocalDateTime.now().plusMinutes(10));

        when(usuarioRepository.findByEmail("carlos@mail.com")).thenReturn(Optional.of(usuario));

        // ACT
        usuarioService.verificarUsuario("carlos@mail.com", "123456");

        // ASSERT
        assertTrue(usuario.isActivo());
        assertNull(usuario.getCodigoVerificacion());
        assertNull(usuario.getCodigoVencimiento());
        verify(usuarioRepository, times(1)).save(usuario);
    }

    @Test
    void shouldThrowBusinessRuleExceptionWhenCodigoIncorrecto() {
        // ARRANGE
        Usuario usuario = new Usuario();
        usuario.setEmail("carlos@mail.com");
        usuario.setActivo(false);
        usuario.setCodigoVerificacion("123456");
        usuario.setCodigoVencimiento(LocalDateTime.now().plusMinutes(10));

        when(usuarioRepository.findByEmail("carlos@mail.com")).thenReturn(Optional.of(usuario));

        // ACT & ASSERT
        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> {
            usuarioService.verificarUsuario("carlos@mail.com", "999999");
        });

        assertEquals("Código de verificación incorrecto.", ex.getMessage());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void shouldThrowBusinessRuleExceptionWhenCodigoExpirado() {
        // ARRANGE
        Usuario usuario = new Usuario();
        usuario.setEmail("carlos@mail.com");
        usuario.setActivo(false);
        usuario.setCodigoVerificacion("123456");
        usuario.setCodigoVencimiento(LocalDateTime.now().minusMinutes(5));

        when(usuarioRepository.findByEmail("carlos@mail.com")).thenReturn(Optional.of(usuario));

        // ACT & ASSERT
        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> {
            usuarioService.verificarUsuario("carlos@mail.com", "123456");
        });

        assertEquals("El código de verificación ha expirado.", ex.getMessage());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void shouldListarUsuariosOrdenadosPorId() {
        Usuario u2 = new Usuario();
        u2.setId(2L);
        u2.setNombre("B");
        u2.setEmail("b@mail.com");
        u2.setRol(Rol.PRODUCTOR);
        u2.setActivo(true);
        u2.setPlan("BASICO");

        Usuario u1 = new Usuario();
        u1.setId(1L);
        u1.setNombre("A");
        u1.setEmail("a@mail.com");
        u1.setRol(Rol.ADMIN);
        u1.setActivo(true);
        u1.setPlan("PREMIUM");

        when(usuarioRepository.findAll()).thenReturn(java.util.List.of(u2, u1));

        java.util.List<com.first.api.first_api.dtoresponse.UsuarioResponse> list = usuarioService.listarUsuarios();

        assertEquals(2, list.size());
        assertEquals(1L, list.get(0).getId());
        assertEquals("A", list.get(0).getNombre());
        assertEquals(2L, list.get(1).getId());
    }

    @Test
    void shouldCrearProductorPorAdminExitoso() {
        UsuarioRequest request = new UsuarioRequest();
        request.setNombre("Laura Diaz");
        request.setEmail("laura@mail.com");
        request.setPassword("clave123");

        when(usuarioRepository.findByEmail("laura@mail.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("clave123")).thenReturn("encodedClave123");
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario u = invocation.getArgument(0);
            u.setId(10L);
            return u;
        });

        com.first.api.first_api.dtoresponse.UsuarioResponse resp = usuarioService.crearProductorPorAdmin(request);

        assertNotNull(resp);
        assertEquals(10L, resp.getId());
        assertEquals("Laura Diaz", resp.getNombre());
        assertEquals("laura@mail.com", resp.getEmail());
        assertEquals(Rol.PRODUCTOR, resp.getRol());
        assertEquals("BASICO", resp.getPlan());
        assertTrue(resp.isActivo());

        verify(emailService, never()).enviarCorreoVerificacion(any(), any());
    }

    @Test
    void shouldThrowDuplicateResourceExceptionWhenCrearProductorConEmailExistente() {
        UsuarioRequest request = new UsuarioRequest();
        request.setEmail("existente@mail.com");
        when(usuarioRepository.findByEmail("existente@mail.com")).thenReturn(Optional.of(new Usuario()));

        assertThrows(com.first.api.first_api.exceptions.DuplicateResourceException.class, () -> {
            usuarioService.crearProductorPorAdmin(request);
        });
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }

    @Test
    void shouldCambiarEstadoActivoExitoso() {
        Usuario usuario = new Usuario();
        usuario.setId(5L);
        usuario.setEmail("productor@mail.com");
        usuario.setActivo(true);

        when(usuarioRepository.findById(5L)).thenReturn(Optional.of(usuario));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(invocation -> invocation.getArgument(0));

        org.springframework.security.core.Authentication auth = mock(org.springframework.security.core.Authentication.class);
        when(auth.getName()).thenReturn("admin@mail.com");
        org.springframework.security.core.context.SecurityContext securityContext = mock(org.springframework.security.core.context.SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(auth);
        org.springframework.security.core.context.SecurityContextHolder.setContext(securityContext);

        com.first.api.first_api.dtoresponse.UsuarioResponse resp = usuarioService.cambiarEstadoActivo(5L, false);

        assertFalse(resp.isActivo());
        verify(usuarioRepository, times(1)).save(usuario);
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @Test
    void shouldThrowBusinessRuleExceptionWhenAdminDesactivaSuPropiaCuenta() {
        Usuario admin = new Usuario();
        admin.setId(1L);
        admin.setEmail("admin@mail.com");
        admin.setActivo(true);

        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(admin));

        org.springframework.security.core.Authentication auth = mock(org.springframework.security.core.Authentication.class);
        when(auth.getName()).thenReturn("admin@mail.com");
        org.springframework.security.core.context.SecurityContext securityContext = mock(org.springframework.security.core.context.SecurityContext.class);
        when(securityContext.getAuthentication()).thenReturn(auth);
        org.springframework.security.core.context.SecurityContextHolder.setContext(securityContext);

        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> {
            usuarioService.cambiarEstadoActivo(1L, false);
        });

        assertEquals("No puedes desactivar tu propia cuenta de administrador.", ex.getMessage());
        verify(usuarioRepository, never()).save(any(Usuario.class));
        org.springframework.security.core.context.SecurityContextHolder.clearContext();
    }

    @Test
    void shouldResetearPasswordPorAdminExitoso() {
        Usuario usuario = new Usuario();
        usuario.setId(3L);
        usuario.setPassword("oldEncoded");

        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(usuario));
        when(passwordEncoder.encode("nuevaPassword123")).thenReturn("newEncoded");

        usuarioService.resetearPasswordPorAdmin(3L, "nuevaPassword123");

        assertEquals("newEncoded", usuario.getPassword());
        verify(usuarioRepository, times(1)).save(usuario);
    }

    @Test
    void shouldThrowBusinessRuleExceptionWhenResetearPasswordCorta() {
        BusinessRuleException ex = assertThrows(BusinessRuleException.class, () -> {
            usuarioService.resetearPasswordPorAdmin(3L, "123");
        });

        assertEquals("La nueva contraseña debe tener al menos 6 caracteres.", ex.getMessage());
        verify(usuarioRepository, never()).save(any(Usuario.class));
    }
}
