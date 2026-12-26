package dev.obsdemo.orders;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;

/** Runs against a real PostgreSQL and a small HTTP stub that plays the inventory service. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = "spring.http.clients.read-timeout=500ms")
@AutoConfigureRestTestClient
class OrdersApplicationTests {

	private static final HttpServer inventory = startInventoryStub();

	@Autowired
	RestTestClient http;

	@Autowired
	JdbcTemplate jdbc;

	@DynamicPropertySource
	static void inventoryUrl(DynamicPropertyRegistry registry) {
		registry.add("inventory.base-url", () -> "http://localhost:" + inventory.getAddress().getPort());
	}

	@AfterAll
	static void stopInventoryStub() {
		inventory.stop(0);
	}

	@Test
	void reservedStockConfirmsTheOrder() {
		expectOrder("OK", 201, "CONFIRMED");
	}

	@Test
	void outOfStockAndUnknownSkuRejectTheOrder() {
		expectOrder("SOLD-OUT", 409, "REJECTED");
		expectOrder("NOPE", 409, "REJECTED");
	}

	@Test
	void brokenInventoryFailsTheOrder() {
		expectOrder("BROKEN", 503, "FAILED");
	}

	@Test
	void slowInventoryFailsTheOrderInsteadOfHanging() {
		long start = System.nanoTime();
		expectOrder("SLOW", 503, "FAILED");
		assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(1900);
	}

	@Test
	void invalidRequestIsRefusedBeforeAnythingIsSaved() {
		place("", 1).expectStatus().isBadRequest();
		place("INVALID", 0).expectStatus().isBadRequest();
		assertThat(jdbc.queryForObject("select count(*) from orders where sku in ('', 'INVALID')", Integer.class))
			.isZero();
	}

	@Test
	void unknownOrderIsNotFound() {
		http.get().uri("/api/orders/{id}", UUID.randomUUID()).exchange().expectStatus().isNotFound();
	}

	private void expectOrder(String sku, int httpStatus, String orderStatus) {
		place(sku, 1).expectStatus().isEqualTo(httpStatus)
			.expectBody().jsonPath("$.status").isEqualTo(orderStatus);
		assertThat(jdbc.queryForList("select distinct status from orders where sku = ?", String.class, sku))
			.containsExactly(orderStatus);
	}

	private RestTestClient.ResponseSpec place(String sku, int quantity) {
		return http.post().uri("/api/orders").body(Map.of("sku", sku, "quantity", quantity)).exchange();
	}

	private static HttpServer startInventoryStub() {
		try {
			HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
			server.setExecutor(Executors.newCachedThreadPool(task -> {
				Thread thread = new Thread(task);
				thread.setDaemon(true);
				return thread;
			}));
			server.createContext("/api/stock/", exchange -> {
				String sku = exchange.getRequestURI().getPath().split("/")[3];
				if (sku.equals("SLOW")) {
					sleep(2000);
				}
				int status = switch (sku) {
					case "SOLD-OUT" -> 409;
					case "NOPE" -> 404;
					case "BROKEN" -> 500;
					default -> 200;
				};
				exchange.sendResponseHeaders(status, -1);
				exchange.close();
			});
			server.start();
			return server;
		}
		catch (IOException ex) {
			throw new IllegalStateException(ex);
		}
	}

	private static void sleep(long millis) {
		try {
			Thread.sleep(millis);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

}
