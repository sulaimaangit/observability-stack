package dev.obsdemo.orders;

import java.util.Optional;
import java.util.UUID;

import dev.obsdemo.orders.InventoryClient.InventoryUnavailableException;
import dev.obsdemo.orders.Order.Status;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
class OrderService {

	private static final Logger log = LoggerFactory.getLogger(OrderService.class);

	private final OrderRepository orders;

	private final InventoryClient inventory;

	OrderService(OrderRepository orders, InventoryClient inventory) {
		this.orders = orders;
		this.inventory = inventory;
	}

	/**
	 * Deliberately not @Transactional. Each save commits on its own, so no database
	 * connection is held while waiting for inventory. A slow inventory would otherwise use
	 * up the connection pool and break requests that never call it.
	 */
	Order place(String sku, int quantity) {
		Order order = orders.save(new Order(sku, quantity));
		order.finish(reserve(order));
		return orders.save(order);
	}

	Optional<Order> find(UUID id) {
		return orders.findById(id);
	}

	private Status reserve(Order order) {
		try {
			InventoryClient.Result result = inventory.reserve(order.getSku(), order.getQuantity());
			log.info("Order answered by inventory orderId={} sku={} result={}", order.getId(), order.getSku(), result);
			return result == InventoryClient.Result.RESERVED ? Status.CONFIRMED : Status.REJECTED;
		}
		catch (InventoryUnavailableException ex) {
			log.error("Order failed orderId={} sku={} reason={}", order.getId(), order.getSku(), ex.getMessage());
			return Status.FAILED;
		}
	}

}
