package com.bbt.ecom.Invoxa;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
class AdminBootstrap {
	@Bean
	ApplicationRunner bootstrapAdmin(
			UserAccountRepository users,
			PasswordEncoder passwordEncoder,
			@Value("${ADMIN_EMAIL:}") String email,
			@Value("${ADMIN_PASSWORD:}") String password) {
		return args -> provisionAdmin(users, passwordEncoder, email, password);
	}

	void provisionAdmin(UserAccountRepository users, PasswordEncoder passwordEncoder, String email, String password) {
		if (email.isBlank() && password.isBlank()) {
			return;
		}
		if (email.isBlank() || password.isBlank() || password.length() < 12
				|| password.getBytes(StandardCharsets.UTF_8).length > 72) {
			throw new IllegalStateException("Set both ADMIN_EMAIL and an ADMIN_PASSWORD of at least 12 characters "
					+ "and no more than 72 UTF-8 bytes");
		}

		String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
		UserAccount admin = users.findByEmailIgnoreCase(normalizedEmail)
				.orElseGet(() -> new UserAccount(normalizedEmail, "", "Store Admin", Role.ADMIN));
		admin.setPasswordHash(passwordEncoder.encode(password));
		admin.setRole(Role.ADMIN);
		admin.setEnabled(true);
		users.save(admin);
	}
}
