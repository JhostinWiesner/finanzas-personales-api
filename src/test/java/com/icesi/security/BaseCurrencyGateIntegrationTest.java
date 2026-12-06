package com.icesi.security;

import com.icesi.model.AccessAccount;
import com.icesi.model.Role;
import com.icesi.repository.IAccessAccountRepository;
import com.icesi.repository.IFinancialAccountRepository;
import com.icesi.repository.IFinancialAccountTypeRepository;
import com.icesi.repository.IPermissionRepository;
import com.icesi.repository.IRoleRepository;
import com.icesi.service.IAccessAccountService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@DisplayName("Bloqueo de las finanzas mientras la cuenta no tiene moneda base")
class BaseCurrencyGateIntegrationTest {

    private static final String PASSWORD = "Clave12345";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private IAccessAccountService accountService;
    @Autowired
    private IAccessAccountRepository accountRepository;
    @Autowired
    private IRoleRepository roleRepository;
    @Autowired
    private IPermissionRepository permissionRepository;
    @Autowired
    private IFinancialAccountRepository financialAccountRepository;
    @Autowired
    private IFinancialAccountTypeRepository accountTypeRepository;
    @Autowired
    private IJwtService jwtService;

    /** Cuenta creada como ADMIN, sin moneda, a la que luego se le asigna otro rol. */
    private AccessAccount accountWithRole(String roleName) {
        String email = "gate." + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
        AccessAccount admin = accountService.createAdminAccount(
                AccessAccount.builder().email(email).fullName("Sin Moneda").build(), PASSWORD);
        return accountService.assignRole(admin.getId(), roleName);
    }

    private String token(AccessAccount account) {
        return jwtService.generateToken(new SecurityUser(account));
    }

    private static MockHttpServletRequestBuilder authed(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private MockHttpServletRequestBuilder chooseCurrency(String token) {
        return authed(put("/rest/me/settings"), token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"currencyCode\":\"COP\"}");
    }

    private String newAccountBody() {
        Long typeId = accountTypeRepository.findAll().get(0).getId();
        return "{\"accountTypeId\":" + typeId + ",\"name\":\"Cuenta nueva\",\"initialBalance\":1000.00}";
    }

    @ParameterizedTest
    @ValueSource(strings = {"/rest/accounts", "/rest/accounts/balance", "/rest/transactions",
            "/rest/recurring-transactions", "/rest/budgets", "/rest/debts", "/rest/debts/1/payments",
            "/rest/savings-plans", "/rest/savings-plans/invitations", "/rest/savings-plans/1/participants",
            "/rest/savings-plans/1/contributions", "/rest/reports/monthly-summary"})
    @DisplayName("CA-27 / RN-11: un USER sin moneda recibe 409 en cada módulo financiero")
    void financeIsBlocked(String path) throws Exception {
        mockMvc.perform(authed(get(path), token(accountWithRole("USER"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(BaseCurrencyInterceptor.MESSAGE));
    }

    @Test
    @DisplayName("CA-27: una escritura bloqueada no guarda nada")
    void blockedWriteChangesNothing() throws Exception {
        long before = financialAccountRepository.count();

        mockMvc.perform(authed(post("/rest/accounts"), token(accountWithRole("USER")))
                        .contentType(MediaType.APPLICATION_JSON).content(newAccountBody()))
                .andExpect(status().isConflict());

        assertEquals(before, financialAccountRepository.count());
    }

    @Test
    @DisplayName("RN-11: sin token responde 401 y sin permiso 403, antes de mirar la moneda")
    void authenticationAndPermissionsGoFirst() throws Exception {
        String admin = token(accountRepository.findByEmail("admin.sistema@icesi.edu.co").orElseThrow());

        mockMvc.perform(get("/rest/accounts")).andExpect(status().isUnauthorized());
        mockMvc.perform(authed(get("/rest/accounts"), admin)).andExpect(status().isForbidden());
        mockMvc.perform(authed(get("/rest/savings-plans"), admin)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("CA-28: sin moneda siguen disponibles el perfil, las categorías, los tipos de cuenta y lo público")
    void restOfTheApiIsAvailable() throws Exception {
        String token = token(accountWithRole("USER"));

        for (String path : new String[]{"/rest/me", "/rest/categories", "/rest/account-types",
                "/rest/public/currencies"}) {
            mockMvc.perform(authed(get(path), token)).andExpect(status().isOk());
        }
    }

    @Test
    @DisplayName("CA-29: tras elegir la moneda, el mismo token accede a las finanzas")
    void choosingTheCurrencyUnblocks() throws Exception {
        String token = token(accountWithRole("USER"));
        mockMvc.perform(authed(get("/rest/accounts"), token)).andExpect(status().isConflict());

        mockMvc.perform(chooseCurrency(token)).andExpect(status().isOk());

        mockMvc.perform(authed(get("/rest/accounts"), token)).andExpect(status().isOk());
        mockMvc.perform(authed(post("/rest/accounts"), token)
                        .contentType(MediaType.APPLICATION_JSON).content(newAccountBody()))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("CA-36: un rol propio con permisos financieros se bloquea sin moneda, la elige y pasa")
    void customFinanceRole() throws Exception {
        Role custom = roleRepository.save(Role.builder()
                .name("CONTADOR_" + UUID.randomUUID().toString().substring(0, 6))
                .permissions(new HashSet<>(Set.of(permissionRepository.findByName("FINANCE_READ").orElseThrow())))
                .build());
        String token = token(accountWithRole(custom.getName()));

        mockMvc.perform(authed(get("/rest/accounts"), token)).andExpect(status().isConflict());
        mockMvc.perform(chooseCurrency(token)).andExpect(status().isOk());
        mockMvc.perform(authed(get("/rest/accounts"), token)).andExpect(status().isOk());
    }
}
