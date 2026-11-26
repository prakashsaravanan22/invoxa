package com.bbt.ecom.Invoxa;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface EmailVerificationRepository extends JpaRepository<EmailVerification, Long> {
	Optional<EmailVerification> findByUser_Id(Long userId);

	Optional<EmailVerification> findByTokenHash(String tokenHash);

	boolean existsByUser_Id(Long userId);

	void deleteByUser_Id(Long userId);
}
