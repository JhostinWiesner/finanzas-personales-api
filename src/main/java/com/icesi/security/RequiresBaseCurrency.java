package com.icesi.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Operaciones financieras: exigen que la cuenta haya elegido su moneda base (RN-11). Se comprueba después de
 * {@code @PreAuthorize}, así que la autenticación y los permisos responden primero.
 */
@Documented
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiresBaseCurrency {
}
