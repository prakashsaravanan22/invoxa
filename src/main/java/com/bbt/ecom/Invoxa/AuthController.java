package com.bbt.ecom.Invoxa;

import java.util.Locale;
import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
class AuthController {
	private final UserAccountRepository users;
	private final PasswordEncoder passwordEncoder;
	private final AuthenticationManager authenticationManager;
	private final SecurityContextRepository contextRepository;
	private final EmailVerificationService verifications;

	AuthController(UserAccountRepository users, PasswordEncoder passwordEncoder,
			AuthenticationManager authenticationManager, SecurityContextRepository contextRepository,
			EmailVerificationService verifications) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.authenticationManager = authenticationManager;
		this.contextRepository = contextRepository;
		this.verifications = verifications;
	}

	@GetMapping("/csrf")
	CsrfView csrf(CsrfToken token) {
		return new CsrfView(token.getToken());
	}

	@PostMapping("/register")
	@Transactional
	UserView register(@Valid @RequestBody RegisterRequest request) {
		validateBcryptPassword(request.password());
		String email = request.email().trim().toLowerCase(Locale.ROOT);
		if (users.findByEmailIgnoreCase(email).isPresent()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
		}
		UserAccount user = users.save(new UserAccount(email, passwordEncoder.encode(request.password()),
				request.displayName().trim(), Role.CUSTOMER));
		verifications.issue(user, false);
		return UserView.from(user);
	}

	@PostMapping("/login")
	UserView login(@Valid @RequestBody LoginRequest request, HttpServletRequest servletRequest,
			HttpServletResponse servletResponse) {
		Authentication authentication = authenticationManager.authenticate(
				UsernamePasswordAuthenticationToken.unauthenticated(request.email().trim(), request.password()));
		UserAccount account = (UserAccount) authentication.getPrincipal();
		if (verifications.isPending(account.getId())) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
					"Please verify your email address before signing in.");
		}
		if (servletRequest.getSession(false) != null) {
			servletRequest.changeSessionId();
		}
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(authentication);
		SecurityContextHolder.setContext(context);
		contextRepository.saveContext(context, servletRequest, servletResponse);
		return UserView.from((UserAccount) authentication.getPrincipal());
	}

	@GetMapping("/me")
	UserView me(Authentication authentication) {
		return UserView.from((UserAccount) authentication.getPrincipal());
	}

	@PutMapping("/me")
	UserView updateProfile(@Valid @RequestBody ProfileUpdateRequest request,
			@org.springframework.security.core.annotation.AuthenticationPrincipal UserAccount account) {
		account.setDisplayName(request.displayName().trim());
		if (request.newPassword() != null && !request.newPassword().isBlank()) {
			validateBcryptPassword(request.newPassword());
			account.setPasswordHash(passwordEncoder.encode(request.newPassword()));
		}
		return UserView.from(users.save(account));
	}

	private void validateBcryptPassword(String password) {
		if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must not exceed 72 UTF-8 bytes");
		}
	}

	@PostMapping("/verify-email")
	void verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
		verifications.verify(request.token());
	}

	@PostMapping("/resend-verification")
	void resendVerification(@Valid @RequestBody ResendVerificationRequest request) {
		verifications.resend(request.email());
	}

	@PostMapping("/logout")
	void logout(HttpServletRequest request, HttpServletResponse response, Authentication authentication) {
		new SecurityContextLogoutHandler().logout(request, response, authentication);
	}
}

record CsrfView(String token) {
}
