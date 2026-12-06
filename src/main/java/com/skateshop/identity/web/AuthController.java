package com.skateshop.identity.web;

import com.skateshop.cart.application.CartCookies;
import com.skateshop.cart.application.CartService;
import com.skateshop.common.error.BusinessException;
import com.skateshop.common.web.Messages;
import com.skateshop.identity.application.RegistrationForm;
import com.skateshop.common.security.ShopUserPrincipal;
import com.skateshop.identity.application.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** UC-05 Register, UC-06 Login page (the POST /login itself is handled by Spring Security). */
@Controller
class AuthController {

    private final UserService users;
    private final CartService carts;
    private final Messages messages;
    private final SecurityContextRepository contextRepository = new HttpSessionSecurityContextRepository();
    private final RequestCache requestCache = new HttpSessionRequestCache();

    AuthController(UserService users, CartService carts, Messages messages) {
        this.users = users;
        this.carts = carts;
        this.messages = messages;
    }

    @GetMapping("/login")
    String login(@AuthenticationPrincipal ShopUserPrincipal me,
                 @RequestParam(required = false) String redirect, Model model,
                 HttpServletRequest request, HttpServletResponse response) {
        if (me != null) {
            return "redirect:/";
        }
        var saved = requestCache.getRequest(request, response);
        boolean toCheckout = (redirect != null && redirect.startsWith("/checkout"))
                || (saved != null && saved.getRedirectUrl().contains("/checkout"));
        model.addAttribute("redirect", redirect);
        model.addAttribute("toCheckout", toCheckout);
        return "auth/login";
    }

    @GetMapping("/register")
    String registerForm(@AuthenticationPrincipal ShopUserPrincipal me,
                        @RequestParam(required = false) String redirect, Model model) {
        if (me != null) {
            return "redirect:/";
        }
        model.addAttribute("form", new RegistrationForm());
        model.addAttribute("redirect", redirect);
        return "auth/register";
    }

    @PostMapping("/register")
    String register(@Valid @ModelAttribute("form") RegistrationForm form, BindingResult binding,
                    @RequestParam(required = false) String redirect, Model model,
                    HttpServletRequest request, HttpServletResponse response) {
        model.addAttribute("redirect", redirect);
        if (binding.hasErrors()) {
            return "auth/register";
        }
        try {
            users.register(form);
        } catch (BusinessException e) {
            binding.rejectValue("email", "taken", messages.of(e));
            return "auth/register";
        }
        // Sign the new customer in straight away and keep their bag.
        ShopUserPrincipal principal = (ShopUserPrincipal) users.loadUserByUsername(form.getEmail());
        request.getSession(true);
        request.changeSessionId();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal, null,
                principal.getAuthorities()));
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, request, response);
        CartCookies.read(request).ifPresent(token -> {
            carts.mergeGuestCart(token, principal.getId());
            CartCookies.clear(response);
        });
        String target = redirect != null && redirect.startsWith("/") && !redirect.startsWith("//") ? redirect : "/";
        return "redirect:" + target + (target.contains("?") ? "&" : "?") + "welcome";
    }
}
