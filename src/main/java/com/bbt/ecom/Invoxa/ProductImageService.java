package com.bbt.ecom.Invoxa;

import java.util.Locale;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
class ProductImageService {
	private static final long MAX_BYTES = 2 * 1024 * 1024;
	private static final Set<String> ALLOWED = Set.of("image/png", "image/jpeg", "image/webp");

	private final ProductRepository products;
	private final ProductImageRepository images;

	ProductImageService(ProductRepository products, ProductImageRepository images) {
		this.products = products;
		this.images = images;
	}

	@Transactional
	void save(long productId, MultipartFile file) {
		Product product = products.findById(productId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
		String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);
		if (!ALLOWED.contains(contentType)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload a PNG, JPG or WEBP image");
		}
		try {
			byte[] bytes = file.getBytes();
			if (bytes.length == 0 || bytes.length > MAX_BYTES) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image must be between 1 byte and 2 MB");
			}
			ProductImage existing = images.findByProduct_Id(productId).orElse(null);
			if (existing == null) {
				images.save(new ProductImage(product, contentType, bytes));
			} else {
				existing.setData(bytes);
				existing.setContentType(contentType);
				images.save(existing);
			}
			product.setImageUrl("/api/products/" + productId + "/image");
		} catch (ResponseStatusException cause) {
			throw cause;
		} catch (Exception cause) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read the uploaded image");
		}
	}

	@Transactional(readOnly = true)
	ProductImage load(long productId) {
		return images.findByProduct_Id(productId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Image not found"));
	}
}
