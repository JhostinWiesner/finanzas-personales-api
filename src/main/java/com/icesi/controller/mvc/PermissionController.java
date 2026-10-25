package com.icesi.controller.mvc;

import com.icesi.service.IPermissionService;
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

@Controller
@RequestMapping("/mvc/admin/permissions")
@RequiredArgsConstructor
public class PermissionController {

    private final IPermissionService permissionService;

    @GetMapping
    @PreAuthorize("hasAuthority('ROLES_READ')")
    public String list(Model model) {
        model.addAttribute("permissions", permissionService.getAll());
        return "permissions/list";
    }

    @GetMapping("/new")
    @PreAuthorize("hasAuthority('PERMISSIONS_WRITE')")
    public String newForm() {
        return "permissions/form";
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERMISSIONS_WRITE')")
    public String create(@RequestParam String name, @RequestParam(required = false) String description,
                         RedirectAttributes redirectAttributes) {
        permissionService.create(name, description);
        redirectAttributes.addFlashAttribute("successMessage", "Permiso creado");
        return "redirect:/mvc/admin/permissions";
    }

    @GetMapping("/{id}/edit")
    @PreAuthorize("hasAuthority('PERMISSIONS_WRITE')")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("permission", permissionService.getById(id));
        return "permissions/form";
    }

    @PostMapping("/{id}")
    @PreAuthorize("hasAuthority('PERMISSIONS_WRITE')")
    public String update(@PathVariable Long id, @RequestParam String name,
                         @RequestParam(required = false) String description,
                         RedirectAttributes redirectAttributes) {
        permissionService.update(id, name, description);
        redirectAttributes.addFlashAttribute("successMessage", "Permiso actualizado");
        return "redirect:/mvc/admin/permissions";
    }

    @PostMapping("/{id}/delete")
    @PreAuthorize("hasAuthority('PERMISSIONS_WRITE')")
    public String delete(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        permissionService.delete(id);
        redirectAttributes.addFlashAttribute("successMessage", "Permiso eliminado");
        return "redirect:/mvc/admin/permissions";
    }
}
