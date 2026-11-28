package com.bbt.ecom.Invoxa;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * WhatsApp Cloud API adapter. Enable with notify.whatsapp.enabled=true and
 * provide the access token, phone number ID and approved template names.
 * All customer-facing content (including organisation contact details) comes
 * from configuration; no business-specific text is hardcoded here.
 */
@Component
@ConditionalOnProperty(name = "notify.whatsapp.enabled", havingValue = "true")
class WhatsAppNotificationSender implements NotificationSender {
	private static final Logger log = LoggerFactory.getLogger(WhatsAppNotificationSender.class);

	private final AppProperties properties;
	private final RestClient client;
	private final String apiUrl;
	private final String accessToken;
	private final String phoneNumberId;
	private final String otpTemplate;
	private final String invoiceTemplate;

	WhatsAppNotificationSender(AppProperties properties,
			@Value("${notify.whatsapp.api-url:https://graph.facebook.com/v21.0}") String apiUrl,
			@Value("${notify.whatsapp.access-token:}") String accessToken,
			@Value("${notify.whatsapp.phone-number-id:}") String phoneNumberId,
			@Value("${notify.whatsapp.otp-template-name:otp_code}") String otpTemplate,
			@Value("${notify.whatsapp.template-name:invoice_ready}") String invoiceTemplate) {
		this.properties = properties;
		this.client = RestClient.create();
		this.apiUrl = apiUrl.replaceAll("/+$", "");
		this.accessToken = accessToken;
		this.phoneNumberId = phoneNumberId;
		this.otpTemplate = otpTemplate;
		this.invoiceTemplate = invoiceTemplate;
	}

	@Override
	public void sendOtp(String phone, String code) {
		send(phone, otpTemplate, List.of(code));
	}

	@Override
	public void sendInvoiceReady(String phone, String customerName, String invoiceNumber, String invoiceUrl) {
		send(phone, invoiceTemplate, List.of(safe(customerName), invoiceNumber, invoiceUrl,
				properties.orgName(), properties.orgPhone(), properties.orgEmail()));
	}

	private void send(String phone, String template, List<String> parameters) {
		if (accessToken.isBlank() || phoneNumberId.isBlank()) {
			log.warn("WhatsApp delivery is enabled but credentials are missing; message was not sent");
			return;
		}
		Map<String, Object> payload = Map.of(
				"messaging_product", "whatsapp",
				"to", phone,
				"type", "template",
				"template", Map.of(
						"name", template,
						"language", Map.of("code", "en"),
						"components", List.of(Map.of(
								"type", "body",
								"parameters", parameters.stream()
										.map(value -> Map.of("type", "text", "text", safe(value)))
										.toList()))));
		try {
			client.post()
					.uri(apiUrl + "/" + phoneNumberId + "/messages")
					.header("Authorization", "Bearer " + accessToken)
					.contentType(MediaType.APPLICATION_JSON)
					.body(payload)
					.retrieve()
					.toBodilessEntity();
		} catch (Exception cause) {
			log.warn("Could not deliver WhatsApp notification via template {}: {}", template, cause.getMessage());
		}
	}

	private static String safe(String value) {
		return value == null || value.isBlank() ? "-" : value;
	}
}
