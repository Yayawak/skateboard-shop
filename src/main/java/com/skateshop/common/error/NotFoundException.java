package com.skateshop.common.error;

/** Also used when a customer asks for someone else's resource — we answer 404, never 403 (ADR-005). */
public class NotFoundException extends BusinessException {

    public NotFoundException(String what) {
        super("error.notFound", what);
    }
}
