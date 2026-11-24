package com.icesi.controller.mvc;

import com.icesi.dto.AccountCreateForm;
import com.icesi.dto.AccountEditForm;
import com.icesi.dto.PasswordResetForm;
import com.icesi.dto.UserListFilter;
import com.icesi.exception.ValidationException;
import com.icesi.model.AccessAccount;
import com.icesi.model.Role;
import com.icesi.security.SecurityUser;
import com.icesi.service.IAccessAccountService;
import com.icesi.service.IAcademicProgramService;
import com.icesi.service.ICurrencyService;
import com.icesi.service.IRoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Objects;

@Controller
@RequestMapping("/mvc/admin/users")
@RequiredArgsConstructor
public class UserController {
    private static final int PAGE_SIZE = 10;
    private static final String ADMIN_ROLE = "ADMIN";
    private static final String USER_ROLE = "USER";
    private static final int MAX_NAME_LENGTH = 150;
    private static final int MAX_EMAIL_LENGTH = 150;
    private static final int MAX_PHOTO_LENGTH = 1024;
    private static final String OWN_PASSWORD_MESSAGE =
            "Para cambiar tu propia contraseña usa el cambio de contraseña propio.";

    private final IAccessAccountService accessAccountService;
    private final IRoleService roleService;
    private final IAcademicProgramService academicProgramService;
    private final ICurrencyService currencyService;

    @GetMapping
    @PreAuthorize("hasAuthority('USER_READ')")
    public String list(@ModelAttribute("filter") UserListFilter filter, Model model) {
        Page<AccessAccount> result = search(filter, Math.max(0, filter.getPage()));
        if (result.getTotalPages() > 0 && result.getNumber() >= result.getTotalPages()) {
            result = search(filter, result.getTotalPages() - 1);
        }
        filter.setPage(result.getNumber());
        model.addAttribute("usuarios", result);
        model.addAttribute("roles", roleService.getAll());
        return "usuarios/list";
    }

    private Page<AccessAccount> search(UserListFilter filter, int page) {
        return accessAccountService.search(filter.getQ(), filter.getRoleName(), filter.getStatus(),
                PageRequest.of(page, PAGE_SIZE));
    }

    @GetMapping("/new")
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public String createForm(Model model) {
        model.addAttribute("form", new AccountCreateForm());
        model.addAttribute("academicPrograms", academicProgramService.findAll());
        model.addAttribute("currencies", currencyService.findAll());
        return "usuarios/create";
    }

    @PostMapping
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public String create(@ModelAttribute("form") AccountCreateForm form, RedirectAttributes redirectAttributes) {
        if (!Objects.equals(form.getPassword(), form.getConfirmPassword())) {
            throw new ValidationException("Las contraseñas no coinciden.");
        }
        String roleName = form.getRoleName() == null ? "" : form.getRoleName().trim();
        if (!USER_ROLE.equals(roleName) && !ADMIN_ROLE.equals(roleName)) {
            throw new ValidationException("El rol inicial debe ser USER o ADMIN.");
        }
        requireNameAndEmailLength(form.getFullName(), form.getEmail());

        AccessAccount account = AccessAccount.builder()
                .email(form.getEmail())
                .fullName(form.getFullName())
                .build();
        if (ADMIN_ROLE.equals(roleName)) {
            accessAccountService.createAdminAccount(account, form.getPassword());
        } else {
            accessAccountService.registerStudentOrStaff(
                    account, form.getPassword(), form.getAcademicProgramId(), form.getCurrencyCode());
        }
        redirectAttributes.addFlashAttribute("successMessage", "Cuenta creada: " + account.getEmail());
        return "redirect:/mvc/admin/users";
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_READ')")
    public String detail(@PathVariable Long id, @AuthenticationPrincipal SecurityUser currentUser, Model model) {
        AccessAccount account = accessAccountService.findById(id);
        List<Role> availableRoles = roleService.getAll().stream()
                .filter(role -> !account.getRoles().contains(role))
                .toList();
        model.addAttribute("usuario", account);
        model.addAttribute("isSelf", isCurrentUser(id, currentUser));
        model.addAttribute("availableRoles", availableRoles);
        return "usuarios/edit";
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public String editForm(@PathVariable Long id, @AuthenticationPrincipal SecurityUser currentUser, Model model) {
        AccessAccount account = accessAccountService.findById(id);
        AccountEditForm form = new AccountEditForm();
        form.setFullName(account.getFullName());
        form.setEmail(account.getEmail());
        form.setPhoto(account.getPhoto());
        model.addAttribute("form", form);
        model.addAttribute("usuario", account);
        model.addAttribute("isSelf", isCurrentUser(id, currentUser));
        return "usuarios/update";
    }

    @PostMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public String update(@PathVariable Long id, @ModelAttribute("form") AccountEditForm form,
                         @AuthenticationPrincipal SecurityUser currentUser, RedirectAttributes redirectAttributes) {
        if (form.getFullName() == null || form.getFullName().trim().isEmpty()) {
            throw new ValidationException("El nombre completo es obligatorio.");
        }
        requireNameAndEmailLength(form.getFullName(), form.getEmail());
        String photo = form.getPhoto() == null ? "" : form.getPhoto().trim();
        if (photo.length() > MAX_PHOTO_LENGTH) {
            throw new ValidationException("La foto no puede superar " + MAX_PHOTO_LENGTH + " caracteres.");
        }

        AccessAccount details = AccessAccount.builder()
                .fullName(form.getFullName())
                // En la propia cuenta el correo no cambia (es el que usa la sesion): updateAccount ignora el nulo.
                .email(isCurrentUser(id, currentUser) ? null : form.getEmail())
                // Foto vacia = no cambiar (updateAccount ignora el nulo).
                .photo(photo.isEmpty() ? null : photo)
                .build();
        accessAccountService.updateAccount(id, details);
        redirectAttributes.addFlashAttribute("successMessage", "Cuenta actualizada");
        return "redirect:/mvc/admin/users/" + id;
    }

    @GetMapping("/{id}/password")
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public String resetPasswordForm(@PathVariable Long id, @AuthenticationPrincipal SecurityUser currentUser,
                                    Model model, RedirectAttributes redirectAttributes) {
        if (isCurrentUser(id, currentUser)) {
            redirectAttributes.addFlashAttribute("errorMessage", OWN_PASSWORD_MESSAGE);
            return "redirect:/mvc/admin/users/" + id;
        }
        model.addAttribute("usuario", accessAccountService.findById(id));
        model.addAttribute("form", new PasswordResetForm());
        return "usuarios/reset-password";
    }

    @PostMapping("/{id}/password/reset")
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public String resetPassword(@PathVariable Long id, @ModelAttribute("form") PasswordResetForm form,
                                @AuthenticationPrincipal SecurityUser currentUser,
                                RedirectAttributes redirectAttributes) {
        if (isCurrentUser(id, currentUser)) {
            redirectAttributes.addFlashAttribute("errorMessage", OWN_PASSWORD_MESSAGE);
            return "redirect:/mvc/admin/users/" + id;
        }
        AccessAccount account = accessAccountService.findById(id);
        if (!Objects.equals(form.getNewPassword(), form.getConfirmPassword())) {
            throw new ValidationException("Las contraseñas no coinciden.");
        }
        accessAccountService.resetPassword(id, form.getNewPassword());
        redirectAttributes.addFlashAttribute("successMessage",
                "Contraseña restablecida para " + account.getEmail() + ".");
        return "redirect:/mvc/admin/users/" + id;
    }

    @PostMapping("/{id}/roles")
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public String assignRole(@PathVariable Long id, @RequestParam String roleName,
                             RedirectAttributes redirectAttributes) {
        accessAccountService.assignRole(id, roleName);
        redirectAttributes.addFlashAttribute("successMessage", "Rol " + roleName + " asignado");
        return "redirect:/mvc/admin/users/" + id;
    }

    @PostMapping("/{id}/roles/{roleName}/remove")
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public String removeRole(@PathVariable Long id, @PathVariable String roleName,
                             @AuthenticationPrincipal SecurityUser currentUser,
                             RedirectAttributes redirectAttributes) {
        if (isCurrentUser(id, currentUser) && ADMIN_ROLE.equals(roleName)) {
            redirectAttributes.addFlashAttribute("errorMessage", "No puedes quitarte el rol ADMIN a ti mismo.");
            return "redirect:/mvc/admin/users/" + id;
        }
        accessAccountService.removeRole(id, roleName);
        redirectAttributes.addFlashAttribute("successMessage", "Rol " + roleName + " quitado");
        return "redirect:/mvc/admin/users/" + id;
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public String activate(@PathVariable Long id, @ModelAttribute UserListFilter filter,
                           RedirectAttributes redirectAttributes) {
        accessAccountService.activateAccount(id);
        redirectAttributes.addFlashAttribute("successMessage", "Usuario activado");
        return redirectToList(filter, redirectAttributes);
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public String deactivate(@PathVariable Long id, @AuthenticationPrincipal SecurityUser currentUser,
                             @ModelAttribute UserListFilter filter, RedirectAttributes redirectAttributes) {
        if (isCurrentUser(id, currentUser)) {
            redirectAttributes.addFlashAttribute("errorMessage", "No puedes desactivarte a ti mismo.");
            return redirectToList(filter, redirectAttributes);
        }
        accessAccountService.deactivateAccount(id);
        redirectAttributes.addFlashAttribute("successMessage", "Usuario desactivado");
        return redirectToList(filter, redirectAttributes);
    }

    @PostMapping("/{id}/delete")
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public String delete(@PathVariable Long id, @AuthenticationPrincipal SecurityUser currentUser,
                         @ModelAttribute UserListFilter filter, RedirectAttributes redirectAttributes) {
        if (isCurrentUser(id, currentUser)) {
            redirectAttributes.addFlashAttribute("errorMessage", "No puedes eliminarte a ti mismo.");
            return redirectToList(filter, redirectAttributes);
        }
        accessAccountService.deleteAccount(id);
        redirectAttributes.addFlashAttribute("successMessage", "Usuario eliminado");
        return redirectToList(filter, redirectAttributes);
    }

    /** Vuelve al listado con la busqueda, los filtros y la pagina que tenia (solo los valores presentes). */
    private String redirectToList(UserListFilter filter, RedirectAttributes redirectAttributes) {
        addIfPresent(redirectAttributes, "q", filter.getQ());
        addIfPresent(redirectAttributes, "roleName", filter.getRoleName());
        addIfPresent(redirectAttributes, "status", filter.getStatus());
        if (filter.getPage() > 0) {
            redirectAttributes.addAttribute("page", filter.getPage());
        }
        return "redirect:/mvc/admin/users";
    }

    private void addIfPresent(RedirectAttributes redirectAttributes, String name, String value) {
        if (value != null && !value.isBlank()) {
            redirectAttributes.addAttribute(name, value);
        }
    }

    /** Largos de las columnas de la cuenta; el resto de las reglas del nombre y del correo las valida el servicio. */
    private void requireNameAndEmailLength(String fullName, String email) {
        if (fullName != null && fullName.trim().length() > MAX_NAME_LENGTH) {
            throw new ValidationException("El nombre completo no puede superar " + MAX_NAME_LENGTH + " caracteres.");
        }
        if (email != null && email.trim().length() > MAX_EMAIL_LENGTH) {
            throw new ValidationException("El correo no puede superar " + MAX_EMAIL_LENGTH + " caracteres.");
        }
    }

    private boolean isCurrentUser(Long id, SecurityUser currentUser) {
        return currentUser != null && id.equals(currentUser.getId());
    }
}
