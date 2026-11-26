package com.bbt.ecom.Invoxa;

import java.io.IOException;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

class AccountStatusFilter extends OncePerRequestFilter {
	private final UserAccountRepository users;
	private final SecurityContextRepository contextRepository;

	AccountStatusFilter(UserAccountRepository users, SecurityContextRepository contextRepository) {
		this.users = users;
		this.contextRepository = contextRepository;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.isAuthenticated()
				&& authentication.getPrincipal() instanceof UserAccount principal) {
			UserAccount current = users.findById(principal.getId()).orElse(null);
			if (current == null || !current.isEnabled()) {
				SecurityContextHolder.clearContext();
				if (request.getSession(false) != null) {
					request.getSession(false).invalidate();
				}
				response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
				return;
			}
			if (principal.getRole() != current.getRole()
					|| !principal.getDisplayName().equals(current.getDisplayName())) {
				var refreshed = UsernamePasswordAuthenticationToken.authenticated(current, null,
						current.getAuthorities());
				SecurityContextHolder.getContext().setAuthentication(refreshed);
				contextRepository.saveContext(SecurityContextHolder.getContext(), request, response);
			}
		}
		chain.doFilter(request, response);
	}
}
