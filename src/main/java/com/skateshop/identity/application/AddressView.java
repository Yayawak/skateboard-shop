package com.skateshop.identity.application;

import com.skateshop.identity.domain.Address;

public record AddressView(Long id, String recipientName, String phone, String line1, String subdistrict,
                          String district, String province, String postalCode, boolean isDefault) {

    static AddressView of(Address a) {
        return new AddressView(a.getId(), a.getRecipientName(), a.getPhone(), a.getLine1(), a.getSubdistrict(),
                a.getDistrict(), a.getProvince(), a.getPostalCode(), a.isDefaultAddress());
    }

    /** One line for summaries, e.g. "99/1 ถ.สุขุมวิท, บางนา, บางนา, กรุงเทพมหานคร 10260". */
    public String singleLine() {
        return line1 + ", " + subdistrict + ", " + district + ", " + province + " " + postalCode;
    }
}
