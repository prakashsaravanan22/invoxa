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
		"spring.datasource.url=jdbc:h2:mem:invoxa-gst-disabled-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"spring.flyway.enabled=false",
		"spring.sql.init.mode=always",
		"app.demo-data.enabled=false",
		"app.demo-otp=123456",
		"org.gst-enabled=false",
		"ADMIN_PHONE=+919876543210",
		"ADMIN_PASSWORD=Test-admin-password-123!"
})
class GstDisabledTest {
	private static final String ADMIN_PHONE = "+919876543210";
	private static final String ADMIN_PASSWORD = "Test-admin-password-123!";
	private static final String CUSTOMER_PHONE = "+919999999997";

	@Value("${local.server.port}")
	private int port;

	private final ObjectMapper objectMapper = new ObjectMapper();

	@Test
	void gstIsExcludedWhenDisabled() throws Exception {
		HttpClient admin = newClient();
		assertThat(sendJson(admin, "POST", "/api/admin/auth/login",
				"{\"phone\":\"" + ADMIN_PHONE + "\",\"password\":\"" + ADMIN_PASSWORD + "\"}").statusCode())
				.isEqualTo(200);

		HttpResponse<String> config = admin.send(HttpRequest.newBuilder(uri("/api/config")).GET().build(),
				HttpResponse.BodyHandlers.ofString());
		assertThat(json(config).get("gstEnabled").asBoolean()).isFalse();

		HttpResponse<String> product = sendJson(admin, "POST", "/api/admin/products",
				"{\"name\":\"Plain notebook\",\"description\":\"Unchecked notebook\","
						+ "\"price\":24.50,\"stock\":3,\"gstPercent\":18}");
		assertThat(product.statusCode()).isEqualTo(200);
		long productId = json(product).get("id").asLong();

		HttpClient customer = newClient();
		assertThat(sendJson(customer, "POST", "/api/auth/otp/request",
				"{\"phone\":\"" + CUSTOMER_PHONE + "\"}").statusCode()).isEqualTo(200);
		assertThat(sendJson(customer, "POST", "/api/auth/otp/verify",
				"{\"phone\":\"" + CUSTOMER_PHONE + "\",\"code\":\"123456\"}").statusCode()).isEqualTo(200);

		assertThat(sendJson(customer, "PUT", "/api/cart/items/" + productId, "{\"quantity\":2}").statusCode())
				.isEqualTo(200);
		HttpResponse<String> cart = customer.send(HttpRequest.newBuilder(uri("/api/cart")).GET().build(),
				HttpResponse.BodyHandlers.ofString());
		assertThat(json(cart).get("taxTotal").decimalValue()).isEqualByComparingTo("0");
		assertThat(json(cart).get("total").decimalValue()).isEqualByComparingTo("49.00");

		HttpResponse<String> order = sendJson(customer, "POST", "/api/orders",
				"{\"shippingAddress\":\"12 Example Street\"}");
		assertThat(order.statusCode()).isEqualTo(200);
		long orderId = json(order).get("id").asLong();
		assertThat(json(order).get("total").decimalValue()).isEqualByComparingTo("49.00");

		HttpResponse<String> invoice = sendJson(admin, "POST", "/api/admin/orders/" + orderId + "/invoice", "");
		assertThat(invoice.statusCode()).isEqualTo(200);
		assertThat(json(invoice).get("gstPercent").decimalValue()).isEqualByComparingTo("0");
		assertThat(json(invoice).get("gstAmount").decimalValue()).isEqualByComparingTo("0");
		assertThat(json(invoice).get("total").decimalValue()).isEqualByComparingTo("49.00");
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
