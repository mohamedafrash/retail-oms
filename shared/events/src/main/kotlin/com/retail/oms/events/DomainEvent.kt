package com.retail.oms.events

import com.fasterxml.jackson.annotation.JsonTypeInfo
import java.time.LocalDateTime
import java.util.*

/**
 * Base interface for all domain events.
 * 
 * Teaching Note: Domain events are crucial for microservices because:
 * 1. They enable loose coupling between services
 * 2. They provide audit trails
 * 3. They enable event sourcing patterns
 * 4. They support eventual consistency
 */
@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.PROPERTY,
    property = "eventType"
)
interface DomainEvent {
    val eventId: UUID
    val aggregateId: UUID
    val aggregateType: String
    val eventType: String
    val occurredAt: LocalDateTime
    val version: Long
    val correlationId: String?
    val userId: UUID?
}

/**
 * Abstract base implementation of DomainEvent.
 */
abstract class BaseDomainEvent(
    override val aggregateId: UUID,
    override val aggregateType: String,
    override val eventType: String,
    override val version: Long,
    override val correlationId: String? = null,
    override val userId: UUID? = null,
    override val eventId: UUID = UUID.randomUUID(),
    override val occurredAt: LocalDateTime = LocalDateTime.now()
) : DomainEvent

/**
 * Product-related events
 */
data class ProductCreatedEvent(
    val productId: UUID,
    val name: String,
    val price: Double,
    val initialStock: Int,
    override val correlationId: String? = null,
    override val userId: UUID? = null
) : BaseDomainEvent(
    aggregateId = productId,
    aggregateType = "Product",
    eventType = "ProductCreated",
    version = 1,
    correlationId = correlationId,
    userId = userId
)

data class ProductStockUpdatedEvent(
    val productId: UUID,
    val previousStock: Int,
    val newStock: Int,
    val reason: String,
    override val correlationId: String? = null,
    override val userId: UUID? = null
) : BaseDomainEvent(
    aggregateId = productId,
    aggregateType = "Product", 
    eventType = "ProductStockUpdated",
    version = 1,
    correlationId = correlationId,
    userId = userId
)

/**
 * Order-related events
 */
data class OrderCreatedEvent(
    val orderId: UUID,
    val customerId: UUID,
    val items: List<OrderItem>,
    val totalAmount: Double,
    override val correlationId: String? = null,
    override val userId: UUID? = null
) : BaseDomainEvent(
    aggregateId = orderId,
    aggregateType = "Order",
    eventType = "OrderCreated", 
    version = 1,
    correlationId = correlationId,
    userId = userId
)

data class OrderStatusChangedEvent(
    val orderId: UUID,
    val previousStatus: String,
    val newStatus: String,
    val reason: String? = null,
    override val correlationId: String? = null,
    override val userId: UUID? = null
) : BaseDomainEvent(
    aggregateId = orderId,
    aggregateType = "Order",
    eventType = "OrderStatusChanged",
    version = 1,
    correlationId = correlationId,
    userId = userId
)

/**
 * Payment-related events
 */
data class PaymentProcessedEvent(
    val paymentId: UUID,
    val orderId: UUID,
    val amount: Double,
    val status: String,
    val paymentMethod: String,
    override val correlationId: String? = null,
    override val userId: UUID? = null
) : BaseDomainEvent(
    aggregateId = paymentId,
    aggregateType = "Payment",
    eventType = "PaymentProcessed",
    version = 1,
    correlationId = correlationId,
    userId = userId
)

/**
 * Data classes for event payloads
 */
data class OrderItem(
    val productId: UUID,
    val quantity: Int,
    val unitPrice: Double
)