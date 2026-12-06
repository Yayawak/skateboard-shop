package com.skateshop.common.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Small helpers for HTMX request/response headers. */
public final class Htmx {

    private Htmx() {}

    public static boolean isHtmx(HttpServletRequest request) {
        return "true".equals(request.getHeader("HX-Request"));
    }

    /** Ask HTMX to fire a client-side event, e.g. {@code bag-updated}. */
    public static void trigger(HttpServletResponse response, String event) {
        response.setHeader("HX-Trigger", event);
    }

    /** Full-page redirect from an HTMX request. */
    public static void redirect(HttpServletResponse response, String url) {
        response.setHeader("HX-Redirect", url);
    }

    public static void retargetToToasts(HttpServletResponse response) {
        response.setHeader("HX-Retarget", "#toasts");
        response.setHeader("HX-Reswap", "beforeend");
    }
}
