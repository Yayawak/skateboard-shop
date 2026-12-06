package com.skateshop.common.error;

/**
 * Base class for expected, user-facing failures. {@code messageKey} resolves against messages_th.properties so the
 * domain never hardcodes UI text.
 */
public abstract class BusinessException extends RuntimeException {

    private final String messageKey;
    private final transient Object[] args;

    protected BusinessException(String messageKey, Object... args) {
        super(messageKey);
        this.messageKey = messageKey;
        this.args = args;
    }

    public String getMessageKey() {
        return messageKey;
    }

    public Object[] getArgs() {
        return args;
    }
}
