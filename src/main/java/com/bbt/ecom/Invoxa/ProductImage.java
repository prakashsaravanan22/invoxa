package com.bbt.ecom.Invoxa;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

@Entity
@Table(name = "product_images")
class ProductImage {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "product_id", nullable = false, unique = true)
	private Product product;

	@Column(name = "content_type", nullable = false, length = 100)
	private String contentType;

	@Column(name = "data", nullable = false)
	private byte[] data;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	protected ProductImage() {
	}

	ProductImage(Product product, String contentType, byte[] data) {
		this.product = product;
		this.contentType = contentType;
		this.data = data;
	}

	@PrePersist
	@PreUpdate
	void touch() {
		updatedAt = Instant.now();
	}

	Long getId() { return id; }
	Product getProduct() { return product; }
	String getContentType() { return contentType; }
	byte[] getData() { return data; }
	Instant getUpdatedAt() { return updatedAt; }
	void setData(byte[] data) { this.data = data; }
	void setContentType(String contentType) { this.contentType = contentType; }
}
