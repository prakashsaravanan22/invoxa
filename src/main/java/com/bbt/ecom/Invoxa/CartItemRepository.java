package com.bbt.ecom.Invoxa;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface CartItemRepository extends JpaRepository<CartItem, Long> {
	List<CartItem> findAllByUser_IdOrderByIdAsc(Long userId);

	Optional<CartItem> findByUser_IdAndProduct_Id(Long userId, Long productId);

	void deleteByUser_Id(Long userId);

	void deleteByProduct_Id(Long productId);
}
