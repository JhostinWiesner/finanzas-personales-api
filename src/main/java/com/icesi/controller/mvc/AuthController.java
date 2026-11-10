package com.icesi.controller.mvc;

import com.icesi.dto.RegisterForm;
import com.icesi.exception.ConflictException;
import com.icesi.exception.EntityNotFoundException;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.service.IAccessAccountService;
import com.icesi.service.IAcademicProgramService;
import com.icesi.service.ICurrencyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Objects;

@Controller
@RequestMapping("/mvc/auth")
@RequiredArgsConstructor
public class AuthController {

    private final IAccessAccountService accessAccountService;
    private final IAcademicProgramService academicProgramService;
    private final ICurrencyService currencyService;

    @GetMapping("/login")
    public String showLoginPage(
            @RequestParam(required = false) String error,
            @RequestParam(required = false) String logout,
            Model model) {

        if (error != null) {
            model.addAttribute("errorMessage", "Correo o contraseña incorrectos, o la cuenta está inactiva.");
        }
        if (logout != null) {
            model.addAttribute("infoMessage", "Has cerrado sesión correctamente.");
        }
        return "auth/login";
    }

    @GetMapping("/register")
    public String showRegisterPage(Model model) {
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new RegisterForm());
        }
        model.addAttribute("academicPrograms", academicProgramService.findAll());
        model.addAttribute("currencies", currencyService.findAll());
        return "auth/register";
    }

    @PostMapping("/register")
    public String register(@ModelAttribute("form") RegisterForm form, RedirectAttributes redirectAttributes) {
        try {
            if (!Objects.equals(form.getPassword(), form.getConfirmPassword())) {
                throw new ValidationException("Las contraseñas no coinciden.");
            }

            AccessAccount account = AccessAccount.builder()
                    .email(form.getEmail())
                    .fullName(form.getFullName())
                    .build();

            accessAccountService.registerStudentOrStaff(
                    account, form.getPassword(), form.getAcademicProgramId(), form.getCurrencyCode());

            redirectAttributes.addFlashAttribute("successMessage", "Cuenta creada. Ya puedes iniciar sesión.");
            return "redirect:/mvc/auth/login";

        } catch (ValidationException | ConflictException | EntityNotFoundException e) {
            form.setPassword(null);
            form.setConfirmPassword(null);
            redirectAttributes.addFlashAttribute("form", form);
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
            return "redirect:/mvc/auth/register";
        }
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