package com.bbt.ecom.Invoxa;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "store_orders")
public class StoreOrder {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false)
	private UserAccount user;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 24)
	private OrderStatus status = OrderStatus.AWAITING_INVOICE;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal total;

	@Column(name = "shipping_address", nullable = false, length = 500)
	private String shippingAddress;

	@Column(name = "idempotency_key", length = 120, unique = true)
	private String idempotencyKey;

	@Column(name = "invoice_email", length = 320)
	private String invoiceEmail;

	@Column(name = "invoice_number", length = 64)
	private String invoiceNumber;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
	private List<OrderLine> lines = new ArrayList<>();

	protected StoreOrder() {
	}

	public StoreOrder(UserAccount user, BigDecimal total, String shippingAddress,
			String invoiceEmail, String idempotencyKey) {
		this.user = user;
		this.total = total;
		this.shippingAddress = shippingAddress;
		this.invoiceEmail = invoiceEmail;
		this.idempotencyKey = idempotencyKey;
	}

	@PrePersist
	void setCreatedAt() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}

	public void addLine(String productName, BigDecimal unitPrice, int quantity, BigDecimal gstPercent) {
		lines.add(new OrderLine(this, productName, unitPrice, quantity, gstPercent));
	}

	public Long getId() { return id; }
	public UserAccount getUser() { return user; }
	public OrderStatus getStatus() { return status; }
	public BigDecimal getTotal() { return total; }
	public String getShippingAddress() { return shippingAddress; }
	public String getIdempotencyKey() { return idempotencyKey; }
	public String getInvoiceEmail() { return invoiceEmail; }
	public String getInvoiceNumber() { return invoiceNumber; }
	public Instant getCreatedAt() { return createdAt; }
	public List<OrderLine> getLines() { return lines; }

	public void setStatus(OrderStatus status) { this.status = status; }
	public void setTotal(BigDecimal total) { this.total = total; }
	public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber; }
}
