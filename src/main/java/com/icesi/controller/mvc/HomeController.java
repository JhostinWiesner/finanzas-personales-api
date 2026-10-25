package com.icesi.controller.mvc;

import com.icesi.security.SecurityUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    @GetMapping("/")
    public String root() {
        return "redirect:/mvc";
    }

    @GetMapping("/mvc")
    public String home(@AuthenticationPrincipal SecurityUser user, Model model) {
        model.addAttribute("user", user);
        return "home";
    }
}