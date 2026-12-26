package dev.obsdemo.inventory;

import dev.obsdemo.inventory.StockService.OutOfStockException;
import dev.obsdemo.inventory.StockService.StockView;
import dev.obsdemo.inventory.StockService.UnknownSkuException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stock/{sku}")
class StockController {

	private final StockService stock;

	StockController(StockService stock) {
		this.stock = stock;
	}

	@GetMapping
	StockView find(@PathVariable String sku) {
		return stock.find(sku);
	}

	@PostMapping("/reserve")
	StockView reserve(@PathVariable String sku, @Valid @RequestBody ReserveRequest request) {
		return stock.reserve(sku, request.quantity());
	}

	@ExceptionHandler
	ProblemDetail unknownSku(UnknownSkuException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
	}

	@ExceptionHandler
	ProblemDetail outOfStock(OutOfStockException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
	}

	record ReserveRequest(@Min(1) @Max(100) int quantity) {
	}

}
