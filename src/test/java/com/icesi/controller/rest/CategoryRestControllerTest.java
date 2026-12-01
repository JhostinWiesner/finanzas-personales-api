package com.icesi.controller.rest;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Category;
import com.icesi.security.TestSecurityUsers;
import com.icesi.service.ICategoryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Tests para CategoryRestController")
class CategoryRestControllerTest extends RestControllerMockTestBase {

    private static final Long USER_ID = 2L;
    private static final String BASE = "/rest/categories";
    private static final String OWN_BODY = "{\"name\": \"Mascotas\", \"type\": \"G\"}";
    private static final String GLOBAL_BODY = "{\"name\": \"Salud\", \"type\": \"G\", \"global\": true}";
    private static final String UPDATE_BODY = "{\"name\": \"Nueva\", \"type\": \"I\"}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ICategoryService service;

    private Category own(Long id) {
        return Category.builder().id(id).name("Mascotas").type('G')
                .accessAccount(AccessAccount.builder().id(USER_ID).build()).build();
    }

    private Category global(Long id) {
        return Category.builder().id(id).name("Salud").type('G').build();
    }

    @Test
    @DisplayName("CA-45: GET sin token responde 401")
    void withoutTokenReturns401() throws Exception {
        mockMvc.perform(get(BASE)).andExpect(status().isUnauthorized());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("CA-41: GET lista globales y propias con el campo global")
    void listReturnsGlobalAndOwn() throws Exception {
        when(service.findAll(USER_ID, null)).thenReturn(List.of(global(1L), own(4L)));

        mockMvc.perform(get(BASE).with(usuario("USER", "FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].global").value(true))
                .andExpect(jsonPath("$[1].global").value(false))
                .andExpect(jsonPath("$[1].type").value("G"));
    }

    @Test
    @DisplayName("CA-42: GET con type=I pasa el filtro; type=X responde 400")
    void listFilterByType() throws Exception {
        when(service.findAll(USER_ID, 'I')).thenReturn(List.of());
        when(service.findAll(USER_ID, 'X')).thenThrow(new ValidationException("El tipo debe ser 'I' o 'G'."));

        mockMvc.perform(get(BASE).param("type", "I").with(usuario("USER", "FINANCE_READ")))
                .andExpect(status().isOk());
        mockMvc.perform(get(BASE).param("type", "X").with(usuario("USER", "FINANCE_READ")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("CA-45: GET sin FINANCE_READ responde 403")
    void listWithoutReadReturns403() throws Exception {
        mockMvc.perform(get(BASE).with(usuario("USER", "FINANCE_WRITE"))).andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("CA-43 / CA-44 / RN-17: GET por id devuelve global o propia; la de otro usuario responde 404")
    void findById() throws Exception {
        when(service.findById(USER_ID, 1L)).thenReturn(global(1L));
        when(service.findById(USER_ID, 5L)).thenThrow(new EntityNotFoundException("Categoría con ID 5 no encontrada."));
        RequestPostProcessor reader = usuario("USER", "FINANCE_READ");

        mockMvc.perform(get(BASE + "/1").with(reader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.global").value(true));
        mockMvc.perform(get(BASE + "/5").with(reader)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA-46: USER crea una propia → 201 con Location y global=false; admin=false, global=false")
    void userCreatesOwn() throws Exception {
        when(service.create(eq(USER_ID), eq(false), eq(true), eq(false), any(Category.class))).thenReturn(own(9L));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(OWN_BODY)
                        .with(usuario("USER", "FINANCE_READ", "FINANCE_WRITE")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/rest/categories/9")))
                .andExpect(jsonPath("$.global").value(false));
    }

    @Test
    @DisplayName("CA-55: ADMIN crea una global → 201 con global=true; admin=true, global=true")
    void adminCreatesGlobal() throws Exception {
        when(service.create(eq(USER_ID), eq(true), eq(true), eq(true), any(Category.class))).thenReturn(global(6L));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(GLOBAL_BODY)
                        .with(usuario("ADMIN", "FINANCE_READ", "FINANCE_WRITE")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.global").value(true));
    }

    @Test
    @DisplayName("CA-66 / RN-19: ADMIN con global=false crea una propia (admin=true, global=false)")
    void adminWithoutGlobalFlagCreatesOwn() throws Exception {
        when(service.create(eq(USER_ID), eq(true), eq(true), eq(false), any(Category.class))).thenReturn(own(10L));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(OWN_BODY)
                        .with(usuario("ADMIN", "FINANCE_READ", "FINANCE_WRITE")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.global").value(false));

        verify(service).create(eq(USER_ID), eq(true), eq(true), eq(false), any(Category.class));
    }

    @Test
    @DisplayName("CA-65: USER con global=true recibe 403 (lanzado por el servicio)")
    void userCreatesGlobalReturns403() throws Exception {
        when(service.create(eq(USER_ID), eq(false), eq(true), eq(true), any(Category.class)))
                .thenThrow(new AccessDeniedException("Solo un administrador puede crear categorías globales."));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(GLOBAL_BODY)
                        .with(usuario("USER", "FINANCE_READ", "FINANCE_WRITE")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("CA-47: POST con tipo fuera de I|G o nombre en blanco responde 400")
    void createInvalidReturns400() throws Exception {
        RequestPostProcessor writer = usuario("USER", "FINANCE_WRITE");

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"X\", \"type\": \"Z\"}").with(writer))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.type").value("El tipo debe ser I o G."));
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \" \", \"type\": \"G\"}").with(writer))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").value("El nombre es obligatorio."));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("CA-48 / CA-56 / CA-63: POST con nombre repetido responde 409")
    void createDuplicateReturns409() throws Exception {
        when(service.create(eq(USER_ID), eq(false), eq(true), eq(false), any(Category.class)))
                .thenThrow(new ConflictException("Ya existe una categoría con el nombre 'Mascotas'."));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(OWN_BODY)
                        .with(usuario("USER", "FINANCE_WRITE")))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("CA-45: POST sin FINANCE_WRITE responde 403")
    void createWithoutWriteReturns403() throws Exception {
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(OWN_BODY)
                        .with(usuario("USER", "FINANCE_READ")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("CA-49: PUT de una propia sin usos responde 200")
    void updateOwn() throws Exception {
        when(service.update(eq(USER_ID), eq(false), eq(true), eq(4L), any(Category.class)))
                .thenReturn(Category.builder().id(4L).name("Nueva").type('I')
                        .accessAccount(AccessAccount.builder().id(USER_ID).build()).build());

        mockMvc.perform(put(BASE + "/4").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY)
                        .with(usuario("USER", "FINANCE_WRITE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Nueva"))
                .andExpect(jsonPath("$.type").value("I"));
    }

    @Test
    @DisplayName("CA-51 / CA-58 / CA-48: PUT con usos o con nombre repetido responde 409")
    void updateConflict() throws Exception {
        when(service.update(eq(USER_ID), eq(false), eq(true), eq(4L), any(Category.class)))
                .thenThrow(new ConflictException("No se puede modificar ni eliminar una categoría con movimientos, recurrentes o presupuestos."));

        mockMvc.perform(put(BASE + "/4").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY)
                        .with(usuario("USER", "FINANCE_WRITE")))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("CA-53 / RN-13: PUT y DELETE de una global por USER responden 403")
    void userModifiesGlobalReturns403() throws Exception {
        when(service.update(eq(USER_ID), eq(false), eq(true), eq(1L), any(Category.class)))
                .thenThrow(new AccessDeniedException("Solo un administrador puede modificar categorías globales."));
        doThrow(new AccessDeniedException("Solo un administrador puede modificar categorías globales."))
                .when(service).delete(USER_ID, false, true, 1L);
        RequestPostProcessor writer = usuario("USER", "FINANCE_WRITE");

        mockMvc.perform(put(BASE + "/1").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY).with(writer))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(BASE + "/1").with(writer)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("CA-57: ADMIN actualiza una global (admin=true)")
    void adminUpdatesGlobal() throws Exception {
        when(service.update(eq(USER_ID), eq(true), eq(true), eq(1L), any(Category.class))).thenReturn(global(1L));

        mockMvc.perform(put(BASE + "/1").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY)
                        .with(usuario("ADMIN", "FINANCE_WRITE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.global").value(true));
    }

    @Test
    @DisplayName("CA-52 / CA-59 / RN-17: PUT y DELETE de una propia de otro usuario responden 404, también con ADMIN")
    void foreignOwnReturns404() throws Exception {
        when(service.update(eq(USER_ID), eq(true), eq(true), eq(5L), any(Category.class)))
                .thenThrow(new EntityNotFoundException("Categoría con ID 5 no encontrada."));
        doThrow(new EntityNotFoundException("Categoría con ID 5 no encontrada."))
                .when(service).delete(USER_ID, true, true, 5L);
        RequestPostProcessor admin = usuario("ADMIN", "FINANCE_WRITE");

        mockMvc.perform(put(BASE + "/5").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY).with(admin))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete(BASE + "/5").with(admin)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA-50: DELETE de una propia responde 204")
    void deleteOwn() throws Exception {
        mockMvc.perform(delete(BASE + "/4").with(usuario("USER", "FINANCE_WRITE")))
                .andExpect(status().isNoContent());

        verify(service).delete(USER_ID, false, true, 4L);
    }

    @Test
    @DisplayName("CA-51: DELETE con usos responde 409")
    void deleteInUseReturns409() throws Exception {
        doThrow(new ConflictException("No se puede modificar ni eliminar una categoría con movimientos, recurrentes o presupuestos."))
                .when(service).delete(USER_ID, false, true, 4L);

        mockMvc.perform(delete(BASE + "/4").with(usuario("USER", "FINANCE_WRITE")))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("CA-45: PUT y DELETE sin FINANCE_WRITE responden 403")
    void writesWithoutPermissionReturn403() throws Exception {
        RequestPostProcessor reader = usuario("USER", "FINANCE_READ");

        mockMvc.perform(put(BASE + "/4").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY).with(reader))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(BASE + "/4").with(reader)).andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    // ---- backend-admin-permissions: ADMIN con solo CATALOG_ADMIN ----

    @Test
    @DisplayName("CA-05: ADMIN con CATALOG_ADMIN lista y consulta categorías (200)")
    void catalogAdminReadsCategories() throws Exception {
        when(service.findAll(USER_ID, null)).thenReturn(List.of(global(1L)));
        when(service.findById(USER_ID, 1L)).thenReturn(global(1L));
        RequestPostProcessor catalogAdmin = usuario("ADMIN", "CATALOG_ADMIN");

        mockMvc.perform(get(BASE).with(catalogAdmin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].global").value(true));
        mockMvc.perform(get(BASE + "/1").with(catalogAdmin)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("CA-06: ADMIN con CATALOG_ADMIN crea una global → 201; admin=true, financeWriter=false, global=true")
    void catalogAdminCreatesGlobal() throws Exception {
        when(service.create(eq(USER_ID), eq(true), eq(false), eq(true), any(Category.class))).thenReturn(global(6L));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(GLOBAL_BODY)
                        .with(usuario("ADMIN", "CATALOG_ADMIN")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/rest/categories/6")))
                .andExpect(jsonPath("$.global").value(true));
    }

    @Test
    @DisplayName("CA-06 / RN-05: ADMIN con CATALOG_ADMIN crea una propia → 403 (lanzado por el servicio); financeWriter=false, global=false")
    void catalogAdminCreatesOwnReturns403() throws Exception {
        when(service.create(eq(USER_ID), eq(true), eq(false), eq(false), any(Category.class)))
                .thenThrow(new AccessDeniedException("Solo quien gestiona finanzas puede crear categorías propias."));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(OWN_BODY)
                        .with(usuario("ADMIN", "CATALOG_ADMIN")))
                .andExpect(status().isForbidden());

        verify(service).create(eq(USER_ID), eq(true), eq(false), eq(false), any(Category.class));
    }

    @Test
    @DisplayName("CA-07: ADMIN con CATALOG_ADMIN actualiza (200) y elimina (204) una global")
    void catalogAdminUpdatesAndDeletesGlobal() throws Exception {
        when(service.update(eq(USER_ID), eq(true), eq(false), eq(1L), any(Category.class))).thenReturn(global(1L));
        RequestPostProcessor catalogAdmin = usuario("ADMIN", "CATALOG_ADMIN");

        mockMvc.perform(put(BASE + "/1").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY).with(catalogAdmin))
                .andExpect(status().isOk());
        mockMvc.perform(delete(BASE + "/1").with(catalogAdmin)).andExpect(status().isNoContent());

        verify(service).delete(USER_ID, true, false, 1L);
    }

    @Test
    @DisplayName("CA-07: ADMIN con CATALOG_ADMIN sobre una propia de otro usuario recibe 404 en PUT y DELETE")
    void catalogAdminForeignOwnReturns404() throws Exception {
        when(service.update(eq(USER_ID), eq(true), eq(false), eq(5L), any(Category.class)))
                .thenThrow(new EntityNotFoundException("Categoría con ID 5 no encontrada."));
        doThrow(new EntityNotFoundException("Categoría con ID 5 no encontrada."))
                .when(service).delete(USER_ID, true, false, 5L);
        RequestPostProcessor catalogAdmin = usuario("ADMIN", "CATALOG_ADMIN");

        mockMvc.perform(put(BASE + "/5").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY).with(catalogAdmin))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete(BASE + "/5").with(catalogAdmin)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA-04: ADMIN que conserva FINANCE_WRITE y tiene CATALOG_ADMIN crea una propia → 201; financeWriter=true")
    void adminWithFinanceWriterAndCatalogAdminCreatesOwn() throws Exception {
        when(service.create(eq(USER_ID), eq(true), eq(true), eq(false), any(Category.class))).thenReturn(own(10L));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(OWN_BODY)
                        .with(usuario("ADMIN", "FINANCE_READ", "FINANCE_WRITE", "CATALOG_ADMIN")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.global").value(false));
    }

    @Test
    @DisplayName("RN-02: quien no tiene FINANCE_* ni CATALOG_ADMIN recibe 403 en GET y POST (con cuerpo válido)")
    void withoutCatalogOrFinancePermissionsReturns403() throws Exception {
        RequestPostProcessor other = usuario("USER", "SAVINGS_MANAGE");

        mockMvc.perform(get(BASE).with(other)).andExpect(status().isForbidden());
        mockMvc.perform(get(BASE + "/1").with(other)).andExpect(status().isForbidden());
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(OWN_BODY).with(other))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    /** Primer argumento: nombre del rol (ADMIN arma ROLE_ADMIN); el resto, permisos. */
    private RequestPostProcessor usuario(String roleName, String... permisos) {
        return TestSecurityUsers.asUser(USER_ID, roleName, permisos);
    }
}
