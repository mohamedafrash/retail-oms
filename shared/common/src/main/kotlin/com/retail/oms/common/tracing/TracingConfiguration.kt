package com.retail.oms.common.tracing

import io.micrometer.observation.ObservationRegistry
import io.micrometer.tracing.Tracer
import org.springframework.boot.actuate.autoconfigure.tracing.ConditionalOnEnabledTracing
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.kafka.core.ProducerFactory
import org.springframework.kafka.core.ConsumerFactory
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.listener.ContainerProperties
import org.springframework.kafka.listener.ConcurrentMessageListenerContainer
import io.micrometer.tracing.Span
import io.micrometer.tracing.annotation.NewSpan
import io.micrometer.tracing.annotation.SpanTag
import org.springframework.stereotype.Component

/**
 * Distributed tracing configuration for retail-oms microservices.
 * 
 * Teaching Note: This demonstrates:
 * 1. Cross-service trace propagation
 * 2. Custom span creation for business operations
 * 3. Kafka message tracing
 * 4. Database operation tracing
 * 5. HTTP request correlation
 */
@Configuration
@ConditionalOnEnabledTracing
class TracingConfiguration {

    /**
     * Custom tracer bean for manual span creation
     */
    @Bean
    fun customTracer(tracer: Tracer, observationRegistry: ObservationRegistry): CustomTracer {
        return CustomTracer(tracer, observationRegistry)
    }
}

/**
 * Custom tracer for business-specific operations
 */
@Component
class CustomTracer(
    private val tracer: Tracer,
    private val observationRegistry: ObservationRegistry
) {
    
    /**
     * Create a span for business operations with custom tags
     */
    fun <T> traceBusinessOperation(
        operationName: String,
        tags: Map<String, String> = emptyMap(),
        operation: (Span) -> T
    ): T {
        val span = tracer.nextSpan()
            .name(operationName)
            .tag("span.kind", "business-operation")
        
        // Add custom tags
        tags.forEach { (key, value) ->
            span.tag(key, value)
        }
        
        return span.start().use { activeSpan ->
            try {
                operation(activeSpan)
            } catch (e: Exception) {
                activeSpan.tag("error", true)
                activeSpan.tag("error.message", e.message ?: "Unknown error")
                throw e
            }
        }
    }
    
    /**
     * Create a span for external service calls
     */
    fun <T> traceExternalCall(
        serviceName: String,
        method: String,
        url: String? = null,
        operation: (Span) -> T
    ): T {
        val span = tracer.nextSpan()
            .name("$serviceName.$method")
            .tag("span.kind", "client")
            .tag("service.name", serviceName)
            .tag("method", method)
        
        url?.let { span.tag("url", it) }
        
        return span.start().use { activeSpan ->
            try {
                operation(activeSpan)
            } catch (e: Exception) {
                activeSpan.tag("error", true)
                activeSpan.tag("error.message", e.message ?: "Unknown error")
                throw e
            }
        }
    }
    
    /**
     * Create a span for database operations
     */
    fun <T> traceDatabaseOperation(
        operation: String,
        table: String? = null,
        query: String? = null,
        dbOperation: (Span) -> T
    ): T {
        val span = tracer.nextSpan()
            .name("db.$operation")
            .tag("span.kind", "client")
            .tag("db.type", "postgresql")
            .tag("db.operation", operation)
        
        table?.let { span.tag("db.table", it) }
        query?.let { span.tag("db.statement", it) }
        
        return span.start().use { activeSpan ->
            try {
                dbOperation(activeSpan)
            } catch (e: Exception) {
                activeSpan.tag("error", true)
                activeSpan.tag("error.message", e.message ?: "Database error")
                throw e
            }
        }
    }
}

/**
 * Annotation for automatic span creation on service methods
 */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
@NewSpan
annotation class TraceService(
    val value: String = "",
    val operationType: String = "service-operation"
)

/**
 * Annotation for tagging span parameters
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)  
@SpanTag
annotation class TraceTag(val value: String)