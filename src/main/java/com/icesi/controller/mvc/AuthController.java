package com.icesi.controller.mvc;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/mvc/auth")
public class AuthController {

    private final String webAppUrl;

    public AuthController(@Value("${app.web.url}") String webAppUrl) {
        this.webAppUrl = webAppUrl;
    }

    /** Enlace a la app web que muestra el login: aquí no hay registro. */
    @ModelAttribute("webAppUrl")
    public String webAppUrl() {
        return webAppUrl;
    }

    @GetMapping("/login")
    public String showLoginPage(
            @RequestParam(required = false) String error,
            @RequestParam(required = false) String logout,
            @RequestParam(required = false) String notAdmin,
            @RequestParam(required = false) String expired,
            Model model) {

        if (error != null) {
            model.addAttribute("errorMessage", "Correo o contraseña incorrectos, o la cuenta está inactiva.");
        }
        if (notAdmin != null) {
            model.addAttribute("errorMessage", "El panel es solo para administradores.");
        }
        if (expired != null) {
            model.addAttribute("infoMessage", "Tu sesión se cerró porque tu cuenta cambió. Inicia sesión de nuevo.");
        }
        if (logout != null) {
            model.addAttribute("infoMessage", "Has cerrado sesión correctamente.");
        }
        return "auth/login";
    }

    @GetMapping("/access-denied")
    public String showAccessDeniedPage() {
        return "auth/access-denied";
    }

    // Spring Security reenvia aqui un POST denegado (p. ej. sin token CSRF); sin este metodo responderia 405.
    @PostMapping("/access-denied")
    public String showAccessDeniedPageForPost() {
        return "auth/access-denied";
    }
}