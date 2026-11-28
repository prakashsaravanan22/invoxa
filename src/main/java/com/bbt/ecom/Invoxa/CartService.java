package com.bbt.ecom.Invoxa;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class CartService {
	private final CartItemRepository cartItems;
	private final ProductRepository products;
	private final StoreOrderRepository orders;
	private final TaxService tax;

	CartService(CartItemRepository cartItems, ProductRepository products, StoreOrderRepository orders,
			TaxService tax) {
		this.cartItems = cartItems;
		this.products = products;
		this.orders = orders;
		this.tax = tax;
	}

	@Transactional(readOnly = true)
	CartView getCart(UserAccount user) {
		List<CartLineView> lines = cartItems.findAllByUser_IdOrderByIdAsc(user.getId()).stream()
				.filter(item -> item.getProduct().isActive())
				.map(item -> {
					Product product = item.getProduct();
					BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
					BigDecimal taxAmount = tax.taxFor(lineTotal, tax.rateFor(product));
					return new CartLineView(product.getId(), product.getName(), product.getSku(),
							product.getImageUrl(), product.getPrice(), item.getQuantity(), lineTotal, taxAmount);
				})
				.toList();
		BigDecimal subtotal = lines.stream().map(CartLineView::lineTotal)
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		BigDecimal taxTotal = lines.stream().map(CartLineView::taxAmount)
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		return new CartView(lines, subtotal, taxTotal, subtotal.add(taxTotal));
	}

	@Transactional
	void setQuantity(UserAccount user, long productId, int quantity) {
		Product product = products.findByIdAndActiveTrue(productId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
		if (quantity > product.getStock()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Only " + product.getStock() + " units of " + product.getName() + " are available");
		}
		CartItem item = cartItems.findByUser_IdAndProduct_Id(user.getId(), productId)
				.orElseGet(() -> new CartItem(user, product, quantity));
		item.setQuantity(quantity);
		cartItems.save(item);
	}

	@Transactional
	void remove(UserAccount user, long productId) {
		cartItems.findByUser_IdAndProduct_Id(user.getId(), productId)
				.ifPresent(cartItems::delete);
	}

	@Transactional
	OrderView checkout(UserAccount user, String shippingAddress, String invoiceEmail, String idempotencyKey) {
		if (idempotencyKey != null && !idempotencyKey.isBlank()) {
			StoreOrder existing = orders.findByIdempotencyKey(idempotencyKey).orElse(null);
			if (existing != null) {
				if (!existing.getUser().getId().equals(user.getId())) {
					throw new ResponseStatusException(HttpStatus.CONFLICT,
							"Idempotency key was used by another account");
				}
				return OrderView.from(existing);
			}
		}

		List<CartItem> items = cartItems.findAllByUser_IdOrderByIdAsc(user.getId()).stream()
				.sorted(Comparator.comparing(item -> item.getProduct().getId()))
				.toList();
		if (items.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Your cart is empty");
		}

		StoreOrder order = new StoreOrder(user, BigDecimal.ZERO, shippingAddress.trim(),
				blankToNull(invoiceEmail), blankToNull(idempotencyKey));
		BigDecimal total = BigDecimal.ZERO;
		for (CartItem item : items) {
			Product product = products.findActiveByIdForUpdate(item.getProduct().getId())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
							"A product in your cart is no longer available"));
			if (item.getQuantity() > product.getStock()) {
				throw new ResponseStatusException(HttpStatus.CONFLICT,
						"Not enough stock for " + product.getName());
			}
			product.setStock(product.getStock() - item.getQuantity());
			BigDecimal rate = tax.rateFor(product);
			BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
			order.addLine(product.getName(), product.getPrice(), item.getQuantity(), rate);
			total = total.add(lineTotal).add(tax.taxFor(lineTotal, rate));
		}

		order.setTotal(total);
		order = orders.save(order);
		cartItems.deleteAll(items);
		return OrderView.from(order);
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}
}
