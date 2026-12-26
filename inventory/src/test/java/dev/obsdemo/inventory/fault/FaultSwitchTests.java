package dev.obsdemo.inventory.fault;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

class FaultSwitchTests {

	private final WebApplicationContextRunner app = new WebApplicationContextRunner()
		.withUserConfiguration(Api.class, FaultConfiguration.class, FaultController.class);

	@Test
	void switchDoesNotExistByDefault() {
		app.run(context -> {
			assertThat(context).doesNotHaveBean(FaultController.class).doesNotHaveBean(FaultInterceptor.class);
			mvc(context).perform(get("/admin/fault")).andExpect(status().isNotFound());
		});
	}

	@Test
	void breaksOnlyWhileAFaultIsSet() {
		app.withPropertyValues("fault-injection.enabled=true").run(context -> {
			MockMvc mvc = mvc(context);
			mvc.perform(get("/api/ping")).andExpect(status().isOk());

			mvc.perform(setFault(1, 0)).andExpect(status().isOk());
			mvc.perform(get("/api/ping")).andExpect(status().isInternalServerError());

			mvc.perform(delete("/admin/fault")).andExpect(status().isOk());
			mvc.perform(get("/api/ping")).andExpect(status().isOk());
		});
	}

	@Test
	void addsDelay() {
		app.withPropertyValues("fault-injection.enabled=true").run(context -> {
			MockMvc mvc = mvc(context);
			mvc.perform(setFault(0, 200)).andExpect(status().isOk());

			long start = System.nanoTime();
			mvc.perform(get("/api/ping")).andExpect(status().isOk());
			assertThat((System.nanoTime() - start) / 1_000_000).isGreaterThanOrEqualTo(200);
		});
	}

	@Test
	void refusesImpossibleValues() {
		app.withPropertyValues("fault-injection.enabled=true").run(context -> {
			mvc(context).perform(setFault(1.5, 0)).andExpect(status().isBadRequest());
			mvc(context).perform(setFault(0, 60_000)).andExpect(status().isBadRequest());
		});
	}

	private static MockMvc mvc(WebApplicationContext context) {
		return MockMvcBuilders.webAppContextSetup(context).build();
	}

	private static org.springframework.test.web.servlet.RequestBuilder setFault(double errorRate, int latencyMs) {
		return put("/admin/fault").contentType(MediaType.APPLICATION_JSON)
			.content("{\"errorRate\":%s,\"latencyMs\":%s}".formatted(errorRate, latencyMs));
	}

	@EnableWebMvc
	@RestController
	static class Api {

		@GetMapping("/api/ping")
		String ping() {
			return "ok";
		}

	}

}
