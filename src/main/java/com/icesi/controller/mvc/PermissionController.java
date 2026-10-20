package com.icesi.controller.mvc;

import com.icesi.service.IPermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/mvc/admin/permissions")
@RequiredArgsConstructor
public class PermissionController {
    private final IPermissionService permissionService;

    @GetMapping
    @PreAuthorize("hasAuthority('PERMISSION_READ')")
    public String list(Model model) {
        model.addAttribute("permissions", permissionService.findAll());
        return "permissions/list";
    }

    @PostMapping
    @PreAuthorize("hasAuthority('PERMISSION_WRITE')")
    public String create(@RequestParam String name, @RequestParam(required = false) String description) {
        permissionService.create(name, description);
        return "redirect:/mvc/admin/permissions";
    }

    @PostMapping("/{id}")
    @PreAuthorize("hasAuthority('PERMISSION_WRITE')")
    public String update(@PathVariable Long id, @RequestParam String name,
                         @RequestParam(required = false) String description) {
        permissionService.update(id, name, description);
        return "redirect:/mvc/admin/permissions";
    }

    @PostMapping("/{id}/delete")
    @PreAuthorize("hasAuthority('PERMISSION_WRITE')")
    public String delete(@PathVariable Long id) {
        permissionService.delete(id);
        return "redirect:/mvc/admin/permissions";
    }
}
