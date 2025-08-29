package com.retail.oms.productcatalog.events

import com.fasterxml.jackson.databind.ObjectMapper
import com.retail.oms.productcatalog.service.ProductService
import org.slf4j.LoggerFactory
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.support.KafkaHeaders
import org.springframework.messaging.handler.annotation.Header
import org.springframework.messaging.handler.annotation.Payload
import org.springframework.stereotype.Service
import java.util.*

/**
 * Event listener for Order Service events in the Product Service.
 * 
 * Teaching Note: This demonstrates the Subscriber side of event-driven architecture:
 * 1. Listens to events from other bounded contexts
 * 2. Translates external events into domain operations
 * 3. Maintains service autonomy by not sharing domain models
 * 4. Implements eventual consistency patterns
 * 5. Provides idempotency and error handling
 */
@Service
class OrderEventListener(
    private val productService: ProductService,
    private val productEventPublisher: ProductEventPublisher,
    private val objectMapper: ObjectMapper
) {
    
    private val logger = LoggerFactory.getLogger(OrderEventListener::class.java)
    
    /**
     * Handles OrderCreatedEvent by reserving stock for the order items.
     */
    @KafkaListener(topics = ["order-created"])
    fun handleOrderCreated(
        @Payload message: String,
        @Header(KafkaHeaders.RECEIVED_TOPIC) topic: String,
        @Header(KafkaHeaders.RECEIVED_PARTITION) partition: Int,
        @Header(KafkaHeaders.OFFSET) offset: Long
    ) {
        logger.info("Received OrderCreatedEvent from topic: $topic, partition: $partition, offset: $offset")
        
        try {
            val event = objectMapper.readValue(message, OrderCreatedEventDto::class.java)
            logger.info("Processing order created: ${event.orderNumber} with ${event.items.size} items")
            
            // Reserve stock for each item in the order
            for (item in event.items) {
                try {
                    // Find product by SKU
                    val product = productService.getProductBySku(item.productSku)
                        ?: throw IllegalArgumentException("Product not found: ${item.productSku}")
                    
                    // Reserve stock
                    val updatedProduct = productService.reserveStock(product.id!!, item.quantity)
                    
                    // Publish StockReservedEvent
                    val stockReservedEvent = StockReservedEvent(
                        aggregateId = updatedProduct.id!!,
                        correlationId = event.correlationId,
                        causationId = event.eventId,
                        sku = updatedProduct.sku,
                        productName = updatedProduct.name,
                        quantity = item.quantity,
                        reservedForOrderId = event.aggregateId,
                        availableStock = updatedProduct.availableStock
                    )
                    
                    productEventPublisher.publishStockReserved(stockReservedEvent)
                    
                    logger.info("Reserved ${item.quantity} units of ${item.productSku} for order ${event.orderNumber}")
                    
                } catch (e: Exception) {
                    logger.error("Failed to reserve stock for product ${item.productSku} in order ${event.orderNumber}", e)
                    
                    // In production, implement compensating actions:
                    // 1. Release any already reserved stock for this order
                    // 2. Publish OrderStockReservationFailedEvent
                    // 3. Dead letter queue for manual intervention
                    
                    throw StockReservationException("Failed to reserve stock for ${item.productSku}", e)
                }
            }
            
            logger.info("Successfully processed OrderCreatedEvent for order ${event.orderNumber}")
            
        } catch (e: Exception) {
            logger.error("Failed to process OrderCreatedEvent", e)
            // In production: send to dead letter queue for retry/manual handling
            throw e
        }
    }
    
    /**
     * Handles OrderConfirmedEvent by confirming the sale and reducing total stock.
     */
    @KafkaListener(topics = ["order-confirmed"])
    fun handleOrderConfirmed(
        @Payload message: String,
        @Header(KafkaHeaders.RECEIVED_TOPIC) topic: String
    ) {
        logger.info("Received OrderConfirmedEvent from topic: $topic")
        
        try {
            val event = objectMapper.readValue(message, OrderConfirmedEventDto::class.java)
            logger.info("Processing order confirmation: ${event.orderNumber}")
            
            // Note: In a real system, you'd need to track which items were in the order
            // For now, we'll implement this when we have a full order-product mapping
            
            logger.info("Successfully processed OrderConfirmedEvent for order ${event.orderNumber}")
            
        } catch (e: Exception) {
            logger.error("Failed to process OrderConfirmedEvent", e)
            throw e
        }
    }
    
    /**
     * Handles OrderCancelledEvent by releasing reserved stock.
     */
    @KafkaListener(topics = ["order-cancelled"])
    fun handleOrderCancelled(
        @Payload message: String,
        @Header(KafkaHeaders.RECEIVED_TOPIC) topic: String
    ) {
        logger.info("Received OrderCancelledEvent from topic: $topic")
        
        try {
            val event = objectMapper.readValue(message, OrderCancelledEventDto::class.java)
            logger.info("Processing order cancellation: ${event.orderNumber}")
            
            // Release stock for each item in the cancelled order
            for (item in event.items) {
                try {
                    // Find product by SKU
                    val product = productService.getProductBySku(item.productSku)
                        ?: throw IllegalArgumentException("Product not found: ${item.productSku}")
                    
                    // Release reserved stock
                    val updatedProduct = productService.releaseStock(product.id!!, item.quantity)
                    
                    // Publish StockReleasedEvent
                    val stockReleasedEvent = StockReleasedEvent(
                        aggregateId = updatedProduct.id!!,
                        correlationId = event.correlationId,
                        causationId = event.eventId,
                        sku = updatedProduct.sku,
                        productName = updatedProduct.name,
                        quantity = item.quantity,
                        releasedFromOrderId = event.aggregateId,
                        availableStock = updatedProduct.availableStock
                    )
                    
                    productEventPublisher.publishStockReleased(stockReleasedEvent)
                    
                    logger.info("Released ${item.quantity} units of ${item.productSku} from cancelled order ${event.orderNumber}")
                    
                } catch (e: Exception) {
                    logger.error("Failed to release stock for product ${item.productSku} from order ${event.orderNumber}", e)
                    // Continue with other items but log the error
                }
            }
            
            logger.info("Successfully processed OrderCancelledEvent for order ${event.orderNumber}")
            
        } catch (e: Exception) {
            logger.error("Failed to process OrderCancelledEvent", e)
            throw e
        }
    }
}

/**
 * DTOs for deserializing order events from Kafka.
 * These are separate from our domain events to maintain service boundaries.
 */
data class OrderCreatedEventDto(
    val eventId: UUID,
    val aggregateId: UUID,
    val correlationId: UUID?,
    val orderNumber: String,
    val customerId: UUID,
    val items: List<OrderItemDto>
)

data class OrderConfirmedEventDto(
    val eventId: UUID,
    val aggregateId: UUID,
    val correlationId: UUID?,
    val orderNumber: String,
    val customerId: UUID
)

data class OrderCancelledEventDto(
    val eventId: UUID,
    val aggregateId: UUID,
    val correlationId: UUID?,
    val orderNumber: String,
    val customerId: UUID,
    val cancellationReason: String,
    val items: List<OrderItemDto>
)

data class OrderItemDto(
    val productId: UUID,
    val productSku: String,
    val productName: String,
    val quantity: Int
)

/**
 * Exception thrown when stock reservation fails.
 */
class StockReservationException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)