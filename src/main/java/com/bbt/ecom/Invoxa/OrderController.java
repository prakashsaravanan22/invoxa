package com.bbt.ecom.Invoxa;

import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/orders")
class OrderController {
	private final OrderService orders;
	private final CartService cart;
	private final InvoiceService invoices;

	OrderController(OrderService orders, CartService cart, InvoiceService invoices) {
		this.orders = orders;
		this.cart = cart;
		this.invoices = invoices;
	}

	@GetMapping
	List<OrderView> listMine(@AuthenticationPrincipal UserAccount user) {
		return orders.listMine(user);
	}

	@PostMapping
	OrderView checkout(@AuthenticationPrincipal UserAccount user,
			@Valid @RequestBody CheckoutRequest request,
			@RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
		return cart.checkout(user, request.shippingAddress(), request.invoiceEmail(), idempotencyKey);
	}

	@GetMapping("/{id}/invoice")
	ResponseEntity<byte[]> invoice(@AuthenticationPrincipal UserAccount user, @PathVariable long id) {
		StoreOrder order = orders.require(id);
		boolean owner = order.getUser().getId().equals(user.getId());
		if (!owner && user.getRole() != Role.ADMIN) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot access this invoice");
		}
		byte[] pdf = invoices.pdfForOrder(id);
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION,
						"attachment; filename=\"" + order.getInvoiceNumber() + ".pdf\"")
				.contentType(MediaType.APPLICATION_PDF)
				.body(pdf);
	}
}
