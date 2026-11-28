package com.bbt.ecom.Invoxa;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Test-friendly delivery adapter. Replace with an SMS/WhatsApp adapter for production. */
@Component
@ConditionalOnProperty(name = "notify.whatsapp.enabled", havingValue = "false", matchIfMissing = true)
class LogNotificationSender implements NotificationSender {
	private static final Logger log = LoggerFactory.getLogger(LogNotificationSender.class);

	private final AppProperties properties;

	LogNotificationSender(AppProperties properties) {
		this.properties = properties;
	}

	@Override
	public void sendOtp(String phone, String code) {
		log.info("[DEV OTP] {} -> code {}", phone, code);
	}

	@Override
	public void sendInvoiceReady(String phone, String customerName, String invoiceNumber, String invoiceUrl) {
		String message = "Hi " + safe(customerName) + ", invoice " + invoiceNumber
				+ " is ready. Download: " + invoiceUrl
				+ " | " + properties.orgName() + " | " + properties.orgPhone()
				+ " | " + properties.orgEmail();
		log.info("[DEV NOTIFICATION] {} -> {}", phone, message);
	}

	private static String safe(String value) {
		return value == null || value.isBlank() ? "there" : value;
	}
}
