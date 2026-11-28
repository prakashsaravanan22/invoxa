package com.bbt.ecom.Invoxa;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

record ProductRequest(
		@NotBlank @Size(max = 160) String name,
		@NotBlank @Size(max = 4000) String description,
		@NotNull @DecimalMin(value = "0.01") @Digits(integer = 10, fraction = 2) BigDecimal price,
		@Min(0) int stock,
		@Size(max = 80) String sku,
		@Size(max = 120) String category,
		@Size(max = 500) String imageUrl,
		@DecimalMin("0") @DecimalMax("100") @Digits(integer = 3, fraction = 2) BigDecimal gstPercent) {
}

record OtpRequest(@NotBlank @Size(max = 20) String phone) {
}

record OtpVerifyRequest(
		@NotBlank @Size(max = 20) String phone,
		@NotBlank @Pattern(regexp = "\\d{4,6}") String code) {
}

record AdminLoginRequest(
		@NotBlank @Size(max = 20) String phone,
		@NotBlank @Size(max = 72) String password) {
}

record ProfileUpdateRequest(
		@Size(max = 120) String displayName,
		@Email @Size(max = 320) String email) {
}

record AdminUserRequest(
		@NotBlank @Size(max = 20) String phone,
		@Size(max = 72) String password,
		@NotBlank @Size(max = 120) String displayName,
		@NotNull Role role) {
}

record UserUpdateRequest(
		@NotBlank @Size(max = 120) String displayName,
		@NotNull Role role,
		boolean enabled) {
}

record CartQuantityRequest(@Min(1) int quantity) {
}

record CheckoutRequest(
		@NotBlank @Size(max = 500) String shippingAddress,
		@Email @Size(max = 320) String invoiceEmail) {
}

record OrderStatusRequest(@NotNull OrderStatus status) {
}

record CsrfView(String token) {
}

record UserView(Long id, String phone, String email, String displayName, Role role,
		boolean enabled, Instant createdAt) {
	static UserView from(UserAccount user) {
		return new UserView(user.getId(), user.getPhone(), user.getEmail(), user.getDisplayName(),
				user.getRole(), user.isEnabled(), user.getCreatedAt());
	}
}

record ProductView(Long id, String name, String description, String sku, String category,
		String imageUrl, BigDecimal price, int stock, BigDecimal gstPercent, boolean active) {
	static ProductView from(Product product) {
		return new ProductView(product.getId(), product.getName(), product.getDescription(),
				product.getSku(), product.getCategory(), product.getImageUrl(), product.getPrice(),
				product.getStock(), product.getGstPercent(), product.isActive());
	}
}

record ProductPageView(List<ProductView> items, long totalElements, int totalPages, int currentPage) {
}

record CartLineView(Long productId, String name, String sku, String imageUrl,
		BigDecimal unitPrice, int quantity, BigDecimal lineTotal, BigDecimal taxAmount) {
}

record CartView(List<CartLineView> items, BigDecimal subtotal, BigDecimal taxTotal, BigDecimal total) {
}

record OrderLineView(String productName, BigDecimal unitPrice, int quantity, BigDecimal lineTotal,
		BigDecimal gstPercent, BigDecimal taxAmount) {
	static OrderLineView from(OrderLine line) {
		BigDecimal lineTotal = line.getUnitPrice().multiply(BigDecimal.valueOf(line.getQuantity()));
		return new OrderLineView(line.getProductName(), line.getUnitPrice(), line.getQuantity(),
				lineTotal, TaxMath.normalize(line.getGstPercent()),
				TaxMath.amount(lineTotal, line.getGstPercent()));
	}
}

record OrderView(Long id, Long customerId, String customerPhone, OrderStatus status,
		BigDecimal total, String shippingAddress, Instant createdAt,
		String invoiceNumber, List<OrderLineView> items) {
	static OrderView from(StoreOrder order) {
		return new OrderView(order.getId(), order.getUser().getId(), order.getUser().getPhone(),
				order.getStatus(), order.getTotal(), order.getShippingAddress(), order.getCreatedAt(),
				order.getInvoiceNumber(), order.getLines().stream().map(OrderLineView::from).toList());
	}
}

record InvoiceView(Long id, Long orderId, String invoiceNumber, BigDecimal subtotal,
		BigDecimal gstPercent, BigDecimal gstAmount, BigDecimal total, Instant issuedAt) {
	static InvoiceView from(Invoice invoice) {
		return new InvoiceView(invoice.getId(), invoice.getOrder().getId(), invoice.getInvoiceNumber(),
				invoice.getSubtotal(), invoice.getGstPercent(), invoice.getGstAmount(),
				invoice.getTotal(), invoice.getIssuedAt());
	}
}

record PublicConfigView(String appName, String logoUrl, String orgName, String address,
		String phone, String email, boolean gstEnabled, BigDecimal gstPercent,
		List<String> gstOptions, List<String> categoryOptions, String invoicePrefix, String currency) {
}
