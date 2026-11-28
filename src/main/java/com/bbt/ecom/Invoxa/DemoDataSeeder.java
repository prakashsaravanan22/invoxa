package com.bbt.ecom.Invoxa;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.support.TransactionTemplate;

@Configuration
class DemoDataSeeder {
	private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
	private static final String DEMO_PHONE = "+919999999999";
	private static final List<String> CATEGORIES = List.of(
			"Home", "Kitchen", "Stationery", "Electronics", "Personal Care", "Outdoors", "Books", "Apparel");

	@Bean
	ApplicationRunner seedDemoData(
			ProductRepository products,
			UserAccountRepository users,
			StoreOrderRepository orders,
			InvoiceRepository invoices,
			TransactionTemplate transactionTemplate,
			AppProperties properties,
			@Value("${app.demo-data.enabled:false}") boolean enabled) {
		return args -> {
			if (enabled) {
				transactionTemplate.executeWithoutResult(status ->
						seed(products, users, orders, invoices, properties));
			}
		};
	}

	void seed(ProductRepository products, UserAccountRepository users,
			StoreOrderRepository orders, InvoiceRepository invoices, AppProperties properties) {
		String address = properties.orgAddress().isBlank() ? "Demo address" : properties.orgAddress();
		if (products.count() > 0) {
			log.info("Demo data skipped: catalog already contains {} products", products.count());
			return;
		}
		List<Product> batch = new ArrayList<>(1000);
		for (int i = 1; i <= 1000; i++) {
			String category = CATEGORIES.get((i - 1) % CATEGORIES.size());
			String name = String.format(Locale.ROOT, "%s Essential %03d", category, i);
			String description = "A thoughtfully chosen everyday " + category.toLowerCase(Locale.ROOT)
					+ " item. Built for regular use and easy to order.";
			BigDecimal price = BigDecimal.valueOf(99 + (i * 17) % 4900).setScale(2);
			batch.add(new Product(name, description, price, 5 + (i % 95),
					String.format(Locale.ROOT, "SKU-%04d", i), category, null));
		}
		products.saveAll(batch);

		UserAccount customer = users.findByPhone(DEMO_PHONE)
				.orElseGet(() -> users.save(new UserAccount(DEMO_PHONE, null, "Demo Customer",
						Role.CUSTOMER, "demo@example.com")));
		List<Product> sample = products.findAllByActiveTrueOrderByIdDesc().stream().limit(4).toList();

		StoreOrder awaiting = new StoreOrder(customer, BigDecimal.valueOf(1198),
				address, null, null);
		awaiting.addLine(sample.get(0).getName(), sample.get(0).getPrice(), 1);
		awaiting.addLine(sample.get(1).getName(), sample.get(1).getPrice(), 1);
		orders.save(awaiting);

		StoreOrder invoiced = new StoreOrder(customer, BigDecimal.valueOf(1249),
				address, null, null);
		invoiced.addLine(sample.get(2).getName(), sample.get(2).getPrice(), 1);
		invoiced.setStatus(OrderStatus.INVOICED);
		invoiced.setInvoiceNumber("DEMO-000001");
		orders.save(invoiced);
		invoices.save(new Invoice(invoiced, "DEMO-000001", "system", BigDecimal.valueOf(1050),
				BigDecimal.valueOf(18), BigDecimal.valueOf(189), BigDecimal.valueOf(1239)));

		StoreOrder paid = new StoreOrder(customer, BigDecimal.valueOf(899),
				address, null, null);
		paid.addLine(sample.get(3).getName(), sample.get(3).getPrice(), 1);
		paid.setStatus(OrderStatus.PAID);
		paid.setInvoiceNumber("DEMO-000002");
		orders.save(paid);
		invoices.save(new Invoice(paid, "DEMO-000002", "system", BigDecimal.valueOf(899),
				BigDecimal.valueOf(18), BigDecimal.valueOf(161.82), BigDecimal.valueOf(1060.82)));

		log.info("Demo data ready: {} products, customer {}, 3 sample orders", products.count(), DEMO_PHONE);
	}
}
