package com.skateshop.catalog.application;

public record BrandView(Long id, String name, String slug, String logoKey, boolean featured, long productCount) {

    /** Letter used for the A–Z brand index. */
    public String initial() {
        char c = Character.toUpperCase(name.charAt(0));
        return Character.isLetter(c) ? String.valueOf(c) : "#";
    }
}
