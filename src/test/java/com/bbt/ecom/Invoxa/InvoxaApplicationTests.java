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
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
		"spring.datasource.url=jdbc:h2:mem:invoxa-test;DB_CLOSE_DELAY=-1",
		"spring.datasource.driver-class-name=org.h2.Driver",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.jpa.hibernate.ddl-auto=create-drop",
		"ADMIN_EMAIL=admin@example.test",
		"ADMIN_PASSWORD=Test-admin-password-123!",
		"RESEND_API_KEY="
})
class InvoxaApplicationTests {
	@Value("${local.server.port}")
	private int port;

	private final ObjectMapper objectMapper = new ObjectMapper();

	@Test
	void customerCanRegisterCheckoutAndCannotContinueAfterAdminDisablesAccount() throws Exception {
		HttpClient admin = newClient();
		assertThat(sendJson(admin, "POST", "/api/auth/login",
				"{\"email\":\"admin@example.test\",\"password\":\"Test-admin-password-123!\"}").statusCode())
				.isEqualTo(200);
		HttpResponse<String> productResponse = sendJson(admin, "POST", "/api/admin/products",
				"{\"name\":\"Desk lamp\",\"description\":\"Warm reading light\",\"price\":24.50,\"stock\":3}");
		assertThat(productResponse.statusCode()).isEqualTo(200);
		long productId = json(productResponse).get("id").asLong();

		HttpClient customer = newClient();
		String email = UUID.randomUUID() + "@example.test";
		Logger verificationLogger = (Logger) LoggerFactory.getLogger(EmailVerificationService.class);
		ListAppender<ILoggingEvent> verificationLogs = new ListAppender<>();
		verificationLogs.start();
		verificationLogger.addAppender(verificationLogs);
		assertThat(sendJson(customer, "POST", "/api/auth/register",
				"{\"email\":\"" + email + "\",\"password\":\"customer-password-123\",\"displayName\":\"Test Customer\"}")
				.statusCode()).isEqualTo(200);
		String verificationToken = verificationLogs.list.stream()
				.map(ILoggingEvent::getFormattedMessage)
				.filter(message -> message.contains(email))
				.findFirst()
				.orElseThrow()
				.split("token=", 2)[1]
				.trim();
		assertThat(sendJson(customer, "POST", "/api/auth/verify-email",
				"{\"token\":\"" + verificationToken + "\"}").statusCode()).isEqualTo(200);
		verificationLogger.detachAppender(verificationLogs);
		HttpResponse<String> registered = sendJson(customer, "POST", "/api/auth/login",
				"{\"email\":\"" + email + "\",\"password\":\"customer-password-123\"}");
		assertThat(registered.statusCode()).isEqualTo(200);
		long customerId = json(registered).get("id").asLong();

		assertThat(sendJson(customer, "PUT", "/api/auth/me",
				"{\"displayName\":\"Updated Customer\",\"newPassword\":null}").statusCode()).isEqualTo(200);
		assertThat(sendJson(customer, "PUT", "/api/cart/items/" + productId, "{\"quantity\":2}").statusCode())
				.isEqualTo(200);
		HttpResponse<String> order = sendJson(customer, "POST", "/api/orders",
				"{\"shippingAddress\":\"12 Example Street, Portland, OR\"}");
		assertThat(order.statusCode()).isEqualTo(200);
		assertThat(json(order).get("status").asText()).isEqualTo("CONFIRMED");
		assertThat(json(order).get("total").decimalValue()).isEqualByComparingTo("49.00");
		assertThat(json(order).get("shippingAddress").asText()).isEqualTo("12 Example Street, Portland, OR");
		HttpResponse<String> cart = customer.send(HttpRequest.newBuilder(uri("/api/cart")).GET().build(),
				HttpResponse.BodyHandlers.ofString());
		assertThat(cart.statusCode()).isEqualTo(200);
		assertThat(json(cart).get("items")).isEmpty();
		HttpResponse<String> catalog = customer.send(HttpRequest.newBuilder(uri("/api/products")).GET().build(),
				HttpResponse.BodyHandlers.ofString());
		assertThat(json(catalog).get(0).get("stock").asInt()).isEqualTo(1);
		assertThat(sendJson(customer, "GET", "/api/admin/products", "").statusCode()).isEqualTo(403);

		assertThat(sendJson(admin, "PATCH", "/api/admin/orders/" + json(order).get("id").asLong(),
				"{\"status\":\"PROCESSING\"}").statusCode()).isEqualTo(200);
		assertThat(json(customer.send(HttpRequest.newBuilder(uri("/api/orders")).GET().build(),
				HttpResponse.BodyHandlers.ofString())).get(0).get("status").asText()).isEqualTo("PROCESSING");
		assertThat(sendJson(admin, "PUT", "/api/admin/users/" + customerId,
				"{\"displayName\":\"Customer Updated By Admin\",\"role\":\"CUSTOMER\",\"enabled\":true}")
				.statusCode()).isEqualTo(200);
		assertThat(json(customer.send(HttpRequest.newBuilder(uri("/api/auth/me")).GET().build(),
				HttpResponse.BodyHandlers.ofString())).get("displayName").asText()).isEqualTo("Customer Updated By Admin");
		assertThat(sendJson(admin, "DELETE", "/api/admin/products/" + productId, "").statusCode()).isEqualTo(200);
		assertThat(json(customer.send(HttpRequest.newBuilder(uri("/api/products")).GET().build(),
				HttpResponse.BodyHandlers.ofString())).isEmpty()).isTrue();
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
