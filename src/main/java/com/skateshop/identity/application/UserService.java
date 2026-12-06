package com.skateshop.identity.application;

import com.skateshop.common.error.DomainException;
import com.skateshop.common.error.NotFoundException;
import com.skateshop.common.security.ShopUserPrincipal;
import com.skateshop.identity.domain.Role;
import com.skateshop.identity.domain.User;
import com.skateshop.identity.infra.UserRepository;
import java.time.Clock;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService implements UserDetailsService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public UserService(UserRepository users, PasswordEncoder passwordEncoder, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    /** FR-IDN-01 */
    @Transactional
    public UserView register(RegistrationForm form) {
        String email = User.normalizeEmail(form.getEmail());
        if (users.existsByEmail(email)) {
            throw new DomainException("error.emailTaken");
        }
        User user = users.save(User.customer(email, passwordEncoder.encode(form.getPassword()), form.getFullName(),
                Instant.now(clock)));
        return UserView.of(user);
    }

    /** FR-IDN-05: first admin comes from configuration. Returns true when created. */
    @Transactional
    public boolean ensureAdmin(String email, String rawPassword, String fullName) {
        String normalized = User.normalizeEmail(email);
        if (users.existsByEmail(normalized)) {
            return false;
        }
        users.save(User.admin(normalized, passwordEncoder.encode(rawPassword), fullName, Instant.now(clock)));
        return true;
    }

    @Transactional(readOnly = true)
    @Override
    public UserDetails loadUserByUsername(String email) {
        return users.findByEmail(User.normalizeEmail(email))
                .map(u -> new ShopUserPrincipal(u.getId(), u.getEmail(), u.getFullName(), u.getPasswordHash(),
                        u.getRole().name(), u.isEnabled()))
                .orElseThrow(() -> new UsernameNotFoundException("Unknown user"));
    }

    @Transactional(readOnly = true)
    public UserView get(Long userId) {
        return users.findById(userId).map(UserView::of).orElseThrow(() -> new NotFoundException("user"));
    }

    /** FR-IDN-04 */
    @Transactional
    public void updateProfile(Long userId, String fullName, String phone) {
        users.findById(userId).orElseThrow(() -> new NotFoundException("user")).updateProfile(fullName, phone);
    }

    /** FR-IDN-04 */
    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        User user = users.findById(userId).orElseThrow(() -> new NotFoundException("user"));
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new DomainException("error.password.current");
        }
        user.changePassword(passwordEncoder.encode(newPassword));
    }

    @Transactional(readOnly = true)
    public Page<UserView> customers(Pageable pageable) {
        return users.findByRoleOrderByCreatedAtDesc(Role.CUSTOMER, pageable).map(UserView::of);
    }
}
