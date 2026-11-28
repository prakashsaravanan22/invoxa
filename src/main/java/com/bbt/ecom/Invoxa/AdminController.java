package com.bbt.ecom.Invoxa;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin")
class AdminController {
	private final ProductService products;
	private final ProductImageService images;
	private final UserAccountRepository users;
	private final CartItemRepository cartItems;
	private final OrderService orders;
	private final InvoiceService invoices;
	private final PasswordEncoder passwordEncoder;
	private final OtpService otp;
	private final AuditService audit;

	AdminController(ProductService products, ProductImageService images, UserAccountRepository users,
			CartItemRepository cartItems, OrderService orders, InvoiceService invoices,
			PasswordEncoder passwordEncoder, OtpService otp, AuditService audit) {
		this.products = products;
		this.images = images;
		this.users = users;
		this.cartItems = cartItems;
		this.orders = orders;
		this.invoices = invoices;
		this.passwordEncoder = passwordEncoder;
		this.otp = otp;
		this.audit = audit;
	}

	@GetMapping("/products")
	List<ProductView> listProducts() {
		return products.listAll();
	}

	@PostMapping("/products")
	ProductView createProduct(@Valid @RequestBody ProductRequest request,
			@AuthenticationPrincipal UserAccount admin) {
		ProductView view = products.create(request);
		audit.record(actor(admin), "PRODUCT_CREATED", "Product", view.id());
		return view;
	}

	@PutMapping("/products/{id}")
	ProductView updateProduct(@PathVariable long id, @Valid @RequestBody ProductRequest request,
			@AuthenticationPrincipal UserAccount admin) {
		ProductView view = products.update(id, request);
		audit.record(actor(admin), "PRODUCT_UPDATED", "Product", id);
		return view;
	}

	@DeleteMapping("/products/{id}")
	void deleteProduct(@PathVariable long id, @AuthenticationPrincipal UserAccount admin) {
		products.delete(id);
		audit.record(actor(admin), "PRODUCT_ARCHIVED", "Product", id);
	}

	@PostMapping(value = "/products/{id}/image", consumes = "multipart/form-data")
	ProductView uploadImage(@PathVariable long id, @RequestPart("image") MultipartFile file,
			@AuthenticationPrincipal UserAccount admin) {
		images.save(id, file);
		audit.record(actor(admin), "PRODUCT_IMAGE_UPDATED", "Product", id);
		return products.listAll().stream().filter(product -> product.id() == id)
				.findFirst().orElseThrow();
	}

	@GetMapping("/users")
	List<UserView> listUsers() {
		return users.findAll().stream().map(UserView::from).toList();
	}

	@PostMapping("/users")
	UserView createUser(@Valid @RequestBody AdminUserRequest request,
			@AuthenticationPrincipal UserAccount admin) {
		String phone = otp.normalizePhone(request.phone());
		if (users.existsByPhone(phone)) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this phone already exists");
		}
		String passwordHash = null;
		if (request.password() != null && !request.password().isBlank()) {
			if (request.role() != Role.ADMIN || request.password().length() < 12
					|| request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
						"Passwords are only for admin accounts: 12-72 characters");
			}
			passwordHash = passwordEncoder.encode(request.password());
		}
		UserView view = UserView.from(users.save(
				new UserAccount(phone, passwordHash, request.displayName().trim(), request.role(), null)));
		audit.record(actor(admin), "USER_CREATED", "User", view.id());
		return view;
	}

	@PutMapping("/users/{id}")
	UserView updateUser(@PathVariable long id, @Valid @RequestBody UserUpdateRequest request,
			@AuthenticationPrincipal UserAccount actingAdmin) {
		UserAccount user = users.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
		if (actingAdmin.getId().equals(id) && (!request.enabled() || request.role() != Role.ADMIN)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
					"You cannot disable or demote your own account");
		}
		user.setDisplayName(request.displayName().trim());
		user.setRole(request.role());
		user.setEnabled(request.enabled());
		UserView view = UserView.from(users.save(user));
		audit.record(actor(actingAdmin), "USER_UPDATED", "User", id);
		return view;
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
		audit.record(actor(actingAdmin), "USER_DISABLED", "User", id);
	}

	@GetMapping("/orders")
	List<OrderView> listOrders() {
		return orders.listAll();
	}

	@PatchMapping("/orders/{id}")
	OrderView updateOrder(@PathVariable long id, @Valid @RequestBody OrderStatusRequest request,
			@AuthenticationPrincipal UserAccount admin) {
		OrderView view = orders.updateStatus(id, request.status());
		audit.record(actor(admin), "ORDER_STATUS_UPDATED", "Order", id);
		return view;
	}

	@PostMapping("/orders/{id}/invoice")
	InvoiceView generateInvoice(@PathVariable long id, @AuthenticationPrincipal UserAccount admin) {
		return invoices.generate(id, actor(admin));
	}

	@PatchMapping("/orders/{id}/payment")
	OrderView markPaid(@PathVariable long id, @AuthenticationPrincipal UserAccount admin) {
		return invoices.markPaid(id, actor(admin));
	}

	private static String actor(UserAccount user) {
		return user == null ? "system" : user.getPhone();
	}
}
