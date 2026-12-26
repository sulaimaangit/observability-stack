package dev.obsdemo.inventory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class StockService {

	private static final Logger log = LoggerFactory.getLogger(StockService.class);

	private final StockRepository stock;

	StockService(StockRepository stock) {
		this.stock = stock;
	}

	@Transactional(readOnly = true)
	StockView find(String sku) {
		return view(sku);
	}

	@Transactional
	StockView reserve(String sku, int quantity) {
		int updated = stock.reserve(sku, quantity);
		StockView current = view(sku);
		if (updated == 0) {
			log.info("Not enough stock sku={} requested={} available={}", sku, quantity, current.available());
			throw new OutOfStockException(sku);
		}
		log.info("Reserved stock sku={} quantity={}", sku, quantity);
		return current;
	}

	private StockView view(String sku) {
		return stock.findById(sku)
			.map(found -> new StockView(found.getSku(), found.getAvailable()))
			.orElseThrow(() -> new UnknownSkuException(sku));
	}

	record StockView(String sku, int available) {
	}

	static class UnknownSkuException extends RuntimeException {

		UnknownSkuException(String sku) {
			super("Unknown SKU: " + sku);
		}

	}

	static class OutOfStockException extends RuntimeException {

		OutOfStockException(String sku) {
			super("Not enough stock for SKU: " + sku);
		}

	}

}
