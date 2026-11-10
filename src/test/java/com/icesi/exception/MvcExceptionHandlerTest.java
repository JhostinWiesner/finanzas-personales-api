package com.icesi.exception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("MvcExceptionHandler: errores del MVC con redirección y mensaje flash")
class MvcExceptionHandlerTest {

    private static final String CONTEXT = "/finanzas-personales";
    private static final String DEFAULT_REDIRECT = "redirect:/mvc/admin/users";

    private final MvcExceptionHandler handler = new MvcExceptionHandler();
    private MockHttpServletRequest request;
    private RedirectAttributesModelMap redirectAttributes;

    @BeforeEach
    void setUp() {
        request = new MockHttpServletRequest();
        request.setServerName("localhost");
        request.setContextPath(CONTEXT);
        request.setRequestURI(CONTEXT + "/mvc/admin/roles/5/delete");
        redirectAttributes = new RedirectAttributesModelMap();
    }

    private String redirectFor(String referer) {
        if (referer != null) {
            request.addHeader("Referer", referer);
        }
        return handler.handleValidation(new ValidationException("x"), request, redirectAttributes);
    }

    // ---------- mensajes flash ----------

    @Test
    @DisplayName("ValidationException deja su mensaje en errorMessage")
    void validationUsesExceptionMessage() {
        handler.handleValidation(new ValidationException("Dato inválido"), request, redirectAttributes);

        assertEquals("Dato inválido", redirectAttributes.getFlashAttributes().get("errorMessage"));
    }

    @Test
    @DisplayName("ConflictException deja su mensaje en errorMessage")
    void conflictUsesExceptionMessage() {
        handler.handleConflict(new ConflictException("Ya existe"), request, redirectAttributes);

        assertEquals("Ya existe", redirectAttributes.getFlashAttributes().get("errorMessage"));
    }

    @Test
    @DisplayName("EntityNotFoundException deja el texto fijo «Recurso no encontrado» y no su mensaje")
    void notFoundUsesFixedMessage() {
        handler.handleNotFound(new EntityNotFoundException("de otro usuario"), request, redirectAttributes);

        assertEquals("Recurso no encontrado", redirectAttributes.getFlashAttributes().get("errorMessage"));
    }

    @Test
    @DisplayName("DataIntegrityViolationException deja el texto fijo de información asociada")
    void dataIntegrityUsesFixedMessage() {
        handler.handleDataIntegrity(new DataIntegrityViolationException("fk interna"), request, redirectAttributes);

        assertEquals("No se puede completar la operación porque el registro tiene información asociada.",
                redirectAttributes.getFlashAttributes().get("errorMessage"));
    }

    @Test
    @DisplayName("Los cuatro handlers redirigen a la página por defecto cuando no hay Referer")
    void allHandlersRedirect() {
        assertEquals(DEFAULT_REDIRECT, handler.handleValidation(new ValidationException("a"), request, redirectAttributes));
        assertEquals(DEFAULT_REDIRECT, handler.handleConflict(new ConflictException("a"), request, redirectAttributes));
        assertEquals(DEFAULT_REDIRECT, handler.handleNotFound(new EntityNotFoundException("a"), request, redirectAttributes));
        assertEquals(DEFAULT_REDIRECT,
                handler.handleDataIntegrity(new DataIntegrityViolationException("a"), request, redirectAttributes));
    }

    // ---------- redirectToPreviousPage ----------

    @Test
    @DisplayName("Sin Referer redirige a /mvc/admin/users")
    void withoutReferer() {
        assertEquals(DEFAULT_REDIRECT, redirectFor(null));
    }

    @Test
    @DisplayName("Referer válido del mismo host redirige a la ruta local sin el context path")
    void validReferer() {
        assertEquals("redirect:/mvc/admin/roles", redirectFor("http://localhost" + CONTEXT + "/mvc/admin/roles"));
    }

    @Test
    @DisplayName("Referer de otro host redirige a la página por defecto")
    void otherHost() {
        assertEquals(DEFAULT_REDIRECT, redirectFor("http://evil.com" + CONTEXT + "/mvc/admin/roles"));
    }

    @Test
    @DisplayName("Referer sin host (ruta relativa) redirige a la página por defecto")
    void refererWithoutHost() {
        assertEquals(DEFAULT_REDIRECT, redirectFor(CONTEXT + "/mvc/admin/roles"));
    }

    @Test
    @DisplayName("Referer con URI opaca (sin ruta ni host, como mailto:) redirige a la página por defecto")
    void opaqueUriReferer() {
        assertEquals(DEFAULT_REDIRECT, redirectFor("mailto:alguien@icesi.edu.co"));
    }

    @Test
    @DisplayName("Referer fuera del context path redirige a la página por defecto")
    void outsideContextPath() {
        assertEquals(DEFAULT_REDIRECT, redirectFor("http://localhost/otra-app/mvc/admin/roles"));
    }

    @Test
    @DisplayName("Referer igual a la URL que falló redirige a la página por defecto (evita el bucle)")
    void sameAsFailedRequest() {
        assertEquals(DEFAULT_REDIRECT, redirectFor("http://localhost" + request.getRequestURI()));
    }

    @Test
    @DisplayName("Referer cuya ruta local empieza con «//» redirige a la página por defecto (evita open redirect)")
    void localPathStartsWithDoubleSlash() {
        assertEquals(DEFAULT_REDIRECT, redirectFor("http://localhost" + CONTEXT + "//evil.com/path"));
    }

    @Test
    @DisplayName("Referer mal formado (IllegalArgumentException) redirige a la página por defecto")
    void malformedReferer() {
        assertEquals(DEFAULT_REDIRECT, redirectFor("http://local host/mal formado"));
    }

    @Test
    @DisplayName("Comportamiento actual: el query string del Referer se pierde al redirigir")
    void queryStringIsDropped() {
        assertEquals("redirect:/mvc/admin/roles",
                redirectFor("http://localhost" + CONTEXT + "/mvc/admin/roles?page=2&q=abc"));
    }
}
