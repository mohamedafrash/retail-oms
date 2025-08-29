package com.retail.oms.productcatalog.events

import com.fasterxml.jackson.annotation.JsonProperty
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.*

/**
 * Domain events for Product Catalog Service.
 * 
 * Teaching Note: These events represent the Product Service's response to
 * business operations and enable other services to react to inventory changes.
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
 * Event published when a product is created.
 */
data class ProductCreatedEvent(
    @JsonProperty("eventId") override val eventId: UUID = UUID.randomUUID(),
    @JsonProperty("eventType") override val eventType: String = "ProductCreated",
    @JsonProperty("aggregateId") override val aggregateId: UUID, // Product ID
    @JsonProperty("aggregateType") override val aggregateType: String = "Product",
    @JsonProperty("eventVersion") override val eventVersion: Int = 1,
    @JsonProperty("eventTimestamp") override val eventTimestamp: LocalDateTime = LocalDateTime.now(),
    @JsonProperty("correlationId") override val correlationId: UUID?,
    @JsonProperty("causationId") override val causationId: UUID?,
    
    // Business data
    @JsonProperty("sku") val sku: String,
    @JsonProperty("name") val name: String,
    @JsonProperty("description") val description: String,
    @JsonProperty("price") val price: BigDecimal,
    @JsonProperty("category") val category: String,
    @JsonProperty("initialStock") val initialStock: Int
) : DomainEvent

/**
 * Event published when stock is reserved for an order.
 * This is typically triggered by an OrderCreatedEvent.
 */
data class StockReservedEvent(
    @JsonProperty("eventId") override val eventId: UUID = UUID.randomUUID(),
    @JsonProperty("eventType") override val eventType: String = "StockReserved",
    @JsonProperty("aggregateId") override val aggregateId: UUID,
    @JsonProperty("aggregateType") override val aggregateType: String = "Product",
    @JsonProperty("eventVersion") override val eventVersion: Int = 1,
    @JsonProperty("eventTimestamp") override val eventTimestamp: LocalDateTime = LocalDateTime.now(),
    @JsonProperty("correlationId") override val correlationId: UUID?,
    @JsonProperty("causationId") override val causationId: UUID?,
    
    @JsonProperty("sku") val sku: String,
    @JsonProperty("productName") val productName: String,
    @JsonProperty("quantity") val quantity: Int,
    @JsonProperty("reservedForOrderId") val reservedForOrderId: UUID,
    @JsonProperty("availableStock") val availableStock: Int
) : DomainEvent

/**
 * Event published when reserved stock is released (order cancelled).
 */
data class StockReleasedEvent(
    @JsonProperty("eventId") override val eventId: UUID = UUID.randomUUID(),
    @JsonProperty("eventType") override val eventType: String = "StockReleased",
    @JsonProperty("aggregateId") override val aggregateId: UUID,
    @JsonProperty("aggregateType") override val aggregateType: String = "Product",
    @JsonProperty("eventVersion") override val eventVersion: Int = 1,
    @JsonProperty("eventTimestamp") override val eventTimestamp: LocalDateTime = LocalDateTime.now(),
    @JsonProperty("correlationId") override val correlationId: UUID?,
    @JsonProperty("causationId") override val causationId: UUID?,
    
    @JsonProperty("sku") val sku: String,
    @JsonProperty("productName") val productName: String,
    @JsonProperty("quantity") val quantity: Int,
    @JsonProperty("releasedFromOrderId") val releasedFromOrderId: UUID,
    @JsonProperty("availableStock") val availableStock: Int
) : DomainEvent

/**
 * Event published when a sale is confirmed and stock is permanently reduced.
 * This is typically triggered by an OrderConfirmedEvent.
 */
data class SaleConfirmedEvent(
    @JsonProperty("eventId") override val eventId: UUID = UUID.randomUUID(),
    @JsonProperty("eventType") override val eventType: String = "SaleConfirmed",
    @JsonProperty("aggregateId") override val aggregateId: UUID,
    @JsonProperty("aggregateType") override val aggregateType: String = "Product",
    @JsonProperty("eventVersion") override val eventVersion: Int = 1,
    @JsonProperty("eventTimestamp") override val eventTimestamp: LocalDateTime = LocalDateTime.now(),
    @JsonProperty("correlationId") override val correlationId: UUID?,
    @JsonProperty("causationId") override val causationId: UUID?,
    
    @JsonProperty("sku") val sku: String,
    @JsonProperty("productName") val productName: String,
    @JsonProperty("quantity") val quantity: Int,
    @JsonProperty("confirmedForOrderId") val confirmedForOrderId: UUID,
    @JsonProperty("totalStock") val totalStock: Int,
    @JsonProperty("availableStock") val availableStock: Int
) : DomainEvent

/**
 * Event published when inventory runs low and requires attention.
 */
data class LowStockAlertEvent(
    @JsonProperty("eventId") override val eventId: UUID = UUID.randomUUID(),
    @JsonProperty("eventType") override val eventType: String = "LowStockAlert",
    @JsonProperty("aggregateId") override val aggregateId: UUID,
    @JsonProperty("aggregateType") override val aggregateType: String = "Product",
    @JsonProperty("eventVersion") override val eventVersion: Int = 1,
    @JsonProperty("eventTimestamp") override val eventTimestamp: LocalDateTime = LocalDateTime.now(),
    @JsonProperty("correlationId") override val correlationId: UUID?,
    @JsonProperty("causationId") override val causationId: UUID?,
    
    @JsonProperty("sku") val sku: String,
    @JsonProperty("productName") val productName: String,
    @JsonProperty("currentStock") val currentStock: Int,
    @JsonProperty("availableStock") val availableStock: Int,
    @JsonProperty("threshold") val threshold: Int = 10
) : DomainEvent

/**
 * Event published when a product is updated.
 */
data class ProductUpdatedEvent(
    @JsonProperty("eventId") override val eventId: UUID = UUID.randomUUID(),
    @JsonProperty("eventType") override val eventType: String = "ProductUpdated",
    @JsonProperty("aggregateId") override val aggregateId: UUID,
    @JsonProperty("aggregateType") override val aggregateType: String = "Product",
    @JsonProperty("eventVersion") override val eventVersion: Int = 1,
    @JsonProperty("eventTimestamp") override val eventTimestamp: LocalDateTime = LocalDateTime.now(),
    @JsonProperty("correlationId") override val correlationId: UUID?,
    @JsonProperty("causationId") override val causationId: UUID?,
    
    @JsonProperty("sku") val sku: String,
    @JsonProperty("changes") val changes: Map<String, Any>
) : DomainEvent