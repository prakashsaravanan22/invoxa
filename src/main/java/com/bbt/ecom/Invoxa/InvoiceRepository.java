package com.bbt.ecom.Invoxa;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface InvoiceRepository extends JpaRepository<Invoice, Long> {
	Optional<Invoice> findByOrder_Id(Long orderId);

	boolean existsByOrder_Id(Long orderId);
}
