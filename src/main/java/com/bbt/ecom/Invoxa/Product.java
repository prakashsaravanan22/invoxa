package com.bbt.ecom.Invoxa;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "products")
public class Product {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 160)
	private String name;

	@Column(nullable = false, length = 4000)
	private String description;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal price;

	@Column(nullable = false)
	private int stock;

	@Column(nullable = false)
	private boolean active = true;

	@Column(length = 80)
	private String sku;

	@Column(length = 120)
	private String category;

	@Column(name = "image_url", length = 500)
	private String imageUrl;

	/** Null means use the store-wide default percentage. */
	@Column(name = "gst_percent", precision = 5, scale = 2)
	private BigDecimal gstPercent;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Version
	private long version;

	protected Product() {
	}

	public Product(String name, String description, BigDecimal price, int stock,
			String sku, String category, String imageUrl, BigDecimal gstPercent) {
		this.name = name;
		this.description = description;
		this.price = price;
		this.stock = stock;
		this.sku = sku;
		this.category = category;
		this.imageUrl = imageUrl;
		this.gstPercent = gstPercent;
	}

	@PrePersist
	void setCreatedAt() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}

	public Long getId() { return id; }
	public String getName() { return name; }
	public String getDescription() { return description; }
	public BigDecimal getPrice() { return price; }
	public int getStock() { return stock; }
	public boolean isActive() { return active; }
	public String getSku() { return sku; }
	public String getCategory() { return category; }
	public String getImageUrl() { return imageUrl; }
	public BigDecimal getGstPercent() { return gstPercent; }

	public void setName(String name) { this.name = name; }
	public void setDescription(String description) { this.description = description; }
	public void setPrice(BigDecimal price) { this.price = price; }
	public void setStock(int stock) { this.stock = stock; }
	public void setActive(boolean active) { this.active = active; }
	public void setSku(String sku) { this.sku = sku; }
	public void setCategory(String category) { this.category = category; }
	public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
	public void setGstPercent(BigDecimal gstPercent) { this.gstPercent = gstPercent; }
}
