package com.retail.oms.payment.events

import com.fasterxml.jackson.annotation.JsonProperty
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.*

/**
 * Domain events for Payment Service.
 * 
 * Teaching Note: Payment events are critical for:
 * 1. Order confirmation and fulfillment
 * 2. Inventory management
 * 3. Customer notifications
 * 4. Accounting and financial reporting
 * 5. Fraud detection and monitoring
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
 * Event published when payment is successfully completed.
 * This triggers order confirmation in Order Service.
 */
data class PaymentCompletedEvent(
    @JsonProperty("eventId") override val eventId: UUID = UUID.randomUUID(),
    @JsonProperty("eventType") override val eventType: String = "PaymentCompleted",
    @JsonProperty("aggregateId") override val aggregateId: UUID, // Payment ID
    @JsonProperty("aggregateType") override val aggregateType: String = "Payment",
    @JsonProperty("eventVersion") override val eventVersion: Int = 1,
    @JsonProperty("eventTimestamp") override val eventTimestamp: LocalDateTime = LocalDateTime.now(),
    @JsonProperty("correlationId") override val correlationId: UUID?,
    @JsonProperty("causationId") override val causationId: UUID?,
    
    // Business data
    @JsonProperty("orderId") val orderId: UUID,
    @JsonProperty("customerId") val customerId: UUID,
    @JsonProperty("amount") val amount: BigDecimal,
    @JsonProperty("currency") val currency: String,
    @JsonProperty("method") val method: String,
    @JsonProperty("transactionId") val transactionId: String
) : DomainEvent

/**
 * Event published when payment fails.
 * This triggers order cancellation and stock release.
 */
data class PaymentFailedEvent(
    @JsonProperty("eventId") override val eventId: UUID = UUID.randomUUID(),
    @JsonProperty("eventType") override val eventType: String = "PaymentFailed",
    @JsonProperty("aggregateId") override val aggregateId: UUID,
    @JsonProperty("aggregateType") override val aggregateType: String = "Payment",
    @JsonProperty("eventVersion") override val eventVersion: Int = 1,
    @JsonProperty("eventTimestamp") override val eventTimestamp: LocalDateTime = LocalDateTime.now(),
    @JsonProperty("correlationId") override val correlationId: UUID?,
    @JsonProperty("causationId") override val causationId: UUID?,
    
    @JsonProperty("orderId") val orderId: UUID,
    @JsonProperty("customerId") val customerId: UUID,
    @JsonProperty("amount") val amount: BigDecimal,
    @JsonProperty("failureReason") val failureReason: String
) : DomainEvent

/**
 * Event published when a refund is processed.
 */
data class RefundProcessedEvent(
    @JsonProperty("eventId") override val eventId: UUID = UUID.randomUUID(),
    @JsonProperty("eventType") override val eventType: String = "RefundProcessed",
    @JsonProperty("aggregateId") override val aggregateId: UUID,
    @JsonProperty("aggregateType") override val aggregateType: String = "Payment",
    @JsonProperty("eventVersion") override val eventVersion: Int = 1,
    @JsonProperty("eventTimestamp") override val eventTimestamp: LocalDateTime = LocalDateTime.now(),
    @JsonProperty("correlationId") override val correlationId: UUID?,
    @JsonProperty("causationId") override val causationId: UUID?,
    
    @JsonProperty("orderId") val orderId: UUID,
    @JsonProperty("customerId") val customerId: UUID,
    @JsonProperty("refundAmount") val refundAmount: BigDecimal,
    @JsonProperty("reason") val reason: String,
    @JsonProperty("refundTransactionId") val refundTransactionId: String
) : DomainEvent

/**
 * Event published when payment is initiated (for tracking).
 */
data class PaymentInitiatedEvent(
    @JsonProperty("eventId") override val eventId: UUID = UUID.randomUUID(),
    @JsonProperty("eventType") override val eventType: String = "PaymentInitiated",
    @JsonProperty("aggregateId") override val aggregateId: UUID,
    @JsonProperty("aggregateType") override val aggregateType: String = "Payment",
    @JsonProperty("eventVersion") override val eventVersion: Int = 1,
    @JsonProperty("eventTimestamp") override val eventTimestamp: LocalDateTime = LocalDateTime.now(),
    @JsonProperty("correlationId") override val correlationId: UUID?,
    @JsonProperty("causationId") override val causationId: UUID?,
    
    @JsonProperty("orderId") val orderId: UUID,
    @JsonProperty("customerId") val customerId: UUID,
    @JsonProperty("amount") val amount: BigDecimal,
    @JsonProperty("currency") val currency: String,
    @JsonProperty("method") val method: String
) : DomainEvent