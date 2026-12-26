package dev.obsdemo.inventory.fault;

import jakarta.validation.Valid;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/fault")
@ConditionalOnProperty("fault-injection.enabled")
class FaultController {

	private final FaultInterceptor faults;

	FaultController(FaultInterceptor faults) {
		this.faults = faults;
	}

	@GetMapping
	Fault current() {
		return faults.current();
	}

	@PutMapping
	Fault set(@Valid @RequestBody Fault fault) {
		faults.set(fault);
		return fault;
	}

	@DeleteMapping
	Fault clear() {
		faults.set(Fault.NONE);
		return Fault.NONE;
	}

}
