package com.bbt.ecom.Invoxa;

import java.nio.charset.StandardCharsets;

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
			OtpService otp,
			@Value("${ADMIN_PHONE:}") String phone,
			@Value("${ADMIN_PASSWORD:}") String password,
			@Value("${ADMIN_EMAIL:}") String email) {
		return args -> provisionAdmin(users, passwordEncoder, otp, phone, password, email);
	}

	void provisionAdmin(UserAccountRepository users, PasswordEncoder passwordEncoder, OtpService otp,
			String phone, String password, String email) {
		if ((phone == null || phone.isBlank()) && (password == null || password.isBlank())) {
			return;
		}
		if (phone == null || phone.isBlank() || password == null || password.isBlank()
				|| password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
			throw new IllegalStateException("Set both ADMIN_PHONE and an ADMIN_PASSWORD of at least 12 characters "
					+ "and no more than 72 UTF-8 bytes");
		}
		String normalizedPhone = otp.normalizePhone(phone);
		UserAccount admin = users.findByPhone(normalizedPhone)
				.orElseGet(() -> new UserAccount(normalizedPhone, null, "Store Admin", Role.ADMIN, null));
		admin.setPasswordHash(passwordEncoder.encode(password));
		admin.setRole(Role.ADMIN);
		admin.setEnabled(true);
		if (email != null && !email.isBlank()) {
			admin.setEmail(email.trim().toLowerCase());
		}
		users.save(admin);
	}
}
