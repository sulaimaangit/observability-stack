package dev.obsdemo.inventory;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
class Stock {

	@Id
	private String sku;

	private int available;

	protected Stock() {
	}

	String getSku() {
		return sku;
	}

	int getAvailable() {
		return available;
	}

}
