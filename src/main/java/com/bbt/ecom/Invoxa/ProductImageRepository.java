package com.bbt.ecom.Invoxa;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

interface ProductImageRepository extends JpaRepository<ProductImage, Long> {
	Optional<ProductImage> findByProduct_Id(Long productId);

	void deleteByProduct_Id(Long productId);
}
