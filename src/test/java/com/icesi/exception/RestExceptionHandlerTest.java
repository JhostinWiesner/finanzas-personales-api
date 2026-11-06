package com.icesi.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

@DisplayName("RestExceptionHandler: errores de la API como ProblemDetail")
class RestExceptionHandlerTest {

    private final RestExceptionHandler handler = new RestExceptionHandler();

    @SuppressWarnings("unused")
    void dummy(String id) {
    }

    private MethodParameter dummyParameter() throws NoSuchMethodException {
        return new MethodParameter(getClass().getDeclaredMethod("dummy", String.class), 0);
    }

    @Test
    @DisplayName("CA-07: validación de campos responde 400 con errors campo → primer mensaje")
    @SuppressWarnings("unchecked")
    void methodArgumentNotValid() throws Exception {
        BeanPropertyBindingResult result = new BeanPropertyBindingResult(new Object(), "request");
        result.addError(new FieldError("request", "name", "no puede estar vacío"));
        result.addError(new FieldError("request", "name", "segundo mensaje"));
        result.addError(new FieldError("request", "amount", "debe ser positivo"));

        ProblemDetail problem = handler.handleMethodArgumentNotValid(
                new MethodArgumentNotValidException(dummyParameter(), result));

        assertEquals(400, problem.getStatus());
        assertEquals("La solicitud tiene campos inválidos.", problem.getDetail());
        Map<String, String> errors = (Map<String, String>) problem.getProperties().get("errors");
        assertEquals(2, errors.size());
        assertEquals("no puede estar vacío", errors.get("name"));
        assertEquals("debe ser positivo", errors.get("amount"));
    }

    @Test
    @DisplayName("CA-08: cuerpo ilegible responde 400")
    void notReadable() {
        ProblemDetail problem = handler.handleNotReadable(
                new HttpMessageNotReadableException("json roto", mock(HttpInputMessage.class)));

        assertEquals(400, problem.getStatus());
        assertEquals("El cuerpo de la solicitud no es válido o está mal formado.", problem.getDetail());
    }

    @Test
    @DisplayName("CA-08: parámetro con tipo incorrecto responde 400 con el nombre del parámetro")
    void typeMismatch() throws Exception {
        ProblemDetail problem = handler.handleTypeMismatch(
                new MethodArgumentTypeMismatchException("abc", Long.class, "id", dummyParameter(), null));

        assertEquals(400, problem.getStatus());
        assertEquals("El valor del parámetro 'id' no es válido.", problem.getDetail());
    }

    @Test
    @DisplayName("CA-09: ValidationException responde 400 con su mensaje")
    void validation() {
        ProblemDetail problem = handler.handleValidation(new ValidationException("msg"));

        assertEquals(400, problem.getStatus());
        assertEquals("msg", problem.getDetail());
    }

    @Test
    @DisplayName("CA-10 / RN-05: EntityNotFoundException responde 404 con detalle fijo que no revela el mensaje")
    void notFound() {
        ProblemDetail problem = handler.handleNotFound(new EntityNotFoundException("de otro usuario"));

        assertEquals(404, problem.getStatus());
        assertEquals("Recurso no encontrado.", problem.getDetail());
        assertFalse(problem.getDetail().contains("otro usuario"));
    }

    @Test
    @DisplayName("CA-11: ConflictException responde 409 con su mensaje")
    void conflict() {
        ProblemDetail problem = handler.handleConflict(new ConflictException("duplicado"));

        assertEquals(409, problem.getStatus());
        assertEquals("duplicado", problem.getDetail());
    }

    @Test
    @DisplayName("CA-11: DataIntegrityViolationException responde 409")
    void dataIntegrity() {
        ProblemDetail problem = handler.handleDataIntegrity(new DataIntegrityViolationException("fk interna"));

        assertEquals(409, problem.getStatus());
        assertEquals("No se puede completar la operación porque el registro tiene información asociada.",
                problem.getDetail());
    }

    @Test
    @DisplayName("CA-12 / RN-06: excepción inesperada responde 500 genérico sin filtrar el mensaje interno")
    void unexpected() {
        ProblemDetail problem = handler.handleUnexpected(new RuntimeException("secreto interno"));

        assertEquals(500, problem.getStatus());
        assertEquals("Ocurrió un error inesperado. Intente de nuevo más tarde.", problem.getDetail());
        assertFalse(problem.getDetail().contains("secreto"));
    }

    @Test
    @DisplayName("CA-05: AccessDeniedException responde 403 y no 500")
    void accessDenied() {
        ProblemDetail problem = handler.handleAccessDenied(new AccessDeniedException("denegado"));

        assertEquals(HttpStatus.FORBIDDEN.value(), problem.getStatus());
        assertEquals("No tiene permiso para realizar esta acción.", problem.getDetail());
        assertNull(problem.getProperties());
    }

    @Test
    @DisplayName("CA-04 / RN-02: AuthenticationException responde 401 con mensaje fijo, sin filtrar el interno")
    void authenticationException() {
        ProblemDetail bad = handler.handleAuthentication(new BadCredentialsException("detalle interno"));
        ProblemDetail unknown = handler.handleAuthentication(new UsernameNotFoundException("Usuario no encontrado: x"));

        assertEquals(401, bad.getStatus());
        assertEquals("Credenciales inválidas.", bad.getDetail());
        assertEquals(401, unknown.getStatus());
        assertEquals("Credenciales inválidas.", unknown.getDetail());
    }

    @Test
    @DisplayName("CA-06: AuthorizationDeniedException de @PreAuthorize responde 403 y no 500")
    void authorizationDenied() {
        ProblemDetail problem = handler.handleAccessDenied(
                new AuthorizationDeniedException("denegado", new AuthorizationDecision(false)));

        assertEquals(403, problem.getStatus());
        assertNotNull(problem.getTitle());
        assertTrue(problem.getDetail().startsWith("No tiene permiso"));
    }
}
