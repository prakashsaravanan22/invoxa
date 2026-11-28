package com.bbt.ecom.Invoxa;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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

	@Query("select p from Product p where p.active = true "
			+ "and (:category is null or p.category = :category)")
	Page<Product> searchActive(@Param("category") String category, Pageable pageable);

	@Query("select p from Product p where p.active = true "
			+ "and (lower(p.name) like :search or lower(p.category) like :search "
			+ "or lower(p.sku) like :search) "
			+ "and (:category is null or p.category = :category)")
	Page<Product> searchActive(@Param("search") String search, @Param("category") String category,
			Pageable pageable);

	List<Product> findAllByActiveTrueAndCategory(String category);

	@Query("select distinct p.category from Product p where p.active = true and p.category is not null order by p.category")
	List<String> findActiveCategories();
}
