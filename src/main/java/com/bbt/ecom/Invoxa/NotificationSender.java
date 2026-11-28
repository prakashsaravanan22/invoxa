package com.bbt.ecom.Invoxa;

/**
 * Abstraction over OTP/invoice delivery channels. The initial implementation
 * logs messages so the app can be tested without an SMS/WhatsApp vendor.
 * A provider-backed adapter can be added later without touching callers.
 */
interface NotificationSender {
	void sendOtp(String phone, String code);

	void sendInvoiceReady(String phone, String customerName, String invoiceNumber, String invoiceUrl);
}
