package com.skateshop.config;

import java.util.Locale;
import nz.net.ultraq.thymeleaf.layoutdialect.LayoutDialect;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.FixedLocaleResolver;

@Configuration(proxyBeanMethods = false)
class WebConfig {

    /** Thymeleaf Layout Dialect: layout:decorate / layout:fragment. */
    @Bean
    LayoutDialect layoutDialect() {
        return new LayoutDialect();
    }

    /** NFR-08: Thai UI. Swap for a cookie/session resolver when EN is added. */
    @Bean
    LocaleResolver localeResolver() {
        return new FixedLocaleResolver(Locale.of("th", "TH"));
    }
}
