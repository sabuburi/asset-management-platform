package com.krm.ams.identity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Creates an initial ADMIN account from configuration when none exists yet.
 * Disabled when {@code app.seed-admin.email} / {@code app.seed-admin.password} are empty.
 */
@Component
public class AdminSeeder implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(AdminSeeder.class);

	private final UserRepository users;
	private final UserService userService;
	private final String email;
	private final String password;
	private final String fullName;

	public AdminSeeder(UserRepository users, UserService userService,
			@Value("${app.seed-admin.email:}") String email,
			@Value("${app.seed-admin.password:}") String password,
			@Value("${app.seed-admin.full-name:MakerSpace Admin}") String fullName) {
		this.users = users;
		this.userService = userService;
		this.email = email;
		this.password = password;
		this.fullName = fullName;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (email.isBlank() || password.isBlank()) {
			log.info("Admin seeding skipped (app.seed-admin.email/password not configured)");
			return;
		}
		if (users.existsByEmailIgnoreCase(email.trim())) {
			log.info("Admin account '{}' already exists; skipping seed", email.trim());
			return;
		}
		if (password.length() < UserService.MIN_PASSWORD_LENGTH) {
			log.warn("Admin seeding skipped: app.seed-admin.password must be at least {} characters",
					UserService.MIN_PASSWORD_LENGTH);
			return;
		}
		userService.createUser(email, password, fullName, Role.ADMIN, null);
		log.info("Seeded initial admin account '{}'", email.trim().toLowerCase(java.util.Locale.ROOT));
	}

}
