package com.bbt.ecom.Invoxa;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth/otp")
class OtpController {
	private final OtpService otp;
	private final UserAccountRepository users;
	private final SecurityContextRepository contextRepository;

	OtpController(OtpService otp, UserAccountRepository users,
			SecurityContextRepository contextRepository) {
		this.otp = otp;
		this.users = users;
		this.contextRepository = contextRepository;
	}

	@PostMapping("/request")
	void request(@Valid @RequestBody OtpRequest request, HttpServletRequest servletRequest) {
		otp.request(request.phone(), clientIp(servletRequest), false);
	}

	@PostMapping("/resend")
	void resend(@Valid @RequestBody OtpRequest request, HttpServletRequest servletRequest) {
		otp.request(request.phone(), clientIp(servletRequest), true);
	}

	@PostMapping("/verify")
	UserView verify(@Valid @RequestBody OtpVerifyRequest request,
			HttpServletRequest servletRequest, HttpServletResponse servletResponse) {
		otp.verify(request.phone(), request.code());
		String phone = otp.normalizePhone(request.phone());
		UserAccount user = users.findByPhone(phone)
				.orElseGet(() -> users.save(new UserAccount(phone, null, "Customer", Role.CUSTOMER, null)));
		if (!user.isEnabled()) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This account is disabled.");
		}
		if (servletRequest.getSession(false) != null) {
			servletRequest.changeSessionId();
		}
		Authentication authentication = UsernamePasswordAuthenticationToken.authenticated(user, null,
				user.getAuthorities());
		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(authentication);
		SecurityContextHolder.setContext(context);
		contextRepository.saveContext(context, servletRequest, servletResponse);
		return UserView.from(user);
	}

	private static String clientIp(HttpServletRequest request) {
		String forwarded = request.getHeader("X-Forwarded-For");
		if (forwarded != null && !forwarded.isBlank()) {
			return forwarded.split(",")[0].trim();
		}
		return request.getRemoteAddr();
	}
}
