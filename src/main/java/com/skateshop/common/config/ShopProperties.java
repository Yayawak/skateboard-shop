package com.skateshop.common.config;

import java.math.BigDecimal;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Every shop-specific knob lives here (application.yml → {@code shop.*}). */
@ConfigurationProperties("shop")
public record ShopProperties(
        @DefaultValue("SLAB SKATE SUPPLY") String name,
        @DefaultValue("Skateboard shop · Bangkok") String tagline,
        @DefaultValue Admin admin,
        @DefaultValue Order order,
        @DefaultValue Shipping shipping,
        @DefaultValue Bank bank,
        @DefaultValue Storage storage,
        @DefaultValue Social social) {

    public record Admin(String email, String password, @DefaultValue("Shop Admin") String name) {}

    public record Order(@DefaultValue("PT24H") Duration paymentWindow) {}

    public record Shipping(
            @DefaultValue("50") BigDecimal standardFee,
            @DefaultValue("120") BigDecimal oversizeFee,
            @DefaultValue("2500") BigDecimal freeThreshold) {}

    public record Bank(
            @DefaultValue("ธนาคารกสิกรไทย") String bankName,
            @DefaultValue("บจก. สแลบ สเก็ต ซัพพลาย") String accountName,
            @DefaultValue("000-0-00000-0") String accountNumber,
            @DefaultValue("0812345678") String promptPayId) {}

    public record Storage(@DefaultValue("./uploads") String root) {}

    public record Social(
            @DefaultValue("https://instagram.com/") String instagram,
            @DefaultValue("https://facebook.com/") String facebook,
            @DefaultValue("https://line.me/") String line) {}
}
