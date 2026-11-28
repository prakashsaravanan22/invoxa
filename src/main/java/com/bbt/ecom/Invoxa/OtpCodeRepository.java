package com.bbt.ecom.Invoxa;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface OtpCodeRepository extends JpaRepository<OtpCode, Long> {
	Optional<OtpCode> findFirstByPhoneAndConsumedAtIsNullOrderByIdDesc(String phone);

	List<OtpCode> findByPhoneAndCreatedAtAfter(String phone, Instant since);

	List<OtpCode> findByRequestIpAndCreatedAtAfter(String requestIp, Instant since);
}
