package com.bbt.ecom.Invoxa;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/orders")
class OrderController {
	private final OrderService orders;

	OrderController(OrderService orders) {
		this.orders = orders;
	}

	@GetMapping
	List<OrderView> listMine(@AuthenticationPrincipal UserAccount user) {
		return orders.listMine(user);
	}

	@PostMapping
	OrderView checkout(@AuthenticationPrincipal UserAccount user, @Valid @RequestBody CheckoutRequest request) {
		return orders.checkout(user, request.shippingAddress());
	}
}
