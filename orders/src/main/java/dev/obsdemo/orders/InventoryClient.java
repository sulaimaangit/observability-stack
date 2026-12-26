package dev.obsdemo.orders;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
class InventoryClient {

	enum Result {

		RESERVED, OUT_OF_STOCK, UNKNOWN_SKU

	}

	private final RestClient http;

	/**
	 * Uses Spring's builder rather than RestClient.create(): the builder carries the
	 * timeouts, the client metrics and the trace headers.
	 */
	InventoryClient(RestClient.Builder builder, @Value("${inventory.base-url}") String baseUrl) {
		this.http = builder.baseUrl(baseUrl).build();
	}

	Result reserve(String sku, int quantity) {
		try {
			http.post()
				.uri("/api/stock/{sku}/reserve", sku)
				.body(Map.of("quantity", quantity))
				.retrieve()
				.toBodilessEntity();
			return Result.RESERVED;
		}
		catch (HttpClientErrorException ex) {
			return switch (ex.getStatusCode().value()) {
				case 404 -> Result.UNKNOWN_SKU;
				case 409 -> Result.OUT_OF_STOCK;
				default -> throw new InventoryUnavailableException(ex);
			};
		}
		catch (RestClientException ex) {
			// 5xx, refused connection or timeout
			throw new InventoryUnavailableException(ex);
		}
	}

	static class InventoryUnavailableException extends RuntimeException {

		InventoryUnavailableException(Throwable cause) {
			super("Inventory did not answer: " + cause.getMessage(), cause);
		}

	}

}
