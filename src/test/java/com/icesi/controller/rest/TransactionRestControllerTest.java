package com.icesi.controller.rest;

import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Category;
import com.icesi.model.FinancialAccount;
import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.model.Transaction;
import com.icesi.security.SecurityUser;
import com.icesi.service.ITransactionService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
@DisplayName("Tests para TransactionRestController")
class TransactionRestControllerTest {

    private static final Long USER_ID = 2L;
    private static final String BASE = "/rest/transactions";
    private static final LocalDate DATE = LocalDate.of(2026, 10, 5);
    private static final String VALID_BODY = """
            {"financialAccountId": 10, "categoryId": 20, "amount": 30000.50,
             "date": "2026-10-05", "description": "Almuerzo"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ITransactionService transactionService;

    @Test
    @DisplayName("CA-01: GET sin token responde 401")
    void listWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get(BASE))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(transactionService);
    }

    @Test
    @DisplayName("CA-05 / RN-01: GET con filtros pasa el id del usuario autenticado y los filtros al servicio")
    void listFiltersByAuthenticatedUser() throws Exception {
        LocalDate from = LocalDate.of(2026, 10, 1);
        LocalDate to = LocalDate.of(2026, 10, 31);
        when(transactionService.findAll(USER_ID, 10L, from, to)).thenReturn(List.of(buildTransaction()));

        mockMvc.perform(get(BASE)
                        .param("accountId", "10")
                        .param("from", "2026-10-01")
                        .param("to", "2026-10-31")
                        .with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].financialAccountName").value("Cuenta principal"))
                .andExpect(jsonPath("$[0].categoryType").value("G"));

        verify(transactionService).findAll(eq(USER_ID), eq(10L), eq(from), eq(to));
    }

    @Test
    @DisplayName("CA-07: GET con fecha mal formada responde 400")
    void listWithInvalidDateReturns400() throws Exception {
        mockMvc.perform(get(BASE)
                        .param("from", "no-es-fecha")
                        .with(usuario("FINANCE_READ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El valor del parámetro 'from' no es válido."));

        verifyNoInteractions(transactionService);
    }

    @Test
    @DisplayName("CA-06 / RN-01: GET de un movimiento ajeno o inexistente responde 404")
    void findByIdForeignOrMissingReturns404() throws Exception {
        when(transactionService.findById(USER_ID, 7L))
                .thenThrow(new EntityNotFoundException("Movimiento con ID 7 no encontrado."));

        mockMvc.perform(get(BASE + "/7").with(usuario("FINANCE_READ")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Recurso no encontrado."));
    }

    @Test
    @DisplayName("CA-03: POST válido responde 201 con Location del movimiento creado")
    void createReturns201WithLocation() throws Exception {
        when(transactionService.create(eq(USER_ID), any(Transaction.class), eq(10L), eq(20L)))
                .thenReturn(buildTransactionWithId(7L));

        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/rest/transactions/7")))
                .andExpect(jsonPath("$.id").value(7));
    }

    @Test
    @DisplayName("CA-14: POST sin FINANCE_WRITE responde 403 con ProblemDetail y no llama al servicio")
    void createWithoutWritePermissionReturns403() throws Exception {
        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY)
                        .with(usuario("FINANCE_READ")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("No tiene permiso para realizar esta acción."));

        verifyNoInteractions(transactionService);
    }

    @Test
    @DisplayName("CA-10: POST con campos inválidos responde 400 con errors por campo y no llama al servicio")
    void createWithInvalidFieldsReturns400() throws Exception {
        String body = """
                {"amount": -1, "date": "2026-10-05"}
                """;

        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.financialAccountId").value("La cuenta es obligatoria."))
                .andExpect(jsonPath("$.errors.amount").value("El monto debe ser mayor que cero."));

        verifyNoInteractions(transactionService);
    }

    @Test
    @DisplayName("CA-10: POST que el servicio rechaza por regla de negocio responde 400 con el mensaje")
    void createRejectedByServiceReturns400() throws Exception {
        when(transactionService.create(eq(USER_ID), any(Transaction.class), eq(10L), eq(20L)))
                .thenThrow(new ValidationException("La fecha del movimiento no puede ser posterior a hoy."));

        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("La fecha del movimiento no puede ser posterior a hoy."));
    }

    @Test
    @DisplayName("CA-17: PUT válido responde 200 con el movimiento actualizado")
    void updateReturns200() throws Exception {
        when(transactionService.update(eq(USER_ID), eq(7L), any(Transaction.class), eq(10L), eq(20L)))
                .thenReturn(buildTransactionWithId(7L));

        mockMvc.perform(put(BASE + "/7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7));
    }

    @Test
    @DisplayName("CA-18: DELETE responde 204 sin cuerpo y pasa el id del usuario al servicio")
    void deleteReturns204() throws Exception {
        mockMvc.perform(delete(BASE + "/7").with(usuario("FINANCE_WRITE")))
                .andExpect(status().isNoContent());

        verify(transactionService).delete(USER_ID, 7L);
    }

    @Test
    @DisplayName("CA-14: DELETE sin FINANCE_WRITE responde 403 y no llama al servicio")
    void deleteWithoutWritePermissionReturns403() throws Exception {
        mockMvc.perform(delete(BASE + "/7").with(usuario("FINANCE_READ")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(transactionService);
    }

    @Test
    @DisplayName("CA-14: PUT sin FINANCE_WRITE responde 403 y no llama al servicio")
    void updateWithoutWritePermissionReturns403() throws Exception {
        mockMvc.perform(put(BASE + "/7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY)
                        .with(usuario("FINANCE_READ")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(transactionService);
    }

    @Test
    @DisplayName("CA-09: POST con monto cero responde 400 con errors.amount y no llama al servicio")
    void createWithZeroAmountReturns400() throws Exception {
        String body = VALID_BODY.replace("30000.50", "0");

        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").value("El monto debe ser mayor que cero."));

        verifyNoInteractions(transactionService);
    }

    @Test
    @DisplayName("CA-09: POST con tres decimales responde 400 con errors.amount y no llama al servicio")
    void createWithThreeDecimalsReturns400() throws Exception {
        String body = VALID_BODY.replace("30000.50", "30000.505");

        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount")
                        .value("El monto admite máximo 12 enteros y 2 decimales."));

        verifyNoInteractions(transactionService);
    }

    @Test
    @DisplayName("CA-19: PUT con monto cero responde 400 y no llama al servicio")
    void updateWithZeroAmountReturns400() throws Exception {
        String body = VALID_BODY.replace("30000.50", "0");

        mockMvc.perform(put(BASE + "/7")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").value("El monto debe ser mayor que cero."));

        verifyNoInteractions(transactionService);
    }

    @Test
    @DisplayName("CA-06 / RN-01: DELETE de un movimiento ajeno o inexistente responde 404")
    void deleteForeignOrMissingReturns404() throws Exception {
        org.mockito.Mockito.doThrow(new EntityNotFoundException("Movimiento con ID 7 no encontrado."))
                .when(transactionService).delete(USER_ID, 7L);

        mockMvc.perform(delete(BASE + "/7").with(usuario("FINANCE_WRITE")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Recurso no encontrado."));
    }

    private RequestPostProcessor usuario(String... permisos) {
        Set<Permission> permissions = java.util.Arrays.stream(permisos)
                .map(nombre -> Permission.builder().name(nombre).build())
                .collect(java.util.stream.Collectors.toSet());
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

    private Transaction buildTransaction() {
        return buildTransactionWithId(7L);
    }

    private Transaction buildTransactionWithId(Long id) {
        return Transaction.builder()
                .id(id)
                .financialAccount(FinancialAccount.builder().id(10L).name("Cuenta principal").build())
                .category(Category.builder().id(20L).name("Alimentación").type('G').build())
                .amount(new BigDecimal("30000.50"))
                .date(DATE)
                .description("Almuerzo")
                .build();
    }
}
