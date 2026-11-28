package com.bbt.ecom.Invoxa;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "store_users")
public class UserAccount implements UserDetails {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true, length = 20)
	private String phone;

	@Column(unique = true, length = 320)
	private String email;

	@Column(length = 255)
	private String passwordHash;

	@Column(nullable = false, length = 120)
	private String displayName;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private Role role = Role.CUSTOMER;

	@Column(nullable = false)
	private boolean enabled = true;

	@Column(nullable = false, updatable = false)
	private Instant createdAt;

	protected UserAccount() {
	}

	public UserAccount(String phone, String passwordHash, String displayName, Role role, String email) {
		this.phone = phone;
		this.passwordHash = passwordHash;
		this.displayName = displayName;
		this.role = role;
		this.email = email;
	}

	@PrePersist
	void setCreatedAt() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}

	public Long getId() { return id; }
	public String getPhone() { return phone; }
	public String getEmail() { return email; }
	public String getDisplayName() { return displayName; }
	public Role getRole() { return role; }
	public Instant getCreatedAt() { return createdAt; }

	public void setPhone(String phone) { this.phone = phone; }
	public void setEmail(String email) { this.email = email; }
	public void setDisplayName(String displayName) { this.displayName = displayName; }
	public void setRole(Role role) { this.role = role; }
	public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
	public void setEnabled(boolean enabled) { this.enabled = enabled; }

	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
	}

	@Override
	public String getPassword() { return passwordHash; }

	@Override
	public String getUsername() { return phone; }

	@Override
	public boolean isEnabled() { return enabled; }
}
