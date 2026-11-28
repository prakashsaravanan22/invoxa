package com.bbt.ecom.Invoxa;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface UserAccountRepository extends JpaRepository<UserAccount, Long> {
	Optional<UserAccount> findByPhone(String phone);

	Optional<UserAccount> findByEmailIgnoreCase(String email);

	boolean existsByPhone(String phone);
}
