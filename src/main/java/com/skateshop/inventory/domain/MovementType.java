package com.skateshop.inventory.domain;

/** Every change to stock_on_hand is one of these (FR-INV-03). Reservations do not touch on-hand, so they aren't logged. */
public enum MovementType {
    RECEIVE,
    ADJUST,
    SALE,
    RETURN_TO_STOCK
}
