package com.retail.oms.productcatalog.events

import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.support.SendResult
import org.springframework.stereotype.Service
import java.util.*

/**
 * Event publisher for Product Catalog Service domain events.
 * 
 * Teaching Note: This service publishes events that other services can subscribe to,
 * enabling loose coupling and eventual consistency in the microservices architecture.
 */
@Service
class ProductEventPublisher(
    private val kafkaTemplate: KafkaTemplate<String, String>,
    private val objectMapper: ObjectMapper
) {
    
    private val logger = LoggerFactory.getLogger(ProductEventPublisher::class.java)
    
    companion object {
        const val PRODUCT_EVENTS_TOPIC = "product-events"
        const val PRODUCT_CREATED_TOPIC = "product-created"
        const val STOCK_RESERVED_TOPIC = "stock-reserved"
        const val STOCK_RELEASED_TOPIC = "stock-released"
        const val SALE_CONFIRMED_TOPIC = "sale-confirmed"
        const val LOW_STOCK_ALERT_TOPIC = "low-stock-alert"
    }
    
    /**
     * Publishes a ProductCreatedEvent.
     */
    fun publishProductCreated(event: ProductCreatedEvent) {
        publishEvent(PRODUCT_CREATED_TOPIC, event.aggregateId.toString(), event)
        logger.info("Published ProductCreatedEvent for product ${event.sku} (${event.aggregateId})")
    }
    
    /**
     * Publishes a StockReservedEvent.
     */
    fun publishStockReserved(event: StockReservedEvent) {
        publishEvent(STOCK_RESERVED_TOPIC, event.aggregateId.toString(), event)
        logger.info("Published StockReservedEvent for product ${event.sku} - reserved ${event.quantity} units")
    }
    
    /**
     * Publishes a StockReleasedEvent.
     */
    fun publishStockReleased(event: StockReleasedEvent) {
        publishEvent(STOCK_RELEASED_TOPIC, event.aggregateId.toString(), event)
        logger.info("Published StockReleasedEvent for product ${event.sku} - released ${event.quantity} units")
    }
    
    /**
     * Publishes a SaleConfirmedEvent.
     */
    fun publishSaleConfirmed(event: SaleConfirmedEvent) {
        publishEvent(SALE_CONFIRMED_TOPIC, event.aggregateId.toString(), event)
        logger.info("Published SaleConfirmedEvent for product ${event.sku} - sold ${event.quantity} units")
    }
    
    /**
     * Publishes a LowStockAlertEvent.
     */
    fun publishLowStockAlert(event: LowStockAlertEvent) {
        publishEvent(LOW_STOCK_ALERT_TOPIC, event.aggregateId.toString(), event)
        logger.warn("Published LowStockAlertEvent for product ${event.sku} - only ${event.availableStock} units remaining")
    }
    
    /**
     * Generic event publishing method with error handling.
     */
    private fun publishEvent(topic: String, key: String, event: DomainEvent) {
        try {
            val eventJson = objectMapper.writeValueAsString(event)
            
            kafkaTemplate.send(topic, key, eventJson)
                .whenComplete { result: SendResult<String, String>?, throwable: Throwable? ->
                    if (throwable != null) {
                        logger.error("Failed to publish event ${event.eventType} to topic $topic", throwable)
                    } else {
                        logger.debug("Successfully published event ${event.eventType} to topic $topic at offset ${result?.recordMetadata?.offset()}")
                    }
                }
            
        } catch (e: Exception) {
            logger.error("Failed to serialize or publish event ${event.eventType}", e)
            throw EventPublishingException("Failed to publish event ${event.eventType}", e)
        }
    }
}

/**
 * Exception thrown when event publishing fails.
 */
class EventPublishingException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)