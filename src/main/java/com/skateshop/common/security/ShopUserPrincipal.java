package com.skateshop.common.security;

import java.io.Serial;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** Authenticated user stored in the session (shared kernel so any module can read who is acting). Use with {@code @AuthenticationPrincipal ShopUserPrincipal me}. */
public class ShopUserPrincipal implements UserDetails {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Long id;
    private final String email;
    private final String fullName;
    private final String passwordHash;
    private final String role;
    private final boolean enabled;

    public ShopUserPrincipal(Long id, String email, String fullName, String passwordHash, String role,
                             boolean enabled) {
        this.id = id;
        this.email = email;
        this.fullName = fullName;
        this.passwordHash = passwordHash;
        this.role = role;
        this.enabled = enabled;
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getFullName() {
        return fullName;
    }

    /** First name for "สวัสดี, Jay". */
    public String getFirstName() {
        int space = fullName.indexOf(' ');
        return space > 0 ? fullName.substring(0, space) : fullName;
    }

    public boolean isAdmin() {
        return "ADMIN".equals(role);
    }

    /** Actor string for audit columns, e.g. "admin:1". */
    public String actor() {
        return role.toLowerCase() + ":" + id;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
