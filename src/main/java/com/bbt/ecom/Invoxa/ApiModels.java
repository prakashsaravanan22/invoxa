package com.bbt.ecom.Invoxa;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record ProductRequest(
		@NotBlank @Size(max = 160) String name,
		@NotBlank @Size(max = 4000) String description,
		@NotNull @DecimalMin(value = "0.01") @Digits(integer = 10, fraction = 2) BigDecimal price,
		@Min(0) int stock) {
}

record RegisterRequest(
		@NotBlank @Email @Size(max = 320) String email,
		@NotBlank @Size(min = 8, max = 72) String password,
		@NotBlank @Size(max = 120) String displayName) {
}

record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
}

record VerifyEmailRequest(@NotBlank String token) {
}

record ResendVerificationRequest(@NotBlank @Email @Size(max = 320) String email) {
}

record ProfileUpdateRequest(
		@NotBlank @Size(max = 120) String displayName,
		@Size(min = 8, max = 72) String newPassword) {
}

record AdminUserRequest(
		@NotBlank @Email @Size(max = 320) String email,
		@NotBlank @Size(min = 8, max = 72) String password,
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

record CheckoutRequest(@NotBlank @Size(max = 500) String shippingAddress) {
}

record OrderStatusRequest(@NotNull OrderStatus status) {
}

record UserView(Long id, String email, String displayName, Role role, boolean enabled, Instant createdAt) {
	static UserView from(UserAccount user) {
		return new UserView(user.getId(), user.getEmail(), user.getDisplayName(), user.getRole(),
				user.isEnabled(), user.getCreatedAt());
	}
}

record ProductView(Long id, String name, String description, BigDecimal price, int stock, boolean active) {
	static ProductView from(Product product) {
		return new ProductView(product.getId(), product.getName(), product.getDescription(), product.getPrice(),
				product.getStock(), product.isActive());
	}
}

record CartLineView(Long productId, String name, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {
}

record CartView(List<CartLineView> items, BigDecimal total) {
}

record OrderLineView(String productName, BigDecimal unitPrice, int quantity, BigDecimal lineTotal) {
	static OrderLineView from(OrderLine line) {
		return new OrderLineView(line.getProductName(), line.getUnitPrice(), line.getQuantity(),
				line.getUnitPrice().multiply(BigDecimal.valueOf(line.getQuantity())));
	}
}

record OrderView(Long id, Long customerId, String customerEmail, OrderStatus status, BigDecimal total,
		String shippingAddress, Instant createdAt, List<OrderLineView> items) {
	static OrderView from(StoreOrder order) {
		return new OrderView(order.getId(), order.getUser().getId(), order.getUser().getEmail(), order.getStatus(),
				order.getTotal(), order.getShippingAddress(), order.getCreatedAt(),
				order.getLines().stream().map(OrderLineView::from).toList());
	}
}
