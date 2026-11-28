package com.bbt.ecom.Invoxa;

import java.util.Locale;

final class PhoneUtil {
	private PhoneUtil() {
	}

	static String normalize(String rawPhone, String defaultCountryCode) {
		if (rawPhone == null) {
			throw new IllegalArgumentException("Phone number is required");
		}
		String phone = rawPhone.trim().replaceAll("[\\s\\-()]", "");
		String code = defaultCountryCode == null || defaultCountryCode.isBlank() ? "+91" : defaultCountryCode.trim();
		if (!code.startsWith("+")) {
			code = "+" + code;
		}
		if (phone.startsWith("+")) {
			// already international
		} else if (phone.startsWith("00")) {
			phone = "+" + phone.substring(2);
		} else if (phone.startsWith(code.substring(1)) && phone.length() == code.length() + 9) {
			// Country code entered without the leading plus, e.g. 919876543210
			phone = "+" + phone;
		} else if (phone.startsWith("0") && phone.length() > 10) {
			phone = code + phone.substring(1);
		} else if (phone.length() == 10) {
			phone = code + phone;
		} else {
			phone = code + phone;
		}
		if (!phone.matches("\\+[1-9]\\d{9,14}")) {
			throw new IllegalArgumentException("Enter a valid phone number");
		}
		if ("+91".equals(code) && !phone.matches("\\+91[6-9]\\d{9}")) {
			throw new IllegalArgumentException("Enter a valid Indian mobile number");
		}
		return phone;
	}

	static String defaultCountryCode(String configured) {
		return configured == null || configured.isBlank() ? "+91" : configured.trim().toUpperCase(Locale.ROOT);
	}
}
