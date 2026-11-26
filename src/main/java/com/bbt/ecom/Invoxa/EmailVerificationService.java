package com.bbt.ecom.Invoxa;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
class EmailVerificationService {
	private static final Logger log = LoggerFactory.getLogger(EmailVerificationService.class);
	private static final Duration TOKEN_TTL = Duration.ofHours(24);
	private static final Duration RESEND_COOLDOWN = Duration.ofMinutes(1);
	private static final SecureRandom RANDOM = new SecureRandom();

	private final UserAccountRepository users;
	private final EmailVerificationRepository verifications;
	private final RestClient resendClient;
	private final String apiKey;
	private final String from;
	private final String baseUrl;

	EmailVerificationService(UserAccountRepository users, EmailVerificationRepository verifications,
			RestClient.Builder restClientBuilder,
			@Value("${resend.api-key:}") String apiKey,
			@Value("${resend.from:Invoxa <onboarding@resend.dev>}") String from,
			@Value("${app.base-url:http://localhost:8080}") String baseUrl) {
		this.users = users;
		this.verifications = verifications;
		this.resendClient = restClientBuilder.baseUrl("https://api.resend.com").build();
		this.apiKey = apiKey.trim();
		this.from = from;
		this.baseUrl = baseUrl.replaceAll("/+$", "");
	}

	@Transactional
	void issue(UserAccount user, boolean resend) {
		String token = generateToken();
		String hash = hash(token);
		Instant now = Instant.now();
		EmailVerification existing = verifications.findByUser_Id(user.getId()).orElse(null);
		if (existing == null) {
			verifications.save(new EmailVerification(user, hash, now.plus(TOKEN_TTL)));
		} else {
			if (resend && now.isBefore(existing.getCreatedAt().plus(RESEND_COOLDOWN))) {
				throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
						"Please wait a minute before requesting another verification email.");
			}
			existing.rotate(hash, now.plus(TOKEN_TTL));
			verifications.save(existing);
		}
		sendVerificationEmail(user.getEmail(), token);
	}

	@Transactional
	void resend(String email) {
		users.findByEmailIgnoreCase(email.trim().toLowerCase(Locale.ROOT)).ifPresent(user -> {
			if (verifications.existsByUser_Id(user.getId())) {
				issue(user, true);
			}
		});
	}

	@Transactional
	void verify(String token) {
		if (token == null || token.isBlank()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid verification link.");
		}
		EmailVerification verification = verifications.findByTokenHash(hash(token.trim()))
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"This verification link is invalid or has already been used."));
		if (verification.getExpiresAt().isBefore(Instant.now())) {
			verifications.delete(verification);
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"This verification link has expired. Request a new one.");
		}
		verifications.delete(verification);
	}

	@Transactional(readOnly = true)
	boolean isPending(Long userId) {
		return verifications.existsByUser_Id(userId);
	}

	private void sendVerificationEmail(String email, String token) {
		String link = baseUrl + "/verify-email?token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
		if (apiKey.isEmpty()) {
			log.info("RESEND_API_KEY is not set. Verification link for {}: {}", email, link);
			return;
		}
		String html = "<p>Welcome to Invoxa. Please verify your email address to finish setting up your account.</p>"
				+ "<p><a href=\"" + link + "\">Verify my email</a></p>"
				+ "<p>This link expires in 24 hours. If you did not create an account, you can ignore this email.</p>";
		try {
			resendClient.post()
					.uri("/emails")
					.header("Authorization", "Bearer " + apiKey)
					.contentType(MediaType.APPLICATION_JSON)
					.body(Map.of("from", from, "to", List.of(email), "subject", "Verify your Invoxa email",
							"html", html))
					.retrieve()
					.toBodilessEntity();
		} catch (RestClientException cause) {
			log.warn("Could not send verification email: {}", cause.getMessage());
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
					"Unable to send the verification email. Please try again.");
		}
	}

	private static String generateToken() {
		byte[] bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	private static String hash(String token) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException cause) {
			throw new IllegalStateException("SHA-256 is unavailable", cause);
		}
	}
}
