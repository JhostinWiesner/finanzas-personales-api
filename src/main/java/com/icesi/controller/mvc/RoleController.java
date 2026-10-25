package com.icesi.controller.mvc;

import com.icesi.model.Permission;
import com.icesi.model.Role;
import com.icesi.service.IPermissionService;
import com.icesi.service.IRoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;
import java.util.Set;

@Controller
@RequestMapping("/mvc/admin/roles")
@RequiredArgsConstructor
public class RoleController {

    private final IRoleService roleService;
    private final IPermissionService permissionService;

    @GetMapping
    @PreAuthorize("hasAuthority('ROLES_READ')")
    public String list(Model model) {
        model.addAttribute("roles", roleService.getAll());
        return "roles/list";
    }

    @GetMapping("/new")
    @PreAuthorize("hasAuthority('ROLES_WRITE')")
    public String newForm(Model model) {
        model.addAttribute("permissions", permissionService.getAll());
        return "roles/form";
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ROLES_WRITE')")
    public String create(@RequestParam String name, @RequestParam(required = false) Set<Long> permissionIds,
                         RedirectAttributes redirectAttributes) {
        roleService.create(name, permissionIds);
        redirectAttributes.addFlashAttribute("successMessage", "Rol creado");
        return "redirect:/mvc/admin/roles";
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize("hasAuthority('ROLES_WRITE')")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("role", roleService.getById(id));
        model.addAttribute("permissions", permissionService.getAll());
        return "roles/form";
    }

    @PostMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLES_WRITE')")
    public String update(@PathVariable Long id, @RequestParam String name,
                         @RequestParam(required = false) Set<Long> permissionIds,
                         RedirectAttributes redirectAttributes) {
        roleService.update(id, name, permissionIds);
        redirectAttributes.addFlashAttribute("successMessage", "Rol actualizado");
        return "redirect:/mvc/admin/roles";
    }

    @GetMapping("/{id}/permissions")
    @PreAuthorize("hasAuthority('ROLES_READ')")
    public String permissions(@PathVariable Long id, Model model) {
        Role role = roleService.getById(id);
        List<Permission> availablePermissions = permissionService.getAll().stream()
                .filter(permission -> !role.getPermissions().contains(permission))
                .toList();
        model.addAttribute("role", role);
        model.addAttribute("availablePermissions", availablePermissions);
        return "roles/permissions";
    }

    @PostMapping("/{id}/permissions")
    @PreAuthorize("hasAuthority('ROLES_WRITE')")
    public String assignPermission(@PathVariable Long id, @RequestParam Long permissionId,
                                   RedirectAttributes redirectAttributes) {
        roleService.assignPermission(id, permissionId);
        redirectAttributes.addFlashAttribute("successMessage", "Permiso asociado");
        return "redirect:/mvc/admin/roles/" + id + "/permissions";
    }

    @PostMapping("/{id}/permissions/{permissionId}/remove")
    @PreAuthorize("hasAuthority('ROLES_WRITE')")
    public String removePermission(@PathVariable Long id, @PathVariable Long permissionId,
                                   RedirectAttributes redirectAttributes) {
        roleService.removePermission(id, permissionId);
        redirectAttributes.addFlashAttribute("successMessage", "Permiso quitado");
        return "redirect:/mvc/admin/roles/" + id + "/permissions";
    }

    @PostMapping("/{id}/delete")
    @PreAuthorize("hasAuthority('ROLES_WRITE')")
    public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        roleService.delete(id);
        redirectAttributes.addFlashAttribute("successMessage", "Rol eliminado");
        return "redirect:/mvc/admin/roles";
    }
}
