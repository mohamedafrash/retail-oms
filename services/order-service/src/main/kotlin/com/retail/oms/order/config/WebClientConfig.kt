package com.retail.oms.order.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.reactive.function.client.WebClient
import java.time.Duration

/**
 * Configuration for WebClient used in inter-service communication.
 * 
 * Teaching Note: This demonstrates:
 * 1. WebClient configuration for microservices
 * 2. Timeout configuration for resilience
 * 3. Common HTTP client settings
 */
@Configuration
class WebClientConfig {

    @Bean
    fun webClientBuilder(): WebClient.Builder {
        return WebClient.builder()
            .codecs { configurer ->
                configurer.defaultCodecs().maxInMemorySize(1024 * 1024) // 1MB buffer
            }
    }
}