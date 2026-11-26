package com.bbt.ecom.Invoxa;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

interface StoreOrderRepository extends JpaRepository<StoreOrder, Long> {
	List<StoreOrder> findAllByUser_IdOrderByCreatedAtDesc(Long userId);

	List<StoreOrder> findAllByOrderByCreatedAtDesc();
}
