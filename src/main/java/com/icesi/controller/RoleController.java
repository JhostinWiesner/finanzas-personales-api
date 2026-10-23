package com.icesi.controller;

import com.icesi.service.IPermissionService;
import com.icesi.service.IRoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.Set;

@Controller
@RequestMapping("/roles")
@RequiredArgsConstructor
public class RoleController {
    private final IRoleService roleService;
    private final IPermissionService permissionService;

    @GetMapping
    @PreAuthorize("hasAuthority('ROLE_READ')")
    public String list(Model model) {
        model.addAttribute("roles", roleService.getAll());
        model.addAttribute("permissions", permissionService.getAll());
        return "roles/list";
    }

    @PostMapping
    @PreAuthorize("hasAuthority('ROLE_WRITE')")
    public String create(@RequestParam String name, @RequestParam(required = false) Set<Long> permissionIds) {
        roleService.create(name, permissionIds);
        return "redirect:/roles";
    }

    @PostMapping("/{id}")
    @PreAuthorize("hasAuthority('ROLE_WRITE')")
    public String update(@PathVariable Long id, @RequestParam String name,
                         @RequestParam(required = false) Set<Long> permissionIds) {
        roleService.update(id, name, permissionIds);
        return "redirect:/roles";
    }

    @PostMapping("/{id}/permissions")
    @PreAuthorize("hasAuthority('ROLE_WRITE')")
    public String assignPermission(@PathVariable Long id, @RequestParam Long permissionId) {
        roleService.assignPermission(id, permissionId);
        return "redirect:/roles";
    }

    @PostMapping("/{id}/permissions/remove")
    @PreAuthorize("hasAuthority('ROLE_WRITE')")
    public String removePermission(@PathVariable Long id, @RequestParam Long permissionId) {
        roleService.removePermission(id, permissionId);
        return "redirect:/roles";
    }

    @PostMapping("/{id}/delete")
    @PreAuthorize("hasAuthority('ROLE_WRITE')")
    public String delete(@PathVariable Long id) {
        roleService.delete(id);
        return "redirect:/roles";
    }
}
