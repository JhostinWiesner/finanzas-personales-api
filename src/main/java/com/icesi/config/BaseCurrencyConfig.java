package com.icesi.config;

import com.icesi.security.BaseCurrencyInterceptor;
import com.icesi.security.RequiresBaseCurrency;
import org.springframework.aop.Advisor;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Role;
import org.springframework.security.authorization.method.AuthorizationInterceptorsOrder;

/** Aplica el bloqueo por moneda pendiente a las clases con {@link RequiresBaseCurrency}. */
@Configuration
public class BaseCurrencyConfig {

    /** Infraestructura, como los interceptores de método de Spring Security: así lo recoge su creador de proxies. */
    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    static Advisor baseCurrencyAdvisor() {
        DefaultPointcutAdvisor advisor = new DefaultPointcutAdvisor(
                new AnnotationMatchingPointcut(RequiresBaseCurrency.class, true), new BaseCurrencyInterceptor());
        // Justo después de @PreAuthorize: 401 y 403 responden antes que este 409.
        advisor.setOrder(AuthorizationInterceptorsOrder.PRE_AUTHORIZE.getOrder() + 1);
        return advisor;
    }
}
