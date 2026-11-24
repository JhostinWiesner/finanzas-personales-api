package com.icesi.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.net.URI;

@ControllerAdvice(basePackages = "com.icesi.controller.mvc")
public class MvcExceptionHandler {
    private static final String DEFAULT_PAGE = "/mvc/admin/users";

    @ExceptionHandler(ValidationException.class)
    public String handleValidation(ValidationException ex, HttpServletRequest request, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        return redirectToPreviousPage(request);
    }

    @ExceptionHandler(ConflictException.class)
    public String handleConflict(ConflictException ex, HttpServletRequest request, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        return redirectToPreviousPage(request);
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public String handleNotFound(EntityNotFoundException ex, HttpServletRequest request, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("errorMessage", "Recurso no encontrado");
        return redirectToPreviousPage(request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public String handleDataIntegrity(DataIntegrityViolationException ex, HttpServletRequest request, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("errorMessage",
                "No se puede completar la operación porque el registro tiene información asociada.");
        return redirectToPreviousPage(request);
    }

    /**
     * Vuelve a la pagina desde la que se hizo la peticion (cabecera Referer), conservando su query string (pagina y
     * filtros). Usa /mvc/admin/users, sin query string, si no hay Referer, si apunta a otro host, si es la misma URL
     * que fallo (evita un bucle; se compara solo la ruta) o si no es una ruta valida.
     */
    private String redirectToPreviousPage(HttpServletRequest request) {
        String referer = request.getHeader("Referer");
        if (referer == null) {
            return "redirect:" + DEFAULT_PAGE;
        }
        try {
            URI uri = URI.create(referer);
            String path = uri.getPath();
            String contextPath = request.getContextPath();
            boolean sameHost = request.getServerName().equalsIgnoreCase(uri.getHost());
            if (!sameHost || !path.startsWith(contextPath + "/")
                    || path.equals(request.getRequestURI())) {
                return "redirect:" + DEFAULT_PAGE;
            }
            String localPath = path.substring(contextPath.length());
            if (localPath.startsWith("//")) {
                return "redirect:" + DEFAULT_PAGE;
            }
            String rawQuery = uri.getRawQuery();
            return "redirect:" + localPath + (rawQuery == null ? "" : "?" + rawQuery);
        } catch (IllegalArgumentException e) {
            return "redirect:" + DEFAULT_PAGE;
        }
    }
}
