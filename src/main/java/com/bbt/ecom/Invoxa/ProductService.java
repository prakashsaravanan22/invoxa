package com.bbt.ecom.Invoxa;

import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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
	ProductPageView listActive(int page, int size, String search, String category) {
		String searchTerm = search == null || search.isBlank() ? null
				: "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
		String categoryTerm = category == null || category.isBlank() ? null : category.trim();
		PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
				Sort.by(Sort.Direction.DESC, "id"));
		Page<Product> result = searchTerm == null
				? products.searchActive(categoryTerm, pageable)
				: products.searchActive(searchTerm, categoryTerm, pageable);
		List<ProductView> items = result.getContent().stream().map(ProductView::from).toList();
		return new ProductPageView(items, result.getTotalElements(), result.getTotalPages(),
				result.getNumber());
	}

	@Transactional(readOnly = true)
	List<String> listCategories() {
		return products.findActiveCategories();
	}

	@Transactional(readOnly = true)
	List<ProductView> listAll() {
		return products.findAll().stream().map(ProductView::from).toList();
	}

	@Transactional
	ProductView create(ProductRequest request) {
		Product product = new Product(request.name().trim(), request.description().trim(),
				request.price(), request.stock(), trimToNull(request.sku()), trimToNull(request.category()),
				trimToNull(request.imageUrl()), request.gstPercent());
		return ProductView.from(products.save(product));
	}

	@Transactional
	ProductView update(long id, ProductRequest request) {
		Product product = products.findActiveByIdForUpdate(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
		product.setName(request.name().trim());
		product.setDescription(request.description().trim());
		product.setPrice(request.price());
		product.setStock(request.stock());
		product.setSku(trimToNull(request.sku()));
		product.setCategory(trimToNull(request.category()));
		product.setImageUrl(trimToNull(request.imageUrl()));
		product.setGstPercent(request.gstPercent());
		return ProductView.from(product);
	}

	@Transactional
	void delete(long id) {
		Product product = products.findActiveByIdForUpdate(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
		cartItems.deleteByProduct_Id(id);
		product.setActive(false);
	}

	private static String trimToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}
}
