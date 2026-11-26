package com.bbt.ecom.Invoxa;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface ProductRepository extends JpaRepository<Product, Long> {
	List<Product> findAllByActiveTrueOrderByIdDesc();

	Optional<Product> findByIdAndActiveTrue(Long id);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select p from Product p where p.id = :id and p.active = true")
	Optional<Product> findActiveByIdForUpdate(@Param("id") Long id);
}
