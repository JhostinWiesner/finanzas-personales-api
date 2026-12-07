package com.icesi.config;

import com.icesi.service.IInitialAccountService;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Resuelve la cuenta inicial al terminar de crear los beans, es decir, antes de que el servidor web abra el puerto:
 * así nadie puede registrar ADMIN_EMAIL mientras arranca. Un {@code ApplicationRunner} correría demasiado tarde.
 */
@Component
public class InitialAccountInitializer implements SmartInitializingSingleton {

    private final IInitialAccountService initialAccountService;
    private final String email;
    private final String password;
    private final String fullName;
    private final String currencyCode;

    public InitialAccountInitializer(IInitialAccountService initialAccountService,
                                     @Value("${app.admin.email}") String email,
                                     @Value("${app.admin.password}") String password,
                                     @Value("${app.admin.name}") String fullName,
                                     @Value("${app.admin.currency}") String currencyCode) {
        this.initialAccountService = initialAccountService;
        this.email = email;
        this.password = password;
        this.fullName = fullName;
        this.currencyCode = currencyCode;
    }

    @Override
    public void afterSingletonsInstantiated() {
        initialAccountService.ensureInitialAccount(email, password, fullName, currencyCode);
    }
}
