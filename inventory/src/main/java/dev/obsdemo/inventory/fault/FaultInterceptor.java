package dev.obsdemo.inventory.fault;

import java.util.concurrent.ThreadLocalRandom;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.HandlerInterceptor;

/** Applies the current fault to API requests. Does nothing until a fault is set. */
class FaultInterceptor implements HandlerInterceptor {

	private static final Logger log = LoggerFactory.getLogger(FaultInterceptor.class);

	private volatile Fault fault = Fault.NONE;

	Fault current() {
		return fault;
	}

	void set(Fault fault) {
		this.fault = fault;
		log.warn("Fault switch changed errorRate={} latencyMs={}", fault.errorRate(), fault.latencyMs());
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
			throws Exception {
		Fault active = fault;
		if (active.latencyMs() > 0) {
			log.warn("Injected delay latencyMs={}", active.latencyMs());
			Thread.sleep(active.latencyMs());
		}
		if (ThreadLocalRandom.current().nextDouble() < active.errorRate()) {
			log.error("Injected failure path={}", request.getRequestURI());
			response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
			return false;
		}
		return true;
	}

}
