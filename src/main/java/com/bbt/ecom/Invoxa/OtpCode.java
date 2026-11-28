package com.bbt.ecom.Invoxa;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "otp_codes")
class OtpCode {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 20)
	private String phone;

	@Column(name = "code_hash", nullable = false, length = 64)
	private String codeHash;

	@Column(name = "expires_at", nullable = false)
	private Instant expiresAt;

	@Column(nullable = false)
	private int attempts;

	@Column(name = "consumed_at")
	private Instant consumedAt;

	@Column(name = "request_ip", length = 64)
	private String requestIp;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	protected OtpCode() {
	}

	OtpCode(String phone, String codeHash, Instant expiresAt, String requestIp) {
		this.phone = phone;
		this.codeHash = codeHash;
		this.expiresAt = expiresAt;
		this.requestIp = requestIp;
	}

	@PrePersist
	void setCreatedAt() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}

	Long getId() { return id; }
	String getPhone() { return phone; }
	String getCodeHash() { return codeHash; }
	Instant getExpiresAt() { return expiresAt; }
	int getAttempts() { return attempts; }
	Instant getConsumedAt() { return consumedAt; }
	Instant getCreatedAt() { return createdAt; }
	String getRequestIp() { return requestIp; }

	void incrementAttempts() { this.attempts++; }
	void consume() { this.consumedAt = Instant.now(); }
}
