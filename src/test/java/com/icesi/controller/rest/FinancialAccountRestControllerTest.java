package com.icesi.controller.rest;

import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.FinancialAccount;
import com.icesi.model.FinancialAccountType;
import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.security.SecurityUser;
import com.icesi.service.IBalanceService;
import com.icesi.service.IFinancialAccountService;
import com.icesi.service.result.AccountBalance;
import com.icesi.service.result.ConsolidatedBalance;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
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
@DisplayName("Tests para FinancialAccountRestController")
class FinancialAccountRestControllerTest {

    private static final Long USER_ID = 2L;
    private static final String BASE = "/rest/accounts";
    private static final String CREATE_BODY = "{\"accountTypeId\": 3, \"name\": \"Nequi\", \"initialBalance\": 500.00}";
    private static final String UPDATE_BODY = "{\"accountTypeId\": 3, \"name\": \"Nequi\", \"status\": \"R\"}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private IFinancialAccountService service;
    @MockitoBean
    private IBalanceService balanceService;

    private FinancialAccount account(Long id, char status) {
        return FinancialAccount.builder().id(id).name("Nequi").initialBalance(new BigDecimal("500.00"))
                .status(status).financialAccountType(FinancialAccountType.builder().id(3L).name("Billetera Digital").build())
                .build();
    }

    @Test
    @DisplayName("CA-18: GET sin token responde 401")
    void withoutTokenReturns401() throws Exception {
        mockMvc.perform(get(BASE)).andExpect(status().isUnauthorized());

        verifyNoInteractions(service, balanceService);
    }

    @Test
    @DisplayName("CA-14 / RN-01: GET lista las cuentas del usuario autenticado con el tipo aplanado")
    void listReturns200() throws Exception {
        when(service.findAll(USER_ID, null)).thenReturn(List.of(account(11L, 'A')));

        mockMvc.perform(get(BASE).with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Nequi"))
                .andExpect(jsonPath("$[0].status").value("A"))
                .andExpect(jsonPath("$[0].accountTypeId").value(3))
                .andExpect(jsonPath("$[0].accountTypeName").value("Billetera Digital"));
    }

    @Test
    @DisplayName("CA-15: GET con status=R pasa el filtro al servicio; status=X responde 400")
    void listFilterByStatus() throws Exception {
        when(service.findAll(USER_ID, 'R')).thenReturn(List.of(account(12L, 'R')));
        when(service.findAll(USER_ID, 'X')).thenThrow(new ValidationException("El estado debe ser 'A' o 'R'."));

        mockMvc.perform(get(BASE).param("status", "R").with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("R"));
        mockMvc.perform(get(BASE).param("status", "X").with(usuario("FINANCE_READ")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("CA-19: GET sin FINANCE_READ responde 403")
    void listWithoutReadReturns403() throws Exception {
        mockMvc.perform(get(BASE).with(usuario("FINANCE_WRITE"))).andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("CA-16: GET por id devuelve la cuenta propia")
    void findByIdReturns200() throws Exception {
        when(service.findById(USER_ID, 11L)).thenReturn(account(11L, 'A'));

        mockMvc.perform(get(BASE + "/11").with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(11));
    }

    @Test
    @DisplayName("CA-17 / CA-29 / RN-01: GET, PUT y DELETE de una cuenta ajena responden 404")
    void foreignAccountReturns404() throws Exception {
        when(service.findById(USER_ID, 3L)).thenThrow(new EntityNotFoundException("Cuenta con ID 3 no encontrada."));
        when(service.update(eq(USER_ID), eq(3L), any(FinancialAccount.class), eq(3L)))
                .thenThrow(new EntityNotFoundException("Cuenta con ID 3 no encontrada."));
        doThrow(new EntityNotFoundException("Cuenta con ID 3 no encontrada.")).when(service).delete(USER_ID, 3L);
        RequestPostProcessor writer = usuario("FINANCE_READ", "FINANCE_WRITE");

        mockMvc.perform(get(BASE + "/3").with(writer)).andExpect(status().isNotFound());
        mockMvc.perform(put(BASE + "/3").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY).with(writer))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete(BASE + "/3").with(writer)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA-20: POST válido responde 201 con Location y pasa el tipo al servicio")
    void createReturns201() throws Exception {
        when(service.create(eq(USER_ID), any(FinancialAccount.class), eq(3L))).thenReturn(account(11L, 'A'));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/rest/accounts/11")))
                .andExpect(jsonPath("$.status").value("A"));
    }

    @Test
    @DisplayName("CA-22: POST con saldo inicial negativo, con 3 decimales o ausente responde 400 con errors.initialBalance")
    void createWithInvalidInitialBalanceReturns400() throws Exception {
        RequestPostProcessor writer = usuario("FINANCE_WRITE");

        for (String balance : new String[]{"-1", "10.123"}) {
            mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"accountTypeId\": 3, \"name\": \"X\", \"initialBalance\": " + balance + "}")
                            .with(writer))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors.initialBalance").exists());
        }
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountTypeId\": 3, \"name\": \"X\"}").with(writer))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.initialBalance").value("El saldo inicial es obligatorio."));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("CA-24: POST con nombre en blanco responde 400 con errors.name")
    void createWithBlankNameReturns400() throws Exception {
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountTypeId\": 3, \"name\": \" \", \"initialBalance\": 0}")
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").value("El nombre es obligatorio."));
    }

    @Test
    @DisplayName("CA-23: POST con tipo inexistente responde 404")
    void createUnknownTypeReturns404() throws Exception {
        when(service.create(eq(USER_ID), any(FinancialAccount.class), eq(3L)))
                .thenThrow(new EntityNotFoundException("Tipo de cuenta con ID 3 no encontrado."));

        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA-21: POST sin FINANCE_WRITE responde 403")
    void createWithoutWriteReturns403() throws Exception {
        mockMvc.perform(post(BASE).contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY)
                        .with(usuario("FINANCE_READ")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("CA-25: PUT válido responde 200 con el estado nuevo")
    void updateReturns200() throws Exception {
        when(service.update(eq(USER_ID), eq(11L), any(FinancialAccount.class), eq(3L)))
                .thenReturn(account(11L, 'R'));

        mockMvc.perform(put(BASE + "/11").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("R"));
    }

    @Test
    @DisplayName("CA-26 / CA-62 / RN-06: un initialBalance extra en el PUT se ignora (no llega a la entidad)")
    void updateIgnoresInitialBalance() throws Exception {
        when(service.update(eq(USER_ID), eq(11L), any(FinancialAccount.class), eq(3L)))
                .thenReturn(account(11L, 'A'));

        mockMvc.perform(put(BASE + "/11").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountTypeId\": 3, \"name\": \"Nequi\", \"status\": \"A\", \"initialBalance\": 999999}")
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.initialBalance").value(500.00));

        org.mockito.ArgumentCaptor<FinancialAccount> captor = org.mockito.ArgumentCaptor.forClass(FinancialAccount.class);
        verify(service).update(eq(USER_ID), eq(11L), captor.capture(), eq(3L));
        org.junit.jupiter.api.Assertions.assertNull(captor.getValue().getInitialBalance());
    }

    @Test
    @DisplayName("CA-27: PUT con estado fuera de A|R responde 400 con errors.status")
    void updateWithInvalidStatusReturns400() throws Exception {
        mockMvc.perform(put(BASE + "/11").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountTypeId\": 3, \"name\": \"Nequi\", \"status\": \"X\"}")
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.status").value("El estado debe ser A o R."));

        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("CA-28: PUT con tipo inexistente responde 404")
    void updateUnknownTypeReturns404() throws Exception {
        when(service.update(eq(USER_ID), eq(11L), any(FinancialAccount.class), eq(3L)))
                .thenThrow(new EntityNotFoundException("Tipo de cuenta con ID 3 no encontrado."));

        mockMvc.perform(put(BASE + "/11").contentType(MediaType.APPLICATION_JSON).content(UPDATE_BODY)
                        .with(usuario("FINANCE_WRITE")))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("CA-30: DELETE sin historial responde 204")
    void deleteReturns204() throws Exception {
        mockMvc.perform(delete(BASE + "/11").with(usuario("FINANCE_WRITE")))
                .andExpect(status().isNoContent());

        verify(service).delete(USER_ID, 11L);
    }

    @Test
    @DisplayName("CA-61 / RN-22: DELETE con historial responde 409")
    void deleteWithHistoryReturns409() throws Exception {
        doThrow(new ConflictException("No se puede eliminar una cuenta con movimientos, recurrentes o aportes. Archívela en su lugar."))
                .when(service).delete(USER_ID, 11L);

        mockMvc.perform(delete(BASE + "/11").with(usuario("FINANCE_WRITE")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        "No se puede eliminar una cuenta con movimientos, recurrentes o aportes. Archívela en su lugar."));
    }

    @Test
    @DisplayName("CA-32: GET balance devuelve los cinco campos del saldo")
    void balanceReturnsFiveFields() throws Exception {
        when(balanceService.getBalance(USER_ID, 11L)).thenReturn(new AccountBalance(11L,
                new BigDecimal("100000.00"), new BigDecimal("50000.00"), new BigDecimal("20000.00"),
                new BigDecimal("130000.00")));

        mockMvc.perform(get(BASE + "/11/balance").with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountId").value(11))
                .andExpect(jsonPath("$.initialBalance").value(100000.00))
                .andExpect(jsonPath("$.transactionsNet").value(50000.00))
                .andExpect(jsonPath("$.activeContributions").value(20000.00))
                .andExpect(jsonPath("$.currentBalance").value(130000.00));
    }

    @Test
    @DisplayName("CA-39 / RN-01: GET balance de una cuenta ajena responde 404; sin FINANCE_READ, 403")
    void balanceForeignAndForbidden() throws Exception {
        when(balanceService.getBalance(USER_ID, 3L)).thenThrow(new EntityNotFoundException("Cuenta con ID 3 no encontrada."));

        mockMvc.perform(get(BASE + "/3/balance").with(usuario("FINANCE_READ"))).andExpect(status().isNotFound());
        mockMvc.perform(get(BASE + "/11/balance").with(usuario("FINANCE_WRITE"))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("CA-01 / CA-06: GET /balance devuelve el total y el detalle, sin tratarlo como un id")
    void consolidatedBalanceReturns200() throws Exception {
        when(balanceService.getConsolidatedBalance(USER_ID)).thenReturn(new ConsolidatedBalance(
                new BigDecimal("380000.00"), List.of(
                new AccountBalance(11L, new BigDecimal("100000.00"), new BigDecimal("50000.00"),
                        new BigDecimal("20000.00"), new BigDecimal("130000.00")),
                new AccountBalance(12L, new BigDecimal("250000.00"), new BigDecimal("0.00"),
                        new BigDecimal("0.00"), new BigDecimal("250000.00")))));

        mockMvc.perform(get(BASE + "/balance").with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalBalance").value(380000.00))
                .andExpect(jsonPath("$.accounts.length()").value(2))
                .andExpect(jsonPath("$.accounts[0].accountId").value(11))
                .andExpect(jsonPath("$.accounts[0].initialBalance").value(100000.00))
                .andExpect(jsonPath("$.accounts[0].transactionsNet").value(50000.00))
                .andExpect(jsonPath("$.accounts[0].activeContributions").value(20000.00))
                .andExpect(jsonPath("$.accounts[0].currentBalance").value(130000.00))
                .andExpect(jsonPath("$.accounts[1].accountId").value(12));

        verify(balanceService, never()).getBalance(any(), any());
        verifyNoInteractions(service);
    }

    @Test
    @DisplayName("CA-03: GET /balance sin cuentas activas responde 200 con total 0 y lista vacía")
    void consolidatedBalanceWithoutAccounts() throws Exception {
        when(balanceService.getConsolidatedBalance(USER_ID))
                .thenReturn(new ConsolidatedBalance(new BigDecimal("0.00"), List.of()));

        mockMvc.perform(get(BASE + "/balance").with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalBalance").value(0.00))
                .andExpect(jsonPath("$.accounts").isEmpty());
    }

    @Test
    @DisplayName("CA-06: la ruta /{id} sigue atendiendo ids numéricos junto a /balance")
    void findByIdStillWorksNextToBalance() throws Exception {
        when(service.findById(USER_ID, 11L)).thenReturn(account(11L, 'A'));

        mockMvc.perform(get(BASE + "/11").with(usuario("FINANCE_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(11));

        verify(balanceService, never()).getConsolidatedBalance(any());
    }

    @Test
    @DisplayName("CA-07: GET /balance sin token responde 401")
    void consolidatedBalanceWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get(BASE + "/balance")).andExpect(status().isUnauthorized());

        verifyNoInteractions(balanceService);
    }

    @Test
    @DisplayName("CA-08: GET /balance sin FINANCE_READ responde 403")
    void consolidatedBalanceWithoutReadReturns403() throws Exception {
        mockMvc.perform(get(BASE + "/balance").with(usuario("FINANCE_WRITE"))).andExpect(status().isForbidden());

        verifyNoInteractions(balanceService);
    }

    private RequestPostProcessor usuario(String... permisos) {
        // Permission compara por id: cada permiso lleva uno distinto para que el Set no los colapse.
        Set<Permission> permissions = new HashSet<>();
        for (int i = 0; i < permisos.length; i++) {
            permissions.add(Permission.builder().id((long) i + 1).name(permisos[i]).build());
        }
        Role role = Role.builder().name("USER").permissions(permissions).build();
        AccessAccount account = AccessAccount.builder()
                .id(USER_ID).email("ana@icesi.edu.co").passwordHash("hash").fullName("Ana Prueba")
                .status('A').roles(Set.of(role)).build();
        return user(new SecurityUser(account));
    }
}
