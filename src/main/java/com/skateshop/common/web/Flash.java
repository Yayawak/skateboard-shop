package com.skateshop.common.web;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Flash toast after POST-redirect-GET. Rendered by fragments/toast.html. */
public final class Flash {

    public static final String SUCCESS = "toastSuccess";
    public static final String ERROR = "toastError";

    private Flash() {}

    public static void success(RedirectAttributes attrs, String message) {
        attrs.addFlashAttribute(SUCCESS, message);
    }

    public static void error(RedirectAttributes attrs, String message) {
        attrs.addFlashAttribute(ERROR, message);
    }
}
