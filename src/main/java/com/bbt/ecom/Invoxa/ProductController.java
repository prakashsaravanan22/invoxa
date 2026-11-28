package com.bbt.ecom.Invoxa;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
class ProductController {
	private final ProductService products;
	private final ProductImageService images;

	ProductController(ProductService products, ProductImageService images) {
		this.products = products;
		this.images = images;
	}

	@GetMapping
	ProductPageView listProducts(
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "24") int size,
			@RequestParam(required = false) String search,
			@RequestParam(required = false) String category) {
		return products.listActive(page, size, search, category);
	}

	@GetMapping("/categories")
	List<String> categories() {
		return products.listCategories();
	}

	@GetMapping("/{id}/image")
	ResponseEntity<byte[]> image(@PathVariable long id) {
		ProductImage image = images.load(id);
		return ResponseEntity.ok()
				.header(HttpHeaders.CACHE_CONTROL, "public, max-age=86400")
				.contentType(MediaType.parseMediaType(image.getContentType()))
				.body(image.getData());
	}
}
