package com.icesi.controller;

import com.icesi.service.IAccessAccountService;
import com.icesi.service.IRoleService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/usuarios")
@RequiredArgsConstructor
public class UserController {
    private static final int PAGE_SIZE = 10;

    private final IAccessAccountService accessAccountService;
    private final IRoleService roleService;

    @GetMapping
    @PreAuthorize("hasAuthority('USER_READ')")
    public String list(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("usuarios", accessAccountService.findAll(PageRequest.of(page, PAGE_SIZE)));
        return "usuarios/list";
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('USER_READ')")
    public String detail(@PathVariable Long id, Model model) {
        model.addAttribute("usuario", accessAccountService.findById(id));
        model.addAttribute("roles", roleService.getAll());
        return "usuarios/edit";
    }

    @PostMapping("/{id}/roles")
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public String assignRole(@PathVariable Long id, @RequestParam String roleName) {
        accessAccountService.assignRole(id, roleName);
        return "redirect:/usuarios/" + id;
    }

    @PostMapping("/{id}/roles/{roleName}/remove")
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public String removeRole(@PathVariable Long id, @PathVariable String roleName) {
        accessAccountService.removeRole(id, roleName);
        return "redirect:/usuarios/" + id;
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public String activate(@PathVariable Long id) {
        accessAccountService.activateAccount(id);
        return "redirect:/usuarios";
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasAuthority('USER_WRITE')")
    public String deactivate(@PathVariable Long id) {
        accessAccountService.deactivateAccount(id);
        return "redirect:/usuarios";
    }

@PostMapping("/{id}/delete")
    @    PreAuthorize("hasAuthority('USER_WRITE')")
    public String delete(@PathVariable Long id) {
        accessAccountService.deleteAccount(id);
        return "redirect:/usuarios";
    }
}
