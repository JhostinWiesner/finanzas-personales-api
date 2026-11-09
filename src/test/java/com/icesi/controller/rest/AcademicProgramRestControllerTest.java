package com.icesi.controller.rest;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.model.AcademicProgram;
import com.icesi.model.AccessAccount;
import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.security.SecurityUser;
import com.icesi.service.IAcademicProgramService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@DisplayName("Tests para AcademicProgramRestController (escritura del catálogo, solo ADMIN)")
class AcademicProgramRestControllerTest {

    private static final String BASE = "/rest/academic-programs";
    private static final String BODY = "{\"name\": \"Derecho\"}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IAcademicProgramService service;

    private AcademicProgram program(Long id, String name) {
        return AcademicProgram.builder().id(id).name(name).build();
    }

    @Test
    @DisplayName("CA-27: POST por ADMIN responde 201 con Location y el id generado")
    void createByAdminReturns201() throws Exception {
        when(service.create(any(AcademicProgram.class))).thenReturn(program(6L, "Derecho"));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(BODY).with(admin()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/rest/academic-programs/6")))
                .andExpect(jsonPath("$.id").value(6))
                .andExpect(jsonPath("$.name").value("Derecho"));
    }

    @Test
    @DisplayName("CA-29: POST y PUT con name vacío, en blanco, ausente o de más de 100 caracteres responden 400 con errors.name")
    void invalidNameReturns400() throws Exception {
        for (String body : new String[]{"{\"name\": \"\"}", "{\"name\": \"   \"}", "{}",
                "{\"name\": \"" + "x".repeat(101) + "\"}"}) {
            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(body).with(admin()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.name").exists());
            mockMvc.perform(put(BASE + "/1").contentType(MediaType.APPLICATION_JSON).content(body).with(admin()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.name").exists());
        }

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("CA-28 / CA-32: POST y PUT con un nombre repetido responden 409")
    void duplicateNameReturns409() throws Exception {
        when(service.create(any(AcademicProgram.class)))
                .thenThrow(new ConflictException("Ya existe un programa académico con el nombre Derecho."));
        when(service.update(eq(1L), any(AcademicProgram.class)))
                .thenThrow(new ConflictException("Ya existe un programa académico con el nombre Derecho."));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(BODY).with(admin()))
                .andExpect(status().isConflict());
        mockMvc.perform(put(BASE + "/1").contentType(MediaType.APPLICATION_JSON).content(BODY).with(admin()))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("CA-30: PUT por ADMIN responde 200 con el nombre nuevo")
    void updateByAdminReturns200() throws Exception {
        when(service.update(eq(1L), any(AcademicProgram.class))).thenReturn(program(1L, "Derecho"));

        mockMvc.perform(put(BASE + "/1").contentType(MediaType.APPLICATION_JSON).content(BODY).with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Derecho"));
    }

    @Test
    @DisplayName("CA-33: PUT y DELETE de un id inexistente responden 404")
    void unknownIdReturns404() throws Exception {
        when(service.update(eq(99L), any(AcademicProgram.class)))
                .thenThrow(new EntityNotFoundException("Programa académico con ID 99 no encontrado."));
        doThrow(new EntityNotFoundException("Programa académico con ID 99 no encontrado.")).when(service).delete(99L);

        mockMvc.perform(put(BASE + "/99").contentType(MediaType.APPLICATION_JSON).content(BODY).with(admin()))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete(BASE + "/99").with(admin())).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA-34: DELETE por ADMIN responde 204 sin cuerpo")
    void deleteByAdminReturns204() throws Exception {
        mockMvc.perform(delete(BASE + "/1").with(admin()))
                .andExpect(status().isNoContent());

        verify(service).delete(1L);
    }

    @Test
    @DisplayName("CA-35: DELETE de un programa asignado a un usuario responde 409")
    void deleteAssignedReturns409() throws Exception {
        doThrow(new ConflictException("El programa está asignado a al menos un usuario.")).when(service).delete(2L);

        mockMvc.perform(delete(BASE + "/2").with(admin())).andExpect(status().isConflict());
    }

    @Test
    @DisplayName("CA-36: POST, PUT y DELETE por un USER (aunque tenga FINANCE_WRITE) responden 403 sin llamar al servicio")
    void writesByUserReturn403() throws Exception {
        RequestPostProcessor normalUser = usuario("USER", "FINANCE_READ", "FINANCE_WRITE");

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(BODY).with(normalUser))
                .andExpect(status().isForbidden());
        mockMvc.perform(put(BASE + "/1").contentType(MediaType.APPLICATION_JSON).content(BODY).with(normalUser))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(BASE + "/1").with(normalUser)).andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("CA-37: POST, PUT y DELETE sin token responden 401")
    void writesWithoutTokenReturn401() throws Exception {
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(put(BASE + "/1").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete(BASE + "/1")).andExpect(status().isUnauthorized());

        verifyNoInteractions(service);
    }

    private RequestPostProcessor admin() {
        return usuario("ADMIN", "FINANCE_READ", "FINANCE_WRITE");
    }

    private RequestPostProcessor usuario(String roleName, String... permisos) {
        // Permission compara por id: cada permiso lleva uno distinto para que el Set no los colapse.
        Set<Permission> permissions = new HashSet<>();
        for (int i = 0; i < permisos.length; i++) {
            permissions.add(Permission.builder().id((long) i + 1).name(permisos[i]).build());
        }
        Role role = Role.builder().name(roleName).permissions(permissions).build();
        AccessAccount account = AccessAccount.builder()
                .id(1L).email("admin@icesi.edu.co").passwordHash("hash").fullName("Admin Prueba")
                .status('A').roles(Set.of(role)).build();
        return user(new SecurityUser(account));
    }
}
