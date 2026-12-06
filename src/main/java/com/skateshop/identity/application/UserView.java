package com.skateshop.identity.application;

import com.skateshop.identity.domain.User;
import java.time.Instant;

public record UserView(Long id, String email, String fullName, String phone, String role, Instant createdAt) {

    static UserView of(User u) {
        return new UserView(u.getId(), u.getEmail(), u.getFullName(), u.getPhone(), u.getRole().name(),
                u.getCreatedAt());
    }
}
