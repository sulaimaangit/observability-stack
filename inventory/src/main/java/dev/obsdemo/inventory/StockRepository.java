package dev.obsdemo.inventory;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface StockRepository extends JpaRepository<Stock, String> {

	/**
	 * Checks and subtracts in one statement, so two concurrent requests cannot both take
	 * the last item. Returns 0 when the SKU is unknown or there is not enough stock.
	 */
	@Modifying
	@Query("update Stock s set s.available = s.available - :quantity where s.sku = :sku and s.available >= :quantity")
	int reserve(String sku, int quantity);

}
