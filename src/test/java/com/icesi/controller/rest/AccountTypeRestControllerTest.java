package com.icesi.controller.rest;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.model.AccessAccount;
import com.icesi.model.FinancialAccountType;
import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.security.SecurityUser;
import com.icesi.service.IFinancialAccountTypeService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Tests para AccountTypeRestController")
class AccountTypeRestControllerTest {

    private static final String BASE = "/rest/account-types";
    private static final String BODY = "{\"name\": \"Cripto\"}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IFinancialAccountTypeService service;

    private FinancialAccountType type(Long id, String name) {
        return FinancialAccountType.builder().id(id).name(name).build();
    }

    @Test
    @DisplayName("CA-04: GET sin token responde 401")
    void withoutTokenReturns401() throws Exception {
        mockMvc.perform(get(BASE)).andExpect(status().isUnauthorized());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("CA-01: GET lista el catálogo con FINANCE_READ")
    void listReturns200() throws Exception {
        when(service.findAll()).thenReturn(List.of(type(1L, "Efectivo"), type(2L, "Billetera Digital")));

        mockMvc.perform(get(BASE).with(usuario("USER", "FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Efectivo"))
                .andExpect(jsonPath("$[1].id").value(2));
    }

    @Test
    @DisplayName("CA-05: GET sin FINANCE_READ responde 403")
    void listWithoutReadReturns403() throws Exception {
        mockMvc.perform(get(BASE).with(usuario("USER", "FINANCE_WRITE")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("CA-02: GET por id devuelve el tipo")
    void findByIdReturns200() throws Exception {
        when(service.findById(1L)).thenReturn(type(1L, "Efectivo"));

        mockMvc.perform(get(BASE + "/1").with(usuario("USER", "FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Efectivo"));
    }

    @Test
    @DisplayName("CA-03: GET de un tipo inexistente responde 404")
    void findByIdMissingReturns404() throws Exception {
        when(service.findById(99L)).thenThrow(new EntityNotFoundException("Tipo de cuenta con ID 99 no encontrado."));

        mockMvc.perform(get(BASE + "/99").with(usuario("USER", "FINANCE_READ")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Recurso no encontrado."));
    }

    @Test
    @DisplayName("CA-06: POST por ADMIN responde 201 con Location")
    void createByAdminReturns201() throws Exception {
        when(service.create(any(FinancialAccountType.class))).thenReturn(type(5L, "Cripto"));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(BODY)
                        .with(usuario("ADMIN", "FINANCE_READ", "FINANCE_WRITE")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/rest/account-types/5")))
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.name").value("Cripto"));
    }

    @Test
    @DisplayName("CA-13: POST, PUT y DELETE por un USER responden 403 y no llaman al servicio")
    void writesByUserReturn403() throws Exception {
        RequestPostProcessor normalUser = usuario("USER", "FINANCE_READ", "FINANCE_WRITE");

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(BODY).with(normalUser))
                .andExpect(status().isForbidden());
        mockMvc.perform(put(BASE + "/1").contentType(MediaType.APPLICATION_JSON).content(BODY).with(normalUser))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(BASE + "/1").with(normalUser))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("CA-07: POST con nombre en blanco o de más de 50 caracteres responde 400 con errors.name")
    void createWithInvalidNameReturns400() throws Exception {
        RequestPostProcessor admin = usuario("ADMIN", "FINANCE_READ");

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"  \"}").with(admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").value("El nombre es obligatorio."));
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"" + "x".repeat(51) + "\"}").with(admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").value("El nombre admite máximo 50 caracteres."));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("CA-08: POST con nombre repetido responde 409")
    void createDuplicateReturns409() throws Exception {
        when(service.create(any(FinancialAccountType.class)))
                .thenThrow(new ConflictException("Ya existe un tipo de cuenta con el nombre 'Cripto'."));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(BODY).with(usuario("ADMIN", "FINANCE_READ")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Ya existe un tipo de cuenta con el nombre 'Cripto'."));
    }

    @Test
    @DisplayName("CA-09: PUT por ADMIN responde 200 con el nombre nuevo")
    void updateReturns200() throws Exception {
        when(service.update(eq(1L), any(FinancialAccountType.class))).thenReturn(type(1L, "Cripto"));

        mockMvc.perform(put(BASE + "/1").contentType(MediaType.APPLICATION_JSON).content(BODY)
                        .with(usuario("ADMIN", "FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Cripto"));
    }

    @Test
    @DisplayName("CA-12: PUT de un tipo inexistente responde 404 y con nombre repetido responde 409")
    void updateMissingAndDuplicate() throws Exception {
        when(service.update(eq(99L), any(FinancialAccountType.class)))
                .thenThrow(new EntityNotFoundException("Tipo de cuenta con ID 99 no encontrado."));
        when(service.update(eq(1L), any(FinancialAccountType.class)))
                .thenThrow(new ConflictException("Ya existe un tipo de cuenta con el nombre 'Cripto'."));
        RequestPostProcessor admin = usuario("ADMIN", "FINANCE_READ");

        mockMvc.perform(put(BASE + "/99").contentType(MediaType.APPLICATION_JSON).content(BODY).with(admin))
                .andExpect(status().isNotFound());
        mockMvc.perform(put(BASE + "/1").contentType(MediaType.APPLICATION_JSON).content(BODY).with(admin))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("CA-10: DELETE por ADMIN responde 204")
    void deleteReturns204() throws Exception {
        mockMvc.perform(delete(BASE + "/1").with(usuario("ADMIN", "FINANCE_READ")))
                .andExpect(status().isNoContent());

        verify(service).delete(1L);
    }

    @Test
    @DisplayName("CA-11 / CA-12: DELETE con cuentas asociadas responde 409 y de un tipo inexistente 404")
    void deleteConflictAndMissing() throws Exception {
        doThrow(new ConflictException("No se puede eliminar un tipo de cuenta con cuentas asociadas."))
                .when(service).delete(1L);
        doThrow(new EntityNotFoundException("Tipo de cuenta con ID 99 no encontrado.")).when(service).delete(99L);
        RequestPostProcessor admin = usuario("ADMIN", "FINANCE_READ");

        mockMvc.perform(delete(BASE + "/1").with(admin))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("No se puede eliminar un tipo de cuenta con cuentas asociadas."));
        mockMvc.perform(delete(BASE + "/99").with(admin)).andExpect(status().isNotFound());
    }

    /** Primer argumento: nombre del rol; el resto, permisos. */
    private RequestPostProcessor usuario(String roleName, String... permisos) {
        // Permission compara por id: cada permiso lleva uno distinto para que el Set no los colapse.
        Set<Permission> permissions = new HashSet<>();
        for (int i = 0; i < permisos.length; i++) {
            permissions.add(Permission.builder().id((long) i + 1).name(permisos[i]).build());
        }
        Role role = Role.builder().name(roleName).permissions(permissions).build();
        AccessAccount account = AccessAccount.builder()
                .id(2L).email("ana@icesi.edu.co").passwordHash("hash").fullName("Ana Prueba")
                .status('A').roles(Set.of(role)).build();
        return user(new SecurityUser(account));
    }
}
