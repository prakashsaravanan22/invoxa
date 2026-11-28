package com.bbt.ecom.Invoxa;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Central access point for organisation-specific values. Nothing in the UI or
 * invoice PDF is hardcoded; all values come from org.properties / env.
 */
@Component
class AppProperties {
	@Value("${app.name:Invoxa}")
	private String appName;

	@Value("${app.logo-url:/logo.svg}")
	private String logoUrl;

	@Value("${app.default-country-code:+91}")
	private String defaultCountryCode;

	@Value("${org.name:}")
	private String orgName;

	@Value("${org.address:}")
	private String orgAddress;

	@Value("${org.phone:}")
	private String orgPhone;

	@Value("${org.email:}")
	private String orgEmail;

	@Value("${org.gstin:}")
	private String gstin;

	@Value("${org.gst-percent:0}")
	private BigDecimal gstPercent;

	@Value("${org.gst-enabled:true}")
	private boolean gstEnabled = true;

	@Value("${org.gst-options:}")
	private String gstOptions;

	@Value("${catalog.category-options:}")
	private String categoryOptions;

	@Value("${org.invoice-prefix:INV}")
	private String invoicePrefix;

	@Value("${org.currency:INR}")
	private String currency;

	@Value("${org.logo-path:}")
	private String logoPath;

	PublicConfigView publicConfig() {
		return new PublicConfigView(appName, logoUrl, orgName, orgAddress, orgPhone, orgEmail,
				gstEnabled, gstPercent, options(gstOptions), options(categoryOptions), invoicePrefix, currency);
	}

	private static List<String> options(String raw) {
		if (raw == null || raw.isBlank()) {
			return List.of();
		}
		return Arrays.stream(raw.split(","))
				.map(String::trim)
				.filter(value -> !value.isBlank())
				.distinct()
				.toList();
	}

	String appName() { return appName; }
	String logoUrl() { return logoUrl; }
	String defaultCountryCode() { return defaultCountryCode; }
	String orgName() { return orgName; }
	String orgAddress() { return orgAddress; }
	String orgPhone() { return orgPhone; }
	String orgEmail() { return orgEmail; }
	String gstin() { return gstin; }
	boolean gstEnabled() { return gstEnabled; }
	BigDecimal gstPercent() { return gstPercent; }
	String invoicePrefix() { return invoicePrefix; }
	String currency() { return currency; }
	String logoPath() { return logoPath; }
}
