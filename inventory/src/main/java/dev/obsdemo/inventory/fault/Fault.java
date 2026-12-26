package dev.obsdemo.inventory.fault;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * What to break: the share of API requests that fail, from 0 to 1, and the delay added to
 * every one of them.
 */
record Fault(@DecimalMin("0") @DecimalMax("1") double errorRate, @Min(0) @Max(10_000) int latencyMs) {

	static final Fault NONE = new Fault(0, 0);

}
