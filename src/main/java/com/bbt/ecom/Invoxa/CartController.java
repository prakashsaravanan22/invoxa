package com.bbt.ecom.Invoxa;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/cart")
class CartController {
	private final CartService cart;

	CartController(CartService cart) {
		this.cart = cart;
	}

	@GetMapping
	CartView getCart(@AuthenticationPrincipal UserAccount user) {
		return cart.getCart(user);
	}

	@PutMapping("/items/{productId}")
	CartView setQuantity(@AuthenticationPrincipal UserAccount user, @PathVariable long productId,
			@Valid @RequestBody CartQuantityRequest request) {
		cart.setQuantity(user, productId, request.quantity());
		return cart.getCart(user);
	}

	@DeleteMapping("/items/{productId}")
	CartView remove(@AuthenticationPrincipal UserAccount user, @PathVariable long productId) {
		cart.remove(user, productId);
		return cart.getCart(user);
	}
}
