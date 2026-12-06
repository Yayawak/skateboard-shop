package com.skateshop.common.error;

/** A status change that the state machine does not allow (BR-06), e.g. verifying an order that is already paid. */
public class IllegalStateTransitionException extends BusinessException {

    private final String from;
    private final String to;

    public IllegalStateTransitionException(Enum<?> from, Enum<?> to) {
        super("error.state.transition", from.name(), to.name());
        this.from = from.name();
        this.to = to.name();
    }

    public String getFrom() {
        return from;
    }

    public String getTo() {
        return to;
    }
}
