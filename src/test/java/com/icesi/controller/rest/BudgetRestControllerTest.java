package com.icesi.controller.rest;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Budget;
import com.icesi.model.Category;
import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.security.SecurityUser;
import com.icesi.service.IBudgetService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.hamcrest.Matchers.endsWith;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
@DisplayName("Tests para BudgetRestController")
class BudgetRestControllerTest {

    private static final Long USER_ID = 2L;
    private static final String BASE = "/rest/budgets";
    private static final String VALID_BODY = """
            {"categoryId": 20, "month": 11, "year": 2026, "capAmount": 350000.00}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IBudgetService budgetService;

    @Test
    @DisplayName("CA-05: GET sin token responde 401")
    void listWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get(BASE))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(budgetService);
    }

    @Test
    @DisplayName("CA-06: GET sin FINANCE_READ responde 403 y no llama al servicio")
    void listWithoutReadPermissionReturns403() throws Exception {
        mockMvc.perform(get(BASE).with(usuario("FINANCE_WRITE")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("No tiene permiso para realizar esta acción."));

        verifyNoInteractions(budgetService);
    }

    @Test
    @DisplayName("CA-01 / CA-02: GET pasa el id del usuario autenticado y los filtros de mes y año al servicio")
    void listFiltersByAuthenticatedUser() throws Exception {
        when(budgetService.findAll(USER_ID, 10, 2026)).thenReturn(List.of(budgetOfOctober()));

        mockMvc.perform(get(BASE)
                        .param("month", "10")
                        .param("year", "2026")
                        .with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(7))
                .andExpect(jsonPath("$[0].categoryName").value("Alimentación"))
                .andExpect(jsonPath("$[0].month").value(10))
                .andExpect(jsonPath("$[0].year").value(2026));

        verify(budgetService).findAll(eq(USER_ID), eq(10), eq(2026));
    }

    @Test
    @DisplayName("CA-01: GET sin parámetros pasa mes y año nulos al servicio")
    void listWithoutFiltersPassesNulls() throws Exception {
        when(budgetService.findAll(USER_ID, null, null)).thenReturn(List.of());

        mockMvc.perform(get(BASE).with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());

        verify(budgetService).findAll(USER_ID, null, null);
    }

    @Test
    @DisplayName("CA-09: GET con mes que no es número responde 400")
    void listWithInvalidMonthReturns400() throws Exception {
        mockMvc.perform(get(BASE)
                        .param("month", "abc")
                        .with(usuario("FINANCE_READ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El valor del parámetro 'month' no es válido."));

        verifyNoInteractions(budgetService);
    }

    @Test
    @DisplayName("CA-09: GET con mes 13 responde 400 desde el servicio")
    void listWithOutOfRangeMonthReturns400() throws Exception {
        when(budgetService.findAll(USER_ID, 13, null))
                .thenThrow(new ValidationException("El mes debe estar entre 1 y 12."));

        mockMvc.perform(get(BASE)
                        .param("month", "13")
                        .with(usuario("FINANCE_READ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El mes debe estar entre 1 y 12."));
    }

    @Test
    @DisplayName("CA-03: GET por id responde 200 con mes, año, tope y la categoría")
    void findByIdReturns200() throws Exception {
        when(budgetService.findById(USER_ID, 7L)).thenReturn(buildBudget(7L));

        mockMvc.perform(get(BASE + "/7").with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.categoryId").value(20))
                .andExpect(jsonPath("$.categoryName").value("Alimentación"))
                .andExpect(jsonPath("$.capAmount").value(350000.00));
    }

    @Test
    @DisplayName("CA-04: GET de un presupuesto ajeno o inexistente responde 404")
    void findByIdForeignOrMissingReturns404() throws Exception {
        when(budgetService.findById(USER_ID, 7L))
                .thenThrow(new EntityNotFoundException("Presupuesto con ID 7 no encontrado."));

        mockMvc.perform(get(BASE + "/7").with(usuario("FINANCE_READ")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Recurso no encontrado."));
    }

    @Test
    @DisplayName("CA-07: POST válido responde 201 con Location del presupuesto creado")
    void createReturns201WithLocation() throws Exception {
        when(budgetService.create(eq(USER_ID), any(Budget.class), eq(20L))).thenReturn(buildBudget(7L));

        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/rest/budgets/7")))
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.categoryName").value("Alimentación"));
    }

    @Test
    @DisplayName("CA-38: POST con mes y año pasados entrega el periodo tal cual al servicio")
    void createWithPastPeriodPassesItThrough() throws Exception {
        when(budgetService.create(eq(USER_ID), any(Budget.class), eq(20L))).thenReturn(buildBudget(7L));

        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId": 20, "month": 1, "year": 2020, "capAmount": 100.00}
                                """)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isCreated());

        ArgumentCaptor<Budget> captor = ArgumentCaptor.forClass(Budget.class);
        verify(budgetService).create(eq(USER_ID), captor.capture(), eq(20L));
        assertEquals(1, captor.getValue().getMonth());
        assertEquals(2020, captor.getValue().getYear());
    }

    @Test
    @DisplayName("CA-12: POST sin FINANCE_WRITE responde 403 y no llama al servicio")
    void createWithoutWritePermissionReturns403() throws Exception {
        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY)
                        .with(usuario("FINANCE_READ")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("No tiene permiso para realizar esta acción."));

        verifyNoInteractions(budgetService);
    }

    @Test
    @DisplayName("CA-09: POST con campos faltantes responde 400 con errors por campo y no llama al servicio")
    void createWithMissingFieldsReturns400() throws Exception {
        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.categoryId").value("La categoría es obligatoria."))
                .andExpect(jsonPath("$.errors.month").value("El mes es obligatorio."))
                .andExpect(jsonPath("$.errors.year").value("El año es obligatorio."))
                .andExpect(jsonPath("$.errors.capAmount").value("El tope es obligatorio."));

        verifyNoInteractions(budgetService);
    }

    @Test
    @DisplayName("CA-09: POST con tope cero responde 400 con errors.capAmount y no llama al servicio")
    void createWithZeroCapReturns400() throws Exception {
        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyWithCap("0"))
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.capAmount").value("El tope debe ser mayor que cero."));

        verifyNoInteractions(budgetService);
    }

    @Test
    @DisplayName("CA-09: POST con tope negativo responde 400 con errors.capAmount y no llama al servicio")
    void createWithNegativeCapReturns400() throws Exception {
        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyWithCap("-5"))
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.capAmount").value("El tope debe ser mayor que cero."));

        verifyNoInteractions(budgetService);
    }

    @Test
    @DisplayName("CA-09: POST con tres decimales responde 400 con errors.capAmount y no llama al servicio")
    void createWithThreeDecimalsReturns400() throws Exception {
        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bodyWithCap("100.123"))
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.capAmount").value("El tope admite máximo 2 decimales."));

        verifyNoInteractions(budgetService);
    }

    @Test
    @DisplayName("CA-09: POST con mes 13 responde 400 con errors.month y no llama al servicio")
    void createWithMonth13Returns400() throws Exception {
        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId": 20, "month": 13, "year": 2026, "capAmount": 100.00}
                                """)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.month").value("El mes debe estar entre 1 y 12."));

        verifyNoInteractions(budgetService);
    }

    @Test
    @DisplayName("CA-09: POST con año de 2 dígitos responde 400 con errors.year y no llama al servicio")
    void createWithTwoDigitYearReturns400() throws Exception {
        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId": 20, "month": 11, "year": 26, "capAmount": 100.00}
                                """)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.year").value("El año debe tener 4 dígitos."));

        verifyNoInteractions(budgetService);
    }

    @Test
    @DisplayName("CA-08: POST con categoría de ingreso responde 400 desde el servicio")
    void createWithIncomeCategoryReturns400() throws Exception {
        when(budgetService.create(eq(USER_ID), any(Budget.class), eq(20L)))
                .thenThrow(new ValidationException("Solo se pueden presupuestar categorías de gasto."));

        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Solo se pueden presupuestar categorías de gasto."));
    }

    @Test
    @DisplayName("CA-11: POST con categoría ajena o inexistente responde 404 desde el servicio")
    void createWithForeignCategoryReturns404() throws Exception {
        when(budgetService.create(eq(USER_ID), any(Budget.class), eq(20L)))
                .thenThrow(new EntityNotFoundException("Categoría con ID 20 no encontrada."));

        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Recurso no encontrado."));
    }

    @Test
    @DisplayName("CA-10: POST duplicado responde 409 desde el servicio")
    void createDuplicatedReturns409() throws Exception {
        when(budgetService.create(eq(USER_ID), any(Budget.class), eq(20L)))
                .thenThrow(new ConflictException("Ya existe un presupuesto para esa categoría en ese mes y año."));

        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("CA-13: PUT válido responde 200 con el presupuesto actualizado")
    void updateReturns200() throws Exception {
        when(budgetService.update(eq(USER_ID), eq(7L), any(Budget.class))).thenReturn(buildBudget(7L));

        mockMvc.perform(put(BASE + "/7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"capAmount": 350000.00}
                                """)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.capAmount").value(350000.00));
    }

    @Test
    @DisplayName("CA-37: PUT con categoría, mes y año extra responde 200 y entrega al servicio solo el tope")
    void updateIgnoresExtraFields() throws Exception {
        when(budgetService.update(eq(USER_ID), eq(7L), any(Budget.class))).thenReturn(buildBudget(7L));

        mockMvc.perform(put(BASE + "/7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId": 99, "month": 3, "year": 2030, "capAmount": 500000.00}
                                """)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isOk());

        ArgumentCaptor<Budget> captor = ArgumentCaptor.forClass(Budget.class);
        verify(budgetService).update(eq(USER_ID), eq(7L), captor.capture());
        Budget changes = captor.getValue();
        assertEquals(0, new BigDecimal("500000.00").compareTo(changes.getCapAmount()));
        assertNull(changes.getMonth());
        assertNull(changes.getYear());
        assertNull(changes.getCategory());
    }

    @Test
    @DisplayName("CA-16: PUT con tope inválido responde 400 con errors.capAmount y no llama al servicio")
    void updateWithInvalidCapReturns400() throws Exception {
        mockMvc.perform(put(BASE + "/7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"capAmount": 0}
                                """)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.capAmount").value("El tope debe ser mayor que cero."));

        verifyNoInteractions(budgetService);
    }

    @Test
    @DisplayName("CA-16: PUT sin tope responde 400 con errors.capAmount y no llama al servicio")
    void updateWithoutCapReturns400() throws Exception {
        mockMvc.perform(put(BASE + "/7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.capAmount").value("El tope es obligatorio."));

        verifyNoInteractions(budgetService);
    }

    @Test
    @DisplayName("CA-15: PUT de un presupuesto ajeno o inexistente responde 404")
    void updateForeignOrMissingReturns404() throws Exception {
        when(budgetService.update(eq(USER_ID), eq(7L), any(Budget.class)))
                .thenThrow(new EntityNotFoundException("Presupuesto con ID 7 no encontrado."));

        mockMvc.perform(put(BASE + "/7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"capAmount": 100.00}
                                """)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA-12: PUT sin FINANCE_WRITE responde 403 y no llama al servicio")
    void updateWithoutWritePermissionReturns403() throws Exception {
        mockMvc.perform(put(BASE + "/7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"capAmount": 100.00}
                                """)
                        .with(usuario("FINANCE_READ")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(budgetService);
    }

    @Test
    @DisplayName("CA-14: DELETE responde 204 y delega en el servicio con el usuario autenticado")
    void deleteReturns204() throws Exception {
        mockMvc.perform(delete(BASE + "/7").with(usuario("FINANCE_WRITE")))
                .andExpect(status().isNoContent());

        verify(budgetService).delete(USER_ID, 7L);
    }

    @Test
    @DisplayName("CA-15: DELETE de un presupuesto ajeno o inexistente responde 404")
    void deleteForeignOrMissingReturns404() throws Exception {
        doThrow(new EntityNotFoundException("Presupuesto con ID 7 no encontrado."))
                .when(budgetService).delete(USER_ID, 7L);

        mockMvc.perform(delete(BASE + "/7").with(usuario("FINANCE_WRITE")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Recurso no encontrado."));
    }

    @Test
    @DisplayName("CA-12: DELETE sin FINANCE_WRITE responde 403 y no llama al servicio")
    void deleteWithoutWritePermissionReturns403() throws Exception {
        mockMvc.perform(delete(BASE + "/7").with(usuario("FINANCE_READ")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(budgetService);
    }

    private String bodyWithCap(String cap) {
        return "{\"categoryId\": 20, \"month\": 11, \"year\": 2026, \"capAmount\": " + cap + "}";
    }

    private RequestPostProcessor usuario(String... permisos) {
        Set<Permission> permissions = Arrays.stream(permisos)
                .map(nombre -> Permission.builder().name(nombre).build())
                .collect(Collectors.toSet());
        Role role = Role.builder().name("FINANZAS").permissions(permissions).build();
        AccessAccount account = AccessAccount.builder()
                .id(USER_ID)
                .email("ana@icesi.edu.co")
                .passwordHash("hash")
                .fullName("Ana Prueba")
                .status('A')
                .roles(Set.of(role))
                .build();
        UserDetails principal = new SecurityUser(account);
        return user(principal);
    }

    private Budget budgetOfOctober() {
        Budget budget = buildBudget(7L);
        budget.setMonth(10);
        return budget;
    }

    private Budget buildBudget(Long id) {
        return Budget.builder()
                .id(id)
                .category(Category.builder().id(20L).name("Alimentación").type('G').build())
                .month(11)
                .year(2026)
                .capAmount(new BigDecimal("350000.00"))
                .build();
    }
}
