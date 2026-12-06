package com.skateshop.identity.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class AddressForm {

    @NotBlank(message = "{validation.required}")
    @Size(max = 120)
    private String recipientName;

    @NotBlank(message = "{validation.required}")
    @Pattern(regexp = "^0[0-9]{8,9}$", message = "{validation.phone}")
    private String phone;

    @NotBlank(message = "{validation.required}")
    @Size(max = 255)
    private String line1;

    @NotBlank(message = "{validation.required}")
    private String subdistrict;

    @NotBlank(message = "{validation.required}")
    private String district;

    @NotBlank(message = "{validation.required}")
    private String province;

    @NotBlank(message = "{validation.required}")
    @Pattern(regexp = "^[0-9]{5}$", message = "{validation.postalCode}")
    private String postalCode;

    private boolean makeDefault;

    public static AddressForm of(AddressView a) {
        AddressForm f = new AddressForm();
        f.recipientName = a.recipientName();
        f.phone = a.phone();
        f.line1 = a.line1();
        f.subdistrict = a.subdistrict();
        f.district = a.district();
        f.province = a.province();
        f.postalCode = a.postalCode();
        f.makeDefault = a.isDefault();
        return f;
    }

    public String getRecipientName() {
        return recipientName;
    }

    public void setRecipientName(String recipientName) {
        this.recipientName = recipientName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone == null ? null : phone.replaceAll("[\\s-]", "");
    }

    public String getLine1() {
        return line1;
    }

    public void setLine1(String line1) {
        this.line1 = line1;
    }

    public String getSubdistrict() {
        return subdistrict;
    }

    public void setSubdistrict(String subdistrict) {
        this.subdistrict = subdistrict;
    }

    public String getDistrict() {
        return district;
    }

    public void setDistrict(String district) {
        this.district = district;
    }

    public String getProvince() {
        return province;
    }

    public void setProvince(String province) {
        this.province = province;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public void setPostalCode(String postalCode) {
        this.postalCode = postalCode;
    }

    public boolean isMakeDefault() {
        return makeDefault;
    }

    public void setMakeDefault(boolean makeDefault) {
        this.makeDefault = makeDefault;
    }
}
