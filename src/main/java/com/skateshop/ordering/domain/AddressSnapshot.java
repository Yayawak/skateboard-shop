package com.skateshop.ordering.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Shipping address frozen at order time (FR-ORD-04). Editing the address book later never changes old orders. */
@Embeddable
public record AddressSnapshot(
        @Column(name = "ship_recipient_name") String recipientName,
        @Column(name = "ship_phone") String phone,
        @Column(name = "ship_line1") String line1,
        @Column(name = "ship_subdistrict") String subdistrict,
        @Column(name = "ship_district") String district,
        @Column(name = "ship_province") String province,
        @Column(name = "ship_postal_code") String postalCode) {

    public String singleLine() {
        return line1 + ", " + subdistrict + ", " + district + ", " + province + " " + postalCode;
    }

    /** Ready to paste into a carrier's booking form. */
    public String forCarrier() {
        return recipientName + " " + phone + "\n" + singleLine();
    }
}
