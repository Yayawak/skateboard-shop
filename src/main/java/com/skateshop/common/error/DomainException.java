package com.skateshop.common.error;

/** A business rule was violated (invalid tracking number, cart limit, wrong file type...). */
public class DomainException extends BusinessException {

    public DomainException(String messageKey, Object... args) {
        super(messageKey, args);
    }
}
