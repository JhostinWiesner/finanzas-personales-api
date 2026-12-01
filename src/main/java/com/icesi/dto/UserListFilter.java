package com.icesi.dto;

import lombok.Data;

/**
 * Filtros y pagina del listado de cuentas del MVC ({@code /mvc/admin/users}). Los criterios vacios o invalidos los
 * descarta el servicio; la pagina negativa la normaliza el controlador.
 */
@Data
public class UserListFilter {
    private String q;
    private String roleName;
    private String status;
    private int page;
}
