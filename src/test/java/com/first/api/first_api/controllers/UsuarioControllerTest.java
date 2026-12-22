package com.first.api.first_api.controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.first.api.first_api.dtorequest.UsuarioRequest;
import com.first.api.first_api.dtoresponse.UsuarioResponse;
import com.first.api.first_api.exceptions.GlobalExceptionHandler;
import com.first.api.first_api.models.Rol;
import com.first.api.first_api.security.JwtAuthenticationFilter;
import com.first.api.first_api.security.JwtUtils;
import com.first.api.first_api.security.UserDetailsServiceImpl;
import com.first.api.first_api.services.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UsuarioController.class)
@Import({JwtAuthenticationFilter.class, GlobalExceptionHandler.class})
@SuppressWarnings("null")
class UsuarioControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private UsuarioService usuarioService;

    @MockitoBean
    private JwtUtils jwtUtils;

    @MockitoBean
    private UserDetailsServiceImpl userDetailsService;

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldListarUsuarios() throws Exception {
        UsuarioResponse u1 = new UsuarioResponse(1L, "Admin", "admin@mail.com", Rol.ADMIN, true, "PREMIUM");
        UsuarioResponse u2 = new UsuarioResponse(2L, "Productor", "prod@mail.com", Rol.PRODUCTOR, true, "BASICO");

        when(usuarioService.listarUsuarios()).thenReturn(List.of(u1, u2));

        mockMvc.perform(get("/api/usuarios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].email").value("admin@mail.com"))
                .andExpect(jsonPath("$[1].nombre").value("Productor"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldCrearProductorPorAdmin() throws Exception {
        UsuarioRequest req = new UsuarioRequest();
        req.setNombre("Nuevo Productor");
        req.setEmail("nuevo@mail.com");
        req.setPassword("segura123");

        UsuarioResponse resp = new UsuarioResponse(10L, "Nuevo Productor", "nuevo@mail.com", Rol.PRODUCTOR, true, "BASICO");

        when(usuarioService.crearProductorPorAdmin(any(UsuarioRequest.class))).thenReturn(resp);

        mockMvc.perform(post("/api/usuarios/admin/crear")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10L))
                .andExpect(jsonPath("$.nombre").value("Nuevo Productor"))
                .andExpect(jsonPath("$.plan").value("BASICO"))
                .andExpect(jsonPath("$.activo").value(true));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldCambiarEstadoUsuario() throws Exception {
        UsuarioResponse resp = new UsuarioResponse(5L, "Productor", "prod@mail.com", Rol.PRODUCTOR, false, "BASICO");

        when(usuarioService.cambiarEstadoActivo(5L, false)).thenReturn(resp);

        mockMvc.perform(put("/api/usuarios/5/estado")
                .with(csrf())
                .param("activo", "false"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activo").value(false));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void shouldResetearPassword() throws Exception {
        doNothing().when(usuarioService).resetearPasswordPorAdmin(eq(5L), eq("nuevaClave123"));

        Map<String, String> body = Map.of("password", "nuevaClave123");

        mockMvc.perform(put("/api/usuarios/5/password")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Contraseña actualizada correctamente"));
    }
}
