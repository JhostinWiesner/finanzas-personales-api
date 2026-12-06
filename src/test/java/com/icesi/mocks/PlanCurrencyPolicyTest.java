package com.icesi.mocks;

import com.icesi.exception.ConflictException;
import com.icesi.model.AccessAccount;
import com.icesi.security.TestAccounts;
import com.icesi.service.PlanCurrencyPolicy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("PlanCurrencyPolicy: compatibilidad de monedas en planes compartidos")
class PlanCurrencyPolicyTest {

    private final PlanCurrencyPolicy policy = new PlanCurrencyPolicy();

    private static AccessAccount account(String currency) {
        AccessAccount account = AccessAccount.builder().id(1L).build();
        return currency == null ? account : TestAccounts.withCurrency(account, currency);
    }

    @Test
    @DisplayName("CA-32: la misma moneda es compatible")
    void sameCurrency() {
        assertDoesNotThrow(() -> policy.requireCompatible(account("COP"), account("COP")));
    }

    @Test
    @DisplayName("CA-33 / RN-12: una moneda distinta responde conflicto")
    void differentCurrency() {
        ConflictException ex = assertThrows(ConflictException.class,
                () -> policy.requireCompatible(account("COP"), account("USD")));
        assertEquals("Solo puedes invitar a personas con la misma moneda base del plan.", ex.getMessage());
    }

    @Test
    @DisplayName("CA-34: una persona invitada sin moneda responde conflicto")
    void inviteeWithoutCurrency() {
        ConflictException ex = assertThrows(ConflictException.class,
                () -> policy.requireCompatible(account("COP"), account(null)));
        assertEquals("La persona invitada todavía no ha elegido su moneda base.", ex.getMessage());
    }

    @Test
    @DisplayName("RN-12: un propietario sin moneda no puede invitar")
    void ownerWithoutCurrency() {
        assertThrows(ConflictException.class, () -> policy.requireCompatible(account(null), account("COP")));
    }
}
