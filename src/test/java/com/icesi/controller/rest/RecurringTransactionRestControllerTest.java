package com.icesi.controller.rest;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Category;
import com.icesi.model.FinancialAccount;
import com.icesi.model.Permission;
import com.icesi.model.RecurringTransaction;
import com.icesi.model.Role;
import com.icesi.model.Transaction;
import com.icesi.security.SecurityUser;
import com.icesi.service.IRecurringTransactionService;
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
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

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
@DisplayName("Tests para RecurringTransactionRestController")
class RecurringTransactionRestControllerTest {

    private static final Long USER_ID = 2L;
    private static final Long RECURRING_ID = 40L;
    private static final String BASE = "/rest/recurring-transactions";
    private static final LocalDate CUTOFF = LocalDate.of(2026, 10, 1);
    private static final LocalDate NEXT = LocalDate.of(2026, 11, 1);
    private static final String VALID_BODY = """
            {"financialAccountId": 10, "categoryId": 20, "name": "Membresía gimnasio",
             "description": "Plantilla", "amount": 99000.00, "frequency": "M",
             "cutoffDate": "2026-10-01", "nextDate": "2026-11-01"}
            """;
    private static final String VALID_UPDATE_BODY = """
            {"financialAccountId": 10, "categoryId": 20, "name": "Membresía gimnasio",
             "description": "Plantilla", "amount": 99000.00, "frequency": "M",
             "cutoffDate": "2026-10-01", "nextDate": "2026-11-01", "status": "A"}
            """;
    private static final String VALID_CONFIRM_BODY = """
            {"amount": 99000.00, "date": "2026-11-01", "occurrence": "2026-11-01",
             "description": "Pago de noviembre"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IRecurringTransactionService recurringService;

    @Test
    @DisplayName("CA-20: GET sin token responde 401")
    void listWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get(BASE))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(recurringService);
    }

    @Test
    @DisplayName("CA-20 / RN-01: GET lista los recurrentes del usuario autenticado con cuenta y categoría aplanadas")
    void listReturnsOwnRecurrings() throws Exception {
        when(recurringService.findAll(USER_ID, null)).thenReturn(List.of(buildRecurring()));

        mockMvc.perform(get(BASE).with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].financialAccountName").value("Cuenta principal"))
                .andExpect(jsonPath("$[0].categoryName").value("Gimnasio"))
                .andExpect(jsonPath("$[0].status").value("A"));

        verify(recurringService).findAll(USER_ID, null);
    }

    @Test
    @DisplayName("CA-16: GET con status pasa el estado al servicio y responde 200")
    void listFiltersByStatus() throws Exception {
        when(recurringService.findAll(USER_ID, 'A')).thenReturn(List.of(buildRecurring()));

        mockMvc.perform(get(BASE).param("status", "A").with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("A"));

        verify(recurringService).findAll(USER_ID, 'A');
    }

    @Test
    @DisplayName("CA-18: GET con un status que no es un carácter responde 400")
    void listWithMalformedStatusReturns400() throws Exception {
        mockMvc.perform(get(BASE).param("status", "AB").with(usuario("FINANCE_READ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El valor del parámetro 'status' no es válido."));

        verifyNoInteractions(recurringService);
    }

    @Test
    @DisplayName("CA-18: GET cuando el servicio rechaza el estado responde 400 con detail")
    void listWithInvalidStatusReturns400() throws Exception {
        when(recurringService.findAll(USER_ID, 'X'))
                .thenThrow(new ValidationException("El estado debe ser A, S o B."));

        mockMvc.perform(get(BASE).param("status", "X").with(usuario("FINANCE_READ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("El estado debe ser A, S o B."));
    }

    @Test
    @DisplayName("CA-21: GET por id responde 200")
    void findByIdReturns200() throws Exception {
        when(recurringService.findById(USER_ID, RECURRING_ID)).thenReturn(buildRecurring());

        mockMvc.perform(get(BASE + "/40").with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(40));
    }

    @Test
    @DisplayName("CA-22 / RN-01: GET de un recurrente ajeno o inexistente responde 404")
    void findByIdForeignOrMissingReturns404() throws Exception {
        when(recurringService.findById(USER_ID, RECURRING_ID))
                .thenThrow(new EntityNotFoundException("Movimiento recurrente con ID 40 no encontrado."));

        mockMvc.perform(get(BASE + "/40").with(usuario("FINANCE_READ")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Recurso no encontrado."));
    }

    @Test
    @DisplayName("CA-23: GET sin FINANCE_READ responde 403 y no llama al servicio")
    void listWithoutReadPermissionReturns403() throws Exception {
        mockMvc.perform(get(BASE).with(usuario("FINANCE_WRITE_SIN_LECTURA")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("No tiene permiso para realizar esta acción."));

        verifyNoInteractions(recurringService);
    }

    @Test
    @DisplayName("CA-24: POST válido responde 201 con Location del recurrente creado")
    void createReturns201WithLocation() throws Exception {
        when(recurringService.create(eq(USER_ID), any(RecurringTransaction.class), eq(10L), eq(20L)))
                .thenReturn(buildRecurring());

        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/rest/recurring-transactions/40")))
                .andExpect(jsonPath("$.status").value("A"));
    }

    @Test
    @DisplayName("CA-32: POST sin FINANCE_WRITE responde 403 y no llama al servicio")
    void createWithoutWritePermissionReturns403() throws Exception {
        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY)
                        .with(usuario("FINANCE_READ")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(recurringService);
    }

    @Test
    @DisplayName("CA-26: POST con frecuencia inválida responde 400 con errors por campo")
    void createWithInvalidFrequencyReturns400() throws Exception {
        String body = VALID_BODY.replace("\"M\"", "\"X\"");

        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.frequency").value("La frecuencia debe ser S, Q, M, T, SM o A."));

        verifyNoInteractions(recurringService);
    }

    @Test
    @DisplayName("CA-26: PUT con estado inválido responde 400 con errors por campo")
    void updateWithInvalidStatusReturns400() throws Exception {
        String body = VALID_UPDATE_BODY.replace("\"A\"}", "\"Z\"}");

        mockMvc.perform(put(BASE + "/40")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.status").value("El estado debe ser A, S o B."));

        verifyNoInteractions(recurringService);
    }

    @Test
    @DisplayName("CA-26: PUT válido responde 200")
    void updateReturns200() throws Exception {
        when(recurringService.update(eq(USER_ID), eq(RECURRING_ID), any(RecurringTransaction.class),
                eq(10L), eq(20L))).thenReturn(buildRecurring());

        mockMvc.perform(put(BASE + "/40")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_UPDATE_BODY)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(40));
    }

    @Test
    @DisplayName("CA-29: DELETE sin movimientos responde 204 y pasa el id del usuario")
    void deleteReturns204() throws Exception {
        mockMvc.perform(delete(BASE + "/40").with(usuario("FINANCE_WRITE")))
                .andExpect(status().isNoContent());

        verify(recurringService).delete(USER_ID, RECURRING_ID);
    }

    @Test
    @DisplayName("CA-30 / RN-11: DELETE con movimientos asociados responde 409")
    void deleteWithTransactionsReturns409() throws Exception {
        org.mockito.Mockito.doThrow(new ConflictException(
                        "El movimiento recurrente tiene movimientos asociados y no se puede eliminar."))
                .when(recurringService).delete(USER_ID, RECURRING_ID);

        mockMvc.perform(delete(BASE + "/40").with(usuario("FINANCE_WRITE")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        "El movimiento recurrente tiene movimientos asociados y no se puede eliminar."));
    }

    @Test
    @DisplayName("CA-33: POST confirm válido responde 201 con Location del movimiento creado")
    void confirmReturns201WithTransactionLocation() throws Exception {
        when(recurringService.confirm(eq(USER_ID), eq(RECURRING_ID), any(Transaction.class),
                eq(NEXT))).thenReturn(buildTransaction(3L));

        mockMvc.perform(post(BASE + "/40/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_CONFIRM_BODY)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/rest/transactions/3")))
                .andExpect(jsonPath("$.id").value(3))
                .andExpect(jsonPath("$.recurringTransactionId").doesNotExist());
    }

    @Test
    @DisplayName("CA-39: POST confirm sin FINANCE_WRITE responde 403 y no llama al servicio")
    void confirmWithoutWritePermissionReturns403() throws Exception {
        mockMvc.perform(post(BASE + "/40/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_CONFIRM_BODY)
                        .with(usuario("FINANCE_READ")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(recurringService);
    }

    @Test
    @DisplayName("CA-43: confirm sin monto ni ocurrencia responde 400 con errors por campo")
    void confirmWithoutAmountOrOccurrenceReturns400() throws Exception {
        String body = """
                {"date": "2026-11-01", "description": "Pago de noviembre"}
                """;

        mockMvc.perform(post(BASE + "/40/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").value("El monto es obligatorio."))
                .andExpect(jsonPath("$.errors.occurrence").value("La ocurrencia es obligatoria."));

        verifyNoInteractions(recurringService);
    }

    @Test
    @DisplayName("CA-44: confirm de un recurrente suspendido responde 400 con el mensaje del servicio")
    void confirmSuspendedReturns400() throws Exception {
        when(recurringService.confirm(eq(USER_ID), eq(RECURRING_ID), any(Transaction.class), eq(NEXT)))
                .thenThrow(new ValidationException("Solo se puede confirmar un movimiento recurrente activo."));

        mockMvc.perform(post(BASE + "/40/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_CONFIRM_BODY)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Solo se puede confirmar un movimiento recurrente activo."));
    }

    @Test
    @DisplayName("CA-53: confirm con ocurrencia distinta responde 409")
    void confirmWithDifferentOccurrenceReturns409() throws Exception {
        when(recurringService.confirm(eq(USER_ID), eq(RECURRING_ID), any(Transaction.class), eq(NEXT)))
                .thenThrow(new ConflictException("La ocurrencia indicada no coincide con la próxima fecha."));

        mockMvc.perform(post(BASE + "/40/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_CONFIRM_BODY)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("CA-38: confirm de un recurrente ajeno o inexistente responde 404")
    void confirmForeignReturns404() throws Exception {
        when(recurringService.confirm(eq(USER_ID), eq(RECURRING_ID), any(Transaction.class), eq(NEXT)))
                .thenThrow(new EntityNotFoundException("Movimiento recurrente con ID 40 no encontrado."));

        mockMvc.perform(post(BASE + "/40/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_CONFIRM_BODY)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA-32: PUT sin FINANCE_WRITE responde 403 y no llama al servicio")
    void updateWithoutWritePermissionReturns403() throws Exception {
        mockMvc.perform(put(BASE + "/40")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_UPDATE_BODY)
                        .with(usuario("FINANCE_READ")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(recurringService);
    }

    @Test
    @DisplayName("CA-29: DELETE sin FINANCE_WRITE responde 403 y no llama al servicio")
    void deleteWithoutWritePermissionReturns403() throws Exception {
        mockMvc.perform(delete(BASE + "/40").with(usuario("FINANCE_READ")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(recurringService);
    }

    @Test
    @DisplayName("CA-26: POST con monto no positivo responde 400 con errors.amount y no llama al servicio")
    void createWithNonPositiveAmountReturns400() throws Exception {
        String body = VALID_BODY.replace("99000.00", "0");

        mockMvc.perform(post(BASE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").value("El monto debe ser mayor que cero."));

        verifyNoInteractions(recurringService);
    }

    @Test
    @DisplayName("CA-26: PUT con monto no positivo responde 400 con errors.amount y no llama al servicio")
    void updateWithNonPositiveAmountReturns400() throws Exception {
        String body = VALID_UPDATE_BODY.replace("99000.00", "-1");

        mockMvc.perform(put(BASE + "/40")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").value("El monto debe ser mayor que cero."));

        verifyNoInteractions(recurringService);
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

    private RecurringTransaction buildRecurring() {
        return RecurringTransaction.builder()
                .id(RECURRING_ID)
                .financialAccount(FinancialAccount.builder().id(10L).name("Cuenta principal").build())
                .category(Category.builder().id(20L).name("Gimnasio").type('G').build())
                .name("Membresía gimnasio")
                .description("Plantilla")
                .amount(new BigDecimal("99000.00"))
                .frequency("M")
                .cutoffDate(CUTOFF)
                .nextDate(NEXT)
                .status('A')
                .build();
    }

    private Transaction buildTransaction(Long id) {
        return Transaction.builder()
                .id(id)
                .financialAccount(FinancialAccount.builder().id(10L).name("Cuenta principal").build())
                .category(Category.builder().id(20L).name("Gimnasio").type('G').build())
                .amount(new BigDecimal("99000.00"))
                .date(NEXT)
                .description("Pago de noviembre")
                .build();
    }
}
