package com.bbt.ecom.Invoxa;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "order_lines")
public class OrderLine {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "order_id", nullable = false)
	private StoreOrder order;

	@Column(nullable = false, length = 160)
	private String productName;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal unitPrice;

	@Column(nullable = false)
	private int quantity;

	/** Effective GST percentage captured when the order was placed. */
	@Column(name = "gst_percent", nullable = false, precision = 5, scale = 2)
	private BigDecimal gstPercent;

	protected OrderLine() {
	}

	public OrderLine(StoreOrder order, String productName, BigDecimal unitPrice, int quantity,
			BigDecimal gstPercent) {
		this.order = order;
		this.productName = productName;
		this.unitPrice = unitPrice;
		this.quantity = quantity;
		this.gstPercent = gstPercent;
	}

	public String getProductName() {
		return productName;
	}

	public BigDecimal getUnitPrice() {
		return unitPrice;
	}

	public int getQuantity() {
		return quantity;
	}

	public BigDecimal getGstPercent() {
		return gstPercent;
	}
}
