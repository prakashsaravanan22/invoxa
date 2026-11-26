package com.bbt.ecom.Invoxa;

import java.util.List;
import java.util.Locale;
import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin")
class AdminController {
	private final ProductService products;
	private final UserAccountRepository users;
	private final CartItemRepository cartItems;
	private final OrderService orders;
	private final PasswordEncoder passwordEncoder;

	AdminController(ProductService products, UserAccountRepository users, CartItemRepository cartItems,
			OrderService orders, PasswordEncoder passwordEncoder) {
		this.products = products;
		this.users = users;
		this.cartItems = cartItems;
		this.orders = orders;
		this.passwordEncoder = passwordEncoder;
	}

	@GetMapping("/products")
	List<ProductView> listProducts() {
		return products.listAll();
	}

	@PostMapping("/products")
	ProductView createProduct(@Valid @RequestBody ProductRequest request) {
		return products.create(request);
	}

	@PutMapping("/products/{id}")
	ProductView updateProduct(@PathVariable long id, @Valid @RequestBody ProductRequest request) {
		return products.update(id, request);
	}

	@DeleteMapping("/products/{id}")
	void deleteProduct(@PathVariable long id) {
		products.delete(id);
	}

	@GetMapping("/users")
	List<UserView> listUsers() {
		return users.findAll().stream().map(UserView::from).toList();
	}

	@PostMapping("/users")
	UserView createUser(@Valid @RequestBody AdminUserRequest request) {
		if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must not exceed 72 UTF-8 bytes");
		}
		String email = request.email().trim().toLowerCase(Locale.ROOT);
		if (users.findByEmailIgnoreCase(email).isPresent()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
		}
		return UserView.from(users.save(new UserAccount(email, passwordEncoder.encode(request.password()),
				request.displayName().trim(), request.role())));
	}

	@PutMapping("/users/{id}")
	UserView updateUser(@PathVariable long id, @Valid @RequestBody UserUpdateRequest request,
			@AuthenticationPrincipal UserAccount actingAdmin) {
		UserAccount user = users.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
		if (actingAdmin.getId().equals(id) && (!request.enabled() || request.role() != Role.ADMIN)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot disable or demote your own account");
		}
		user.setDisplayName(request.displayName().trim());
		user.setRole(request.role());
		user.setEnabled(request.enabled());
		users.save(user);
		return UserView.from(user);
	}

	@DeleteMapping("/users/{id}")
	void disableUser(@PathVariable long id, @AuthenticationPrincipal UserAccount actingAdmin) {
		if (actingAdmin.getId().equals(id)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot disable your own account");
		}
		UserAccount user = users.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
		user.setEnabled(false);
		users.save(user);
		cartItems.deleteByUser_Id(id);
	}

	@GetMapping("/orders")
	List<OrderView> listOrders() {
		return orders.listAll();
	}

	@PatchMapping("/orders/{id}")
	OrderView updateOrder(@PathVariable long id, @Valid @RequestBody OrderStatusRequest request) {
		return orders.updateStatus(id, request.status());
	}
}
