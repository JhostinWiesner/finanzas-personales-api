package com.icesi.controller.mvc;

import com.icesi.dto.UserListFilter;
import com.icesi.model.AccessAccount;
import com.icesi.model.Role;
import com.icesi.security.SecurityUser;
import com.icesi.service.IAccessAccountService;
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

@Controller
@RequestMapping("/mvc/admin/users")
@RequiredArgsConstructor
public class UserController {
    private static final int PAGE_SIZE = 10;
    private static final String ADMIN_ROLE = "ADMIN";

    private final IAccessAccountService accessAccountService;
    private final IRoleService roleService;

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

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_READ')")
    public String detail(@PathVariable Long id, Model model) {
        AccessAccount account = accessAccountService.findById(id);
        List<Role> availableRoles = roleService.getAll().stream()
                .filter(role -> !account.getRoles().contains(role))
                .toList();
        model.addAttribute("usuario", account);
        model.addAttribute("availableRoles", availableRoles);
        return "usuarios/edit";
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

    private boolean isCurrentUser(Long id, SecurityUser currentUser) {
        return currentUser != null && id.equals(currentUser.getId());
    }
}
