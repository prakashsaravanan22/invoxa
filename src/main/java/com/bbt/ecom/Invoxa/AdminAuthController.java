package com.bbt.ecom.Invoxa;

import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

/** Password login for administrators. Not linked from the customer UI. */
@RestController
@RequestMapping("/api/admin/auth")
class AdminAuthController {
	private final UserAccountRepository users;
	private final PasswordEncoder passwordEncoder;
	private final OtpService otp;
	private final SecurityContextRepository contextRepository;

	AdminAuthController(UserAccountRepository users, PasswordEncoder passwordEncoder,
			OtpService otp, SecurityContextRepository contextRepository) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.otp = otp;
		this.contextRepository = contextRepository;
	}

	@PostMapping("/login")
	UserView login(@Valid @RequestBody AdminLoginRequest request,
			HttpServletRequest servletRequest, HttpServletResponse servletResponse) {
		String phone = otp.normalizePhone(request.phone());
		UserAccount user = users.findByPhone(phone).orElse(null);
		String password = request.password() == null ? "" : request.password();
		boolean valid = user != null && user.getRole() == Role.ADMIN && user.isEnabled()
				&& user.getPassword() != null
				&& password.getBytes(StandardCharsets.UTF_8).length <= 72
				&& passwordEncoder.matches(password, user.getPassword());
		if (!valid) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid admin credentials");
		}
		if (servletRequest.getSession(false) != null) {
			servletRequest.changeSessionId();
		}
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(user, null,
				user.getAuthorities()));
		SecurityContextHolder.setContext(context);
		contextRepository.saveContext(context, servletRequest, servletResponse);
		return UserView.from(user);
	}
}
