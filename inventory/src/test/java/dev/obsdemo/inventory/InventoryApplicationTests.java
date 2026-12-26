package dev.obsdemo.inventory;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.client.RestTestClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
class InventoryApplicationTests {

	@Autowired
	RestTestClient http;

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void reservingReducesStock() {
		addStock("REDUCE", 10);

		http.post().uri("/api/stock/REDUCE/reserve").body(Map.of("quantity", 3)).exchange()
			.expectStatus().isOk()
			.expectBody().jsonPath("$.available").isEqualTo(7);

		assertThat(available("REDUCE")).isEqualTo(7);
	}

	@Test
	void notEnoughStockIsAConflictAndChangesNothing() {
		addStock("FEW", 2);

		http.post().uri("/api/stock/FEW/reserve").body(Map.of("quantity", 3)).exchange()
			.expectStatus().isEqualTo(409);

		assertThat(available("FEW")).isEqualTo(2);
	}

	@Test
	void unknownSkuIsNotFound() {
		http.get().uri("/api/stock/NOPE").exchange().expectStatus().isNotFound();
		http.post().uri("/api/stock/NOPE/reserve").body(Map.of("quantity", 1)).exchange()
			.expectStatus().isNotFound();
	}

	@Test
	void quantityMustBePositive() {
		http.post().uri("/api/stock/KEYBOARD/reserve").body(Map.of("quantity", 0)).exchange()
			.expectStatus().isBadRequest();
	}

	@Test
	void concurrentReservationsNeverOversell() throws Exception {
		addStock("RACE", 20);
		Callable<Integer> reserveOne = () -> http.post().uri("/api/stock/RACE/reserve")
			.body(Map.of("quantity", 1)).exchange()
			.returnResult(Void.class).getStatus().value();

		List<Integer> statuses;
		try (var pool = Executors.newFixedThreadPool(16)) {
			statuses = pool.invokeAll(Stream.generate(() -> reserveOne).limit(50).toList())
				.stream().map(result -> result.resultNow()).toList();
		}

		assertThat(statuses).filteredOn(status -> status == 200).hasSize(20);
		assertThat(statuses).filteredOn(status -> status == 409).hasSize(30);
		assertThat(available("RACE")).isZero();
	}

	private void addStock(String sku, int available) {
		jdbc.update("insert into stock (sku, available) values (?, ?)", sku, available);
	}

	private int available(String sku) {
		return jdbc.queryForObject("select available from stock where sku = ?", Integer.class, sku);
	}

}
