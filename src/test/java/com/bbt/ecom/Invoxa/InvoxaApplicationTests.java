package com.bbt.ecom.Invoxa;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.datasource.url=jdbc:h2:mem:invoxa-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"spring.flyway.enabled=false",
		"spring.sql.init.mode=always",
		"app.demo-data.enabled=false",
		"app.demo-otp=123456",
		"ADMIN_PHONE=+919876543210",
		"ADMIN_PASSWORD=Test-admin-password-123!"
})
class InvoxaApplicationTests {
	private static final String ADMIN_PHONE = "+919876543210";
	private static final String ADMIN_PASSWORD = "Test-admin-password-123!";
	private static final String CUSTOMER_PHONE = "+919999999998";

	@Value("${local.server.port}")
	private int port;

	private final ObjectMapper objectMapper = new ObjectMapper();

	@Test
	void publicConfigIsReachableWithoutLogin() throws Exception {
		HttpClient guest = newClient();
		HttpResponse<String> response = guest.send(HttpRequest.newBuilder(uri("/api/config")).GET().build(),
				HttpResponse.BodyHandlers.ofString());
		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(json(response).has("appName")).isTrue();
		assertThat(json(response).get("gstEnabled").asBoolean()).isTrue();
		assertThat(json(response).get("gstOptions").size()).isGreaterThan(0);
		assertThat(json(response).get("categoryOptions").size()).isGreaterThan(0);

		HttpResponse<String> health = guest.send(HttpRequest.newBuilder(uri("/actuator/health")).GET().build(),
				HttpResponse.BodyHandlers.ofString());
		assertThat(health.statusCode()).isEqualTo(200);
	}

	@Test
	void customerCanCheckoutAdminCanInvoiceAndDisableAccount() throws Exception {
		HttpClient admin = newClient();
		assertThat(sendJson(admin, "POST", "/api/admin/auth/login",
				"{\"phone\":\"" + ADMIN_PHONE + "\",\"password\":\"" + ADMIN_PASSWORD + "\"}").statusCode())
				.isEqualTo(200);

		HttpResponse<String> productResponse = sendJson(admin, "POST", "/api/admin/products",
				"{\"name\":\"Desk lamp\",\"description\":\"Warm reading light\",\"price\":24.50,"
						+ "\"stock\":3,\"sku\":\"LAMP-1\",\"category\":\"Home\",\"gstPercent\":5}");
		assertThat(productResponse.statusCode()).isEqualTo(200);
		assertThat(json(productResponse).get("gstPercent").decimalValue()).isEqualByComparingTo("5");
		long productId = json(productResponse).get("id").asLong();

		HttpClient customer = newClient();
		assertThat(sendJson(customer, "POST", "/api/auth/otp/request",
				"{\"phone\":\"" + CUSTOMER_PHONE + "\"}").statusCode()).isEqualTo(200);
		HttpResponse<String> verified = sendJson(customer, "POST", "/api/auth/otp/verify",
				"{\"phone\":\"" + CUSTOMER_PHONE + "\",\"code\":\"123456\"}");
		assertThat(verified.statusCode()).isEqualTo(200);
		long customerId = json(verified).get("id").asLong();

		assertThat(sendJson(customer, "PUT", "/api/cart/items/" + productId, "{\"quantity\":2}").statusCode())
				.isEqualTo(200);
		HttpResponse<String> order = sendJson(customer, "POST", "/api/orders",
				"{\"shippingAddress\":\"12 Example Street, Bengaluru 560001\"}");
		assertThat(order.statusCode()).isEqualTo(200);
		JsonNode orderJson = json(order);
		long orderId = orderJson.get("id").asLong();
		assertThat(orderJson.get("status").asText()).isEqualTo("AWAITING_INVOICE");
		assertThat(orderJson.get("total").decimalValue()).isEqualByComparingTo("51.45");

		HttpResponse<String> catalog = customer.send(
				HttpRequest.newBuilder(uri("/api/products")).GET().build(), HttpResponse.BodyHandlers.ofString());
		assertThat(json(catalog).get("items").get(0).get("stock").asInt()).isEqualTo(1);
		assertThat(sendJson(customer, "GET", "/api/admin/products", "").statusCode()).isEqualTo(403);

		HttpResponse<String> invoice = sendJson(admin, "POST", "/api/admin/orders/" + orderId + "/invoice", "");
		assertThat(invoice.statusCode()).isEqualTo(200);
		String invoiceNumber = json(invoice).get("invoiceNumber").asText();
		assertThat(invoiceNumber).startsWith("INV");
		assertThat(json(invoice).get("gstPercent").decimalValue()).isEqualByComparingTo("5");
		assertThat(json(invoice).get("gstAmount").decimalValue()).isEqualByComparingTo("2.45");
		assertThat(json(invoice).get("total").decimalValue()).isEqualByComparingTo("51.45");

		HttpResponse<byte[]> pdf = admin.send(
				HttpRequest.newBuilder(uri("/api/orders/" + orderId + "/invoice")).GET().build(),
				HttpResponse.BodyHandlers.ofByteArray());
		assertThat(pdf.statusCode()).isEqualTo(200);
		assertThat(pdf.headers().firstValue("content-type").orElse("")).contains("application/pdf");
		assertThat(new String(pdf.body(), 0, Math.min(4, pdf.body().length), StandardCharsets.US_ASCII))
				.isEqualTo("%PDF");

		assertThat(sendJson(admin, "PATCH", "/api/admin/orders/" + orderId + "/payment", "").statusCode())
				.isEqualTo(200);
		assertThat(json(customer.send(HttpRequest.newBuilder(uri("/api/orders")).GET().build(),
				HttpResponse.BodyHandlers.ofString())).get(0).get("status").asText()).isEqualTo("PAID");

		HttpRequest noCsrf = HttpRequest.newBuilder(uri("/api/orders"))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString("{\"shippingAddress\":\"12 Example Street\"}"))
				.build();
		assertThat(customer.send(noCsrf, HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(403);

		assertThat(sendJson(admin, "DELETE", "/api/admin/users/" + customerId, "").statusCode()).isEqualTo(200);
		assertThat(customer.send(HttpRequest.newBuilder(uri("/api/cart")).GET().build(),
				HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(401);
	}

	private HttpClient newClient() {
		return HttpClient.newBuilder()
				.cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
				.build();
	}

	private HttpResponse<String> sendJson(HttpClient client, String method, String path, String body)
			throws IOException, InterruptedException {
		String token = objectMapper.readTree(client.send(HttpRequest.newBuilder(uri("/api/auth/csrf")).GET().build(),
				HttpResponse.BodyHandlers.ofString()).body()).get("token").asText();
		HttpRequest.Builder request = HttpRequest.newBuilder(uri(path))
				.header("Accept", "application/json")
				.header("X-XSRF-TOKEN", token);
		if (body.isEmpty()) {
			request.method(method, HttpRequest.BodyPublishers.noBody());
		} else {
			request.header("Content-Type", "application/json")
					.method(method, HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
		}
		return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}

	private JsonNode json(HttpResponse<String> response) throws IOException {
		return objectMapper.readTree(response.body());
	}

	private URI uri(String path) {
		return URI.create("http://localhost:" + port + path);
	}
}
