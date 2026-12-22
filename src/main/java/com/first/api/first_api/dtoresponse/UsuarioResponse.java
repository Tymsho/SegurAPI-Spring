package com.first.api.first_api.dtoresponse;

import com.first.api.first_api.models.Rol;
import lombok.Data;

@Data
public class UsuarioResponse {
    private Long id;
    private String nombre;
    private String email;
    private Rol rol;
    private boolean activo;
    private String plan;

    public UsuarioResponse() {
    }

    public UsuarioResponse(Long id, String nombre, String email, Rol rol, boolean activo, String plan) {
        this.id = id;
        this.nombre = nombre;
        this.email = email;
        this.rol = rol;
        this.activo = activo;
        this.plan = plan;
    }
}
