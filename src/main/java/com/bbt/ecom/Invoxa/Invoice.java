package com.bbt.ecom.Invoxa;

import java.math.BigDecimal;
import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "invoices")
class Invoice {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "order_id", nullable = false, unique = true)
	private StoreOrder order;

	@Column(name = "invoice_number", nullable = false, unique = true, length = 64)
	private String invoiceNumber;

	@Column(name = "issued_at", nullable = false, updatable = false)
	private Instant issuedAt;

	@Column(name = "issued_by", length = 120)
	private String issuedBy;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal subtotal;

	@Column(name = "gst_percent", nullable = false, precision = 5, scale = 2)
	private BigDecimal gstPercent;

	@Column(name = "gst_amount", nullable = false, precision = 12, scale = 2)
	private BigDecimal gstAmount;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal total;

	protected Invoice() {
	}

	Invoice(StoreOrder order, String invoiceNumber, String issuedBy, BigDecimal subtotal,
			BigDecimal gstPercent, BigDecimal gstAmount, BigDecimal total) {
		this.order = order;
		this.invoiceNumber = invoiceNumber;
		this.issuedBy = issuedBy;
		this.subtotal = subtotal;
		this.gstPercent = gstPercent;
		this.gstAmount = gstAmount;
		this.total = total;
	}

	@PrePersist
	void setIssuedAt() {
		if (issuedAt == null) {
			issuedAt = Instant.now();
		}
	}

	Long getId() { return id; }
	StoreOrder getOrder() { return order; }
	String getInvoiceNumber() { return invoiceNumber; }
	Instant getIssuedAt() { return issuedAt; }
	String getIssuedBy() { return issuedBy; }
	BigDecimal getSubtotal() { return subtotal; }
	BigDecimal getGstPercent() { return gstPercent; }
	BigDecimal getGstAmount() { return gstAmount; }
	BigDecimal getTotal() { return total; }
}
