package com.skateshop.identity.web;

import com.skateshop.identity.application.UserService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** FR-ADM-06 (read-only customer list). */
@Controller
class AdminCustomerController {

    private final UserService users;

    AdminCustomerController(UserService users) {
        this.users = users;
    }

    @GetMapping("/admin/customers")
    String customers(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("customers", users.customers(PageRequest.of(Math.max(page, 0), 30)));
        model.addAttribute("nav", "customers");
        return "admin/customers";
    }
}
