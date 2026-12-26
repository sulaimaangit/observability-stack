package dev.obsdemo.inventory.fault;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Off unless fault-injection.enabled=true, so a normal deployment has no such endpoint. */
@Configuration
@ConditionalOnProperty("fault-injection.enabled")
class FaultConfiguration implements WebMvcConfigurer {

	private final FaultInterceptor interceptor = new FaultInterceptor();

	@Bean
	FaultInterceptor faultInterceptor() {
		return interceptor;
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(interceptor).addPathPatterns("/api/**");
	}

}
