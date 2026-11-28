package com.bbt.ecom.Invoxa;

import java.math.BigDecimal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Service
class InvoiceService {
	private final InvoiceRepository invoices;
	private final OrderService orders;
	private final AppProperties properties;
	private final TaxService tax;
	private final NotificationSender notifications;
	private final AuditService audit;
	private final InvoicePdfService pdfService;
	private final String baseUrl;

	@PersistenceContext
	private EntityManager entityManager;

	InvoiceService(InvoiceRepository invoices, OrderService orders, AppProperties properties,
			TaxService tax, NotificationSender notifications, AuditService audit,
			InvoicePdfService pdfService,
			@Value("${app.base-url:http://localhost:8080}") String baseUrl) {
		this.invoices = invoices;
		this.orders = orders;
		this.properties = properties;
		this.tax = tax;
		this.notifications = notifications;
		this.audit = audit;
		this.pdfService = pdfService;
		this.baseUrl = baseUrl.replaceAll("/+$", "");
	}

	@Transactional
	InvoiceView generate(long orderId, String actor) {
		Invoice existing = invoices.findByOrder_Id(orderId).orElse(null);
		if (existing != null) {
			return InvoiceView.from(existing);
		}
		StoreOrder order = orders.require(orderId);
		if (order.getStatus() != OrderStatus.AWAITING_INVOICE) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Invoice can only be generated for an order awaiting invoice");
		}

		BigDecimal subtotal = order.getLines().stream()
				.map(line -> line.getUnitPrice().multiply(BigDecimal.valueOf(line.getQuantity())))
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		BigDecimal gstAmount = order.getLines().stream()
				.map(line -> tax.taxFor(
						line.getUnitPrice().multiply(BigDecimal.valueOf(line.getQuantity())),
						tax.rateFor(line)))
				.reduce(BigDecimal.ZERO, BigDecimal::add);
		BigDecimal effectivePercent = TaxMath.blendedPercent(subtotal, gstAmount);
		BigDecimal total = subtotal.add(gstAmount);

		long sequence = ((Number) entityManager
				.createNativeQuery("select nextval('invoice_number_seq')")
				.getSingleResult()).longValue();
		String number = properties.invoicePrefix() + String.format("%06d", sequence);

		Invoice invoice = invoices.save(new Invoice(order, number, actor, subtotal,
				effectivePercent, gstAmount, total));
		order.setInvoiceNumber(number);
		order.setStatus(OrderStatus.INVOICED);
		audit.record(actor, "INVOICE_GENERATED", "Order", orderId);

		String invoiceUrl = baseUrl + "/?order=" + orderId;
		notifications.sendInvoiceReady(order.getUser().getPhone(), order.getUser().getDisplayName(),
				number, invoiceUrl);
		return InvoiceView.from(invoice);
	}

	@Transactional(readOnly = true)
	Invoice requireForOrder(long orderId) {
		return invoices.findByOrder_Id(orderId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
						"No invoice has been generated for this order"));
	}

	@Transactional
	OrderView markPaid(long orderId, String actor) {
		StoreOrder order = orders.require(orderId);
		if (invoices.findByOrder_Id(orderId).isEmpty()) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Generate an invoice before marking an order paid");
		}
		if (order.getStatus() != OrderStatus.INVOICED && order.getStatus() != OrderStatus.PAID) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Only invoiced orders can be marked as paid");
		}
		order.setStatus(OrderStatus.PAID);
		audit.record(actor, "PAYMENT_RECORDED", "Order", orderId);
		return OrderView.from(order);
	}

	@Transactional(readOnly = true)
	byte[] pdfForOrder(long orderId) {
		Invoice invoice = requireForOrder(orderId);
		return pdfService.generate(invoice);
	}
}
