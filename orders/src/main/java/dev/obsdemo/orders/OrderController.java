package dev.obsdemo.orders;

import java.time.Instant;
import java.util.UUID;

import dev.obsdemo.orders.Order.Status;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
class OrderController {

	private final OrderService orders;

	OrderController(OrderService orders) {
		this.orders = orders;
	}

	@PostMapping
	ResponseEntity<OrderView> place(@Valid @RequestBody OrderRequest request) {
		Order order = orders.place(request.sku(), request.quantity());
		return ResponseEntity.status(httpStatus(order.getStatus())).body(OrderView.of(order));
	}

	@GetMapping("/{id}")
	ResponseEntity<OrderView> find(@PathVariable UUID id) {
		return ResponseEntity.of(orders.find(id).map(OrderView::of));
	}

	/**
	 * A rejected order is a correct answer, so it is a 4xx and does not count against the
	 * availability SLO. A failed one is our fault, so it is a 5xx and does.
	 */
	private static HttpStatus httpStatus(Status status) {
		return switch (status) {
			case CONFIRMED -> HttpStatus.CREATED;
			case REJECTED -> HttpStatus.CONFLICT;
			case PENDING, FAILED -> HttpStatus.SERVICE_UNAVAILABLE;
		};
	}

	record OrderRequest(@NotBlank @Size(max = 40) String sku, @Min(1) @Max(100) int quantity) {
	}

	record OrderView(UUID id, String sku, int quantity, Status status, Instant createdAt) {

		static OrderView of(Order order) {
			return new OrderView(order.getId(), order.getSku(), order.getQuantity(), order.getStatus(),
					order.getCreatedAt());
		}

	}

}
