package com.retail.oms.order.events

import com.fasterxml.jackson.annotation.JsonProperty
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.*

/**
 * Domain events for Order Service.
 * 
 * Teaching Note: Domain events represent significant business occurrences that:
 * 1. Capture important state changes in the domain
 * 2. Enable loose coupling between bounded contexts
 * 3. Support eventual consistency patterns
 * 4. Provide audit trail and event sourcing capabilities
 */

/**
 * Base interface for all domain events.
 */
interface DomainEvent {
    val eventId: UUID
    val eventType: String
    val aggregateId: UUID
    val aggregateType: String
    val eventVersion: Int
    val eventTimestamp: LocalDateTime
    val correlationId: UUID?
    val causationId: UUID?
}

/**
 * Event published when an order is created.
 * This triggers stock reservation in the Product Service.
 */
data class OrderCreatedEvent(
    @JsonProperty("eventId") override val eventId: UUID = UUID.randomUUID(),
    @JsonProperty("eventType") override val eventType: String = "OrderCreated",
    @JsonProperty("aggregateId") override val aggregateId: UUID, // Order ID
    @JsonProperty("aggregateType") override val aggregateType: String = "Order",
    @JsonProperty("eventVersion") override val eventVersion: Int = 1,
    @JsonProperty("eventTimestamp") override val eventTimestamp: LocalDateTime = LocalDateTime.now(),
    @JsonProperty("correlationId") override val correlationId: UUID?,
    @JsonProperty("causationId") override val causationId: UUID?,
    
    // Business data
    @JsonProperty("customerId") val customerId: UUID,
    @JsonProperty("orderNumber") val orderNumber: String,
    @JsonProperty("totalAmount") val totalAmount: BigDecimal,
    @JsonProperty("items") val items: List<OrderItemEvent>,
    @JsonProperty("shippingAddress") val shippingAddress: AddressEvent
) : DomainEvent

/**
 * Event published when an order is confirmed after payment.
 */
data class OrderConfirmedEvent(
    @JsonProperty("eventId") override val eventId: UUID = UUID.randomUUID(),
    @JsonProperty("eventType") override val eventType: String = "OrderConfirmed",
    @JsonProperty("aggregateId") override val aggregateId: UUID,
    @JsonProperty("aggregateType") override val aggregateType: String = "Order",
    @JsonProperty("eventVersion") override val eventVersion: Int = 1,
    @JsonProperty("eventTimestamp") override val eventTimestamp: LocalDateTime = LocalDateTime.now(),
    @JsonProperty("correlationId") override val correlationId: UUID?,
    @JsonProperty("causationId") override val causationId: UUID?,
    
    @JsonProperty("customerId") val customerId: UUID,
    @JsonProperty("orderNumber") val orderNumber: String,
    @JsonProperty("totalAmount") val totalAmount: BigDecimal
) : DomainEvent

/**
 * Event published when an order is cancelled.
 * This triggers stock release in the Product Service.
 */
data class OrderCancelledEvent(
    @JsonProperty("eventId") override val eventId: UUID = UUID.randomUUID(),
    @JsonProperty("eventType") override val eventType: String = "OrderCancelled", 
    @JsonProperty("aggregateId") override val aggregateId: UUID,
    @JsonProperty("aggregateType") override val aggregateType: String = "Order",
    @JsonProperty("eventVersion") override val eventVersion: Int = 1,
    @JsonProperty("eventTimestamp") override val eventTimestamp: LocalDateTime = LocalDateTime.now(),
    @JsonProperty("correlationId") override val correlationId: UUID?,
    @JsonProperty("causationId") override val causationId: UUID?,
    
    @JsonProperty("customerId") val customerId: UUID,
    @JsonProperty("orderNumber") val orderNumber: String,
    @JsonProperty("cancellationReason") val cancellationReason: String,
    @JsonProperty("items") val items: List<OrderItemEvent>
) : DomainEvent

/**
 * Event published when an order is shipped.
 */
data class OrderShippedEvent(
    @JsonProperty("eventId") override val eventId: UUID = UUID.randomUUID(),
    @JsonProperty("eventType") override val eventType: String = "OrderShipped",
    @JsonProperty("aggregateId") override val aggregateId: UUID,
    @JsonProperty("aggregateType") override val aggregateType: String = "Order",
    @JsonProperty("eventVersion") override val eventVersion: Int = 1,
    @JsonProperty("eventTimestamp") override val eventTimestamp: LocalDateTime = LocalDateTime.now(),
    @JsonProperty("correlationId") override val correlationId: UUID?,
    @JsonProperty("causationId") override val causationId: UUID?,
    
    @JsonProperty("customerId") val customerId: UUID,
    @JsonProperty("orderNumber") val orderNumber: String,
    @JsonProperty("trackingNumber") val trackingNumber: String
) : DomainEvent

/**
 * Value object representing an order item in events.
 */
data class OrderItemEvent(
    @JsonProperty("productId") val productId: UUID,
    @JsonProperty("productSku") val productSku: String,
    @JsonProperty("productName") val productName: String,
    @JsonProperty("quantity") val quantity: Int,
    @JsonProperty("unitPrice") val unitPrice: BigDecimal
)

/**
 * Value object representing shipping address in events.
 */
data class AddressEvent(
    @JsonProperty("street") val street: String,
    @JsonProperty("city") val city: String,
    @JsonProperty("postalCode") val postalCode: String,
    @JsonProperty("country") val country: String
)