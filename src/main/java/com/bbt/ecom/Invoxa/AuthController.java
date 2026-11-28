package com.bbt.ecom.Invoxa;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
class AuthController {
	private final UserAccountRepository users;

	AuthController(UserAccountRepository users) {
		this.users = users;
	}

	@GetMapping("/csrf")
	CsrfView csrf(CsrfToken token) {
		return new CsrfView(token.getToken());
	}

	@GetMapping("/me")
	UserView me(@AuthenticationPrincipal UserAccount user) {
		return UserView.from(user);
	}

	@PutMapping("/me")
	UserView updateProfile(@Valid @RequestBody ProfileUpdateRequest request,
			@AuthenticationPrincipal UserAccount account) {
		if (request.displayName() != null && !request.displayName().isBlank()) {
			account.setDisplayName(request.displayName().trim());
		}
		if (request.email() != null) {
			account.setEmail(request.email().isBlank() ? null : request.email().trim().toLowerCase());
		}
		return UserView.from(users.save(account));
	}

	@PostMapping("/logout")
	void logout(HttpServletRequest request, HttpServletResponse response,
			@AuthenticationPrincipal UserAccount user) {
		new SecurityContextLogoutHandler().logout(request, response, null);
	}
}
