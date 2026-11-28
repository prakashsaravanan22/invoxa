package com.bbt.ecom.Invoxa;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class OtpService {
	private static final Duration TTL = Duration.ofMinutes(5);
	private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
	private static final int MAX_PER_PHONE_HOUR = 5;
	private static final int MAX_PER_IP_DAY = 10;
	private static final int MAX_ATTEMPTS = 5;
	private static final SecureRandom RANDOM = new SecureRandom();

	private final OtpCodeRepository codes;
	private final NotificationSender notifications;
	private final String defaultCountryCode;
	private final String demoOtp;

	OtpService(OtpCodeRepository codes, NotificationSender notifications,
			@Value("${app.default-country-code:+91}") String defaultCountryCode,
			@Value("${app.demo-otp:}") String demoOtp) {
		this.codes = codes;
		this.notifications = notifications;
		this.defaultCountryCode = PhoneUtil.defaultCountryCode(defaultCountryCode);
		this.demoOtp = demoOtp == null ? "" : demoOtp.trim();
	}

	String normalizePhone(String rawPhone) {
		return PhoneUtil.normalize(rawPhone, defaultCountryCode);
	}

	@Transactional
	void request(String rawPhone, String requestIp, boolean resend) {
		String phone = PhoneUtil.normalize(rawPhone, defaultCountryCode);
		Instant now = Instant.now();

		List<OtpCode> phoneRequests = codes.findByPhoneAndCreatedAtAfter(phone, now.minus(Duration.ofHours(1)));
		if (phoneRequests.size() >= MAX_PER_PHONE_HOUR) {
			throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
					"Too many OTP requests for this number. Try again later.");
		}
		if (requestIp != null && !requestIp.isBlank()) {
			List<OtpCode> ipRequests = codes.findByRequestIpAndCreatedAtAfter(requestIp, now.minus(Duration.ofDays(1)));
			if (ipRequests.size() >= MAX_PER_IP_DAY) {
				throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
						"Too many OTP requests. Try again later.");
			}
		}
		if (resend) {
			codes.findFirstByPhoneAndConsumedAtIsNullOrderByIdDesc(phone).ifPresent(previous -> {
				if (previous.getCreatedAt().plus(RESEND_COOLDOWN).isAfter(now)) {
					throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
							"Please wait a minute before requesting another OTP.");
				}
			});
		}

		String code = demoOtp.matches("\\d{4,6}") ? demoOtp : generateCode();
		codes.save(new OtpCode(phone, hash(code), now.plus(TTL), requestIp));
		notifications.sendOtp(phone, code);
	}

	@Transactional
	void verify(String rawPhone, String rawCode) {
		String phone = PhoneUtil.normalize(rawPhone, defaultCountryCode);
		if (rawCode == null || !rawCode.trim().matches("\\d{4,6}")) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter the OTP you received.");
		}
		OtpCode latest = codes.findFirstByPhoneAndConsumedAtIsNullOrderByIdDesc(phone)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"Request an OTP before verifying."));
		if (latest.getExpiresAt().isBefore(Instant.now())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This OTP expired. Request a new one.");
		}
		if (latest.getAttempts() >= MAX_ATTEMPTS) {
			throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
					"Too many incorrect attempts. Request a new OTP.");
		}
		if (!constantTimeEquals(hash(rawCode.trim()), latest.getCodeHash())) {
			latest.incrementAttempts();
			codes.save(latest);
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Incorrect OTP.");
		}
		latest.consume();
		codes.save(latest);
	}

	private static String generateCode() {
		int value = RANDOM.nextInt(1_000_000);
		return String.format("%06d", value);
	}

	private static String hash(String value) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256")
					.digest(value.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException cause) {
			throw new IllegalStateException("SHA-256 is unavailable", cause);
		}
	}

	private static boolean constantTimeEquals(String left, String right) {
		return MessageDigest.isEqual(left.getBytes(StandardCharsets.UTF_8),
				right.getBytes(StandardCharsets.UTF_8));
	}
}
