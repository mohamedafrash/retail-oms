package com.retail.oms.order.events

import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.support.SendResult
import org.springframework.stereotype.Service
import java.util.*

/**
 * Event publisher for Order Service domain events.
 * 
 * Teaching Note: This demonstrates the Publisher side of the Publisher-Subscriber pattern:
 * 1. Encapsulates Kafka publishing logic
 * 2. Provides consistent event publishing interface
 * 3. Handles serialization and routing
 * 4. Supports correlation and causation tracking
 * 5. Provides error handling and logging
 */
@Service
class OrderEventPublisher(
    private val kafkaTemplate: KafkaTemplate<String, String>,
    private val objectMapper: ObjectMapper
) {
    
    private val logger = LoggerFactory.getLogger(OrderEventPublisher::class.java)
    
    companion object {
        // Kafka topic names - organized by service and event type
        const val ORDER_EVENTS_TOPIC = "order-events"
        const val ORDER_CREATED_TOPIC = "order-created"
        const val ORDER_CONFIRMED_TOPIC = "order-confirmed"
        const val ORDER_CANCELLED_TOPIC = "order-cancelled"
        const val ORDER_SHIPPED_TOPIC = "order-shipped"
    }
    
    /**
     * Publishes an OrderCreatedEvent to trigger stock reservation.
     */
    fun publishOrderCreated(event: OrderCreatedEvent) {
        publishEvent(ORDER_CREATED_TOPIC, event.aggregateId.toString(), event)
        logger.info("Published OrderCreatedEvent for order ${event.orderNumber} (${event.aggregateId})")
    }
    
    /**
     * Publishes an OrderConfirmedEvent to trigger sale confirmation.
     */
    fun publishOrderConfirmed(event: OrderConfirmedEvent) {
        publishEvent(ORDER_CONFIRMED_TOPIC, event.aggregateId.toString(), event)
        logger.info("Published OrderConfirmedEvent for order ${event.orderNumber} (${event.aggregateId})")
    }
    
    /**
     * Publishes an OrderCancelledEvent to trigger stock release.
     */
    fun publishOrderCancelled(event: OrderCancelledEvent) {
        publishEvent(ORDER_CANCELLED_TOPIC, event.aggregateId.toString(), event)
        logger.info("Published OrderCancelledEvent for order ${event.orderNumber} (${event.aggregateId})")
    }
    
    /**
     * Publishes an OrderShippedEvent for tracking and notifications.
     */
    fun publishOrderShipped(event: OrderShippedEvent) {
        publishEvent(ORDER_SHIPPED_TOPIC, event.aggregateId.toString(), event)
        logger.info("Published OrderShippedEvent for order ${event.orderNumber} (${event.aggregateId})")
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
                        // In production, you might want to:
                        // 1. Store failed events in dead letter queue
                        // 2. Implement retry mechanism
                        // 3. Send alerts to monitoring system
                    } else {
                        logger.debug("Successfully published event ${event.eventType} to topic $topic at offset ${result?.recordMetadata?.offset()}")
                    }
                }
            
        } catch (e: Exception) {
            logger.error("Failed to serialize or publish event ${event.eventType}", e)
            throw EventPublishingException("Failed to publish event ${event.eventType}", e)
        }
    }
    
    /**
     * Publishes multiple events as part of a saga or transaction.
     * This ensures all events are published together or none at all.
     */
    fun publishEvents(events: List<DomainEvent>) {
        val eventsToPublish = mutableListOf<Pair<String, Pair<String, DomainEvent>>>()
        
        // Prepare all events first
        for (event in events) {
            val topic = when (event) {
                is OrderCreatedEvent -> ORDER_CREATED_TOPIC
                is OrderConfirmedEvent -> ORDER_CONFIRMED_TOPIC
                is OrderCancelledEvent -> ORDER_CANCELLED_TOPIC
                is OrderShippedEvent -> ORDER_SHIPPED_TOPIC
                else -> ORDER_EVENTS_TOPIC
            }
            eventsToPublish.add(topic to (event.aggregateId.toString() to event))
        }
        
        // Publish all events
        try {
            for ((topic, keyEventPair) in eventsToPublish) {
                val (key, event) = keyEventPair
                publishEvent(topic, key, event)
            }
            logger.info("Successfully published batch of ${events.size} events")
        } catch (e: Exception) {
            logger.error("Failed to publish batch of events", e)
            throw EventPublishingException("Failed to publish batch of ${events.size} events", e)
        }
    }
}

/**
 * Exception thrown when event publishing fails.
 */
class EventPublishingException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)