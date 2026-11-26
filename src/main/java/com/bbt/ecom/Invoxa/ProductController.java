package com.bbt.ecom.Invoxa;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
class ProductController {
	private final ProductService products;

	ProductController(ProductService products) {
		this.products = products;
	}

	@GetMapping
	List<ProductView> listProducts() {
		return products.listActive();
	}
}
