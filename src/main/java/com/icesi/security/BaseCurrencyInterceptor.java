package com.icesi.security;

import com.icesi.exception.ConflictException;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Rechaza la llamada con 409 si la cuenta autenticada no tiene moneda base. No mira roles: corre después de
 * {@code @PreAuthorize} y toda operación anotada exige un permiso financiero, así que quien llega aquí ya puede
 * usar las finanzas.
 */
public class BaseCurrencyInterceptor implements MethodInterceptor {

    public static final String MESSAGE = "Debes elegir tu moneda base antes de usar las funciones financieras.";

    @Override
    public Object invoke(MethodInvocation invocation) throws Throwable {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof SecurityUser user
                && user.getCurrencyCode() == null) {
            throw new ConflictException(MESSAGE);
        }
        return invocation.proceed();
    }
}
