package com.skateshop.identity.application;

import com.skateshop.common.config.ShopProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** FR-IDN-05: creates the first admin from {@code shop.admin.*} if it does not exist yet. */
@Component
@Order(0)
class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final UserService userService;
    private final ShopProperties props;

    AdminBootstrap(UserService userService, ShopProperties props) {
        this.userService = userService;
        this.props = props;
    }

    @Override
    public void run(ApplicationArguments args) {
        var admin = props.admin();
        if (admin.email() == null || admin.email().isBlank() || admin.password() == null) {
            log.warn("shop.admin.email/password not set — no admin account bootstrapped");
            return;
        }
        if (userService.ensureAdmin(admin.email(), admin.password(), admin.name())) {
            log.info("Bootstrapped admin account {}", admin.email());
        }
    }
}
