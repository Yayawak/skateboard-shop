package com.skateshop.common.web;

import com.skateshop.common.error.BusinessException;
import com.skateshop.common.error.NotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Fallback mapping of expected failures to responses. HTMX requests get a toast fragment (422) swapped into #toasts;
 * normal requests get a flash message and are sent back where they came from.
 */
@ControllerAdvice
class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final Messages messages;

    GlobalExceptionHandler(Messages messages) {
        this.messages = messages;
    }

    @ExceptionHandler({NotFoundException.class, NoResourceFoundException.class})
    String notFound(HttpServletResponse response) {
        response.setStatus(HttpStatus.NOT_FOUND.value());
        return "error/404";
    }

    @ExceptionHandler(BusinessException.class)
    String business(BusinessException e, HttpServletRequest request, HttpServletResponse response,
                    Model model, RedirectAttributes attrs) {
        return respond(messages.of(e), request, response, model, attrs);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    String concurrent(OptimisticLockingFailureException e, HttpServletRequest request, HttpServletResponse response,
                      Model model, RedirectAttributes attrs) {
        log.info("Optimistic lock conflict on {}: {}", request.getRequestURI(), e.getMessage());
        return respond(messages.get("error.concurrent"), request, response, model, attrs);
    }

    private String respond(String message, HttpServletRequest request, HttpServletResponse response,
                           Model model, RedirectAttributes attrs) {
        if (Htmx.isHtmx(request)) {
            response.setStatus(HttpStatus.UNPROCESSABLE_CONTENT.value());
            Htmx.retargetToToasts(response);
            model.addAttribute("message", message);
            return "fragments/toast :: error";
        }
        Flash.error(attrs, message);
        String referer = request.getHeader("Referer");
        return "redirect:" + (referer != null && isSameOrigin(referer, request) ? referer : "/");
    }

    private static boolean isSameOrigin(String referer, HttpServletRequest request) {
        String origin = request.getScheme() + "://" + request.getServerName();
        return referer.startsWith(origin);
    }
}
