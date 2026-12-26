package dev.obsdemo.orders;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "orders")
class Order {

	enum Status {

		/** Saved, inventory not answered yet. */
		PENDING,
		/** Inventory reserved the stock. */
		CONFIRMED,
		/** Inventory answered, and the order cannot be filled. */
		REJECTED,
		/** Inventory did not give a usable answer. */
		FAILED

	}

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	private String sku;

	private int quantity;

	@Enumerated(EnumType.STRING)
	private Status status;

	private Instant createdAt;

	protected Order() {
	}

	Order(String sku, int quantity) {
		this.sku = sku;
		this.quantity = quantity;
		this.status = Status.PENDING;
		this.createdAt = Instant.now();
	}

	void finish(Status result) {
		this.status = result;
	}

	UUID getId() {
		return id;
	}

	String getSku() {
		return sku;
	}

	int getQuantity() {
		return quantity;
	}

	Status getStatus() {
		return status;
	}

	Instant getCreatedAt() {
		return createdAt;
	}

}
