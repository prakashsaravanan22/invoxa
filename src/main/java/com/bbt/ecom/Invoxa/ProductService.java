package com.bbt.ecom.Invoxa;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class ProductService {
	private final ProductRepository products;
	private final CartItemRepository cartItems;

	ProductService(ProductRepository products, CartItemRepository cartItems) {
		this.products = products;
		this.cartItems = cartItems;
	}

	@Transactional(readOnly = true)
	List<ProductView> listActive() {
		return products.findAllByActiveTrueOrderByIdDesc().stream().map(ProductView::from).toList();
	}

	@Transactional(readOnly = true)
	List<ProductView> listAll() {
		return products.findAll().stream().map(ProductView::from).toList();
	}

	@Transactional
	ProductView create(ProductRequest request) {
		return ProductView.from(products.save(new Product(request.name().trim(), request.description().trim(),
				request.price(), request.stock())));
	}

	@Transactional
	ProductView update(long id, ProductRequest request) {
		Product product = products.findActiveByIdForUpdate(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
		product.setName(request.name().trim());
		product.setDescription(request.description().trim());
		product.setPrice(request.price());
		product.setStock(request.stock());
		return ProductView.from(product);
	}

	@Transactional
	void delete(long id) {
		Product product = products.findActiveByIdForUpdate(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
		cartItems.deleteByProduct_Id(id);
		product.setActive(false);
	}
}
