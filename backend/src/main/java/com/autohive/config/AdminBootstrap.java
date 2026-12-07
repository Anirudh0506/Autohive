package com.autohive.config;

import com.autohive.common.util.PhoneNumbers;
import com.autohive.users.domain.Role;
import com.autohive.users.domain.User;
import com.autohive.users.domain.UserProfile;
import com.autohive.users.repo.UserRepository;
import java.time.Clock;
import java.util.EnumSet;
import java.util.Locale;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Creates the first administrator from configuration. Does nothing unless all three bootstrap values are set. */
@Slf4j
@Component
public class AdminBootstrap implements ApplicationRunner {

    private final AppProperties props;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public AdminBootstrap(AppProperties props, UserRepository users, PasswordEncoder encoder, Clock clock) {
        this.props = props;
        this.users = users;
        this.encoder = encoder;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        var b = props.bootstrap();
        if (!b.enabled()) {
            return;
        }
        String email = b.adminEmail().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) {
            return;
        }
        String phone = PhoneNumbers.normalize(b.adminPhone())
                .orElseThrow(() -> new IllegalStateException("BOOTSTRAP_ADMIN_PHONE is not a valid Indian mobile number"));
        User u = new User();
        u.setEmail(email);
        u.setPhone(phone);
        u.setPasswordHash(encoder.encode(b.adminPassword()));
        u.setRoles(EnumSet.of(Role.CUSTOMER, Role.ADMIN));
        u.setEmailVerifiedAt(clock.instant());
        u.setPhoneVerifiedAt(clock.instant());
        UserProfile p = new UserProfile();
        p.setUser(u);
        p.setFullName("AutoHive Admin");
        u.setProfile(p);
        users.save(u);
        log.warn("Bootstrap administrator created: {}", email);
    }
}
