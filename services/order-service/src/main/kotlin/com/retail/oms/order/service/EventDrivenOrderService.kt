package com.retail.oms.order.service

import com.retail.oms.order.domain.Address
import com.retail.oms.order.domain.Order
import com.retail.oms.order.domain.OrderItem
import com.retail.oms.order.events.*
import com.retail.oms.order.repository.OrderRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.*

/**
 * Event-driven Order Service that publishes events instead of making synchronous HTTP calls.
 * 
 * Teaching Note: This demonstrates the transition from request-response to event-driven architecture:
 * 1. Orders are created immediately without waiting for stock validation
 * 2. Events are published to notify other services
 * 3. Eventual consistency - stock validation happens asynchronously
 * 4. Improved performance and resilience - no blocking HTTP calls
 * 5. Better scalability - services are loosely coupled
 */
@Service("eventDrivenOrderService")
@Transactional
class EventDrivenOrderService(
    private val orderRepository: OrderRepository,
    private val eventPublisher: OrderEventPublisher
) {

    /**
     * Creates an order using event-driven architecture.
     * This method demonstrates the async, event-driven approach vs synchronous HTTP calls.
     */
    fun createOrder(request: CreateOrderRequest): Order {
        // Step 1: Create order immediately (optimistic approach)
        val orderItems = request.items.map { itemRequest ->
            OrderItem(
                // We'll use placeholder values since we don't have product data yet
                // In a real system, you might have a local product cache or handle this differently
                productId = UUID.randomUUID(), // This will be updated when we receive product data
                productSku = itemRequest.productSku,
                productName = "Pending validation", // Will be updated via events
                quantity = itemRequest.quantity,
                unitPrice = java.math.BigDecimal.ZERO // Will be updated via events
            )
        }
        
        val order = Order(
            customerId = request.customerId,
            items = orderItems,
            shippingAddress = Address(
                street = request.shippingAddress.street,
                city = request.shippingAddress.city,
                postalCode = request.shippingAddress.postalCode,
                country = request.shippingAddress.country
            )
        )
        
        // Step 2: Save the order in PENDING status
        val savedOrder = orderRepository.save(order)
        
        // Step 3: Publish OrderCreatedEvent for async processing
        val orderCreatedEvent = OrderCreatedEvent(
            aggregateId = savedOrder.id!!,
            correlationId = UUID.randomUUID(), // For tracing the entire workflow
            causationId = null, // This is the originating event
            customerId = savedOrder.customerId,
            orderNumber = savedOrder.orderNumber,
            totalAmount = savedOrder.totalAmount,
            items = savedOrder.items.map { item ->
                OrderItemEvent(
                    productId = item.productId,
                    productSku = item.productSku,
                    productName = item.productName,
                    quantity = item.quantity,
                    unitPrice = item.unitPrice
                )
            },
            shippingAddress = AddressEvent(
                street = savedOrder.shippingAddress.street,
                city = savedOrder.shippingAddress.city,
                postalCode = savedOrder.shippingAddress.postalCode,
                country = savedOrder.shippingAddress.country
            )
        )
        
        // Publish the event - this will trigger stock reservation in Product Service
        eventPublisher.publishOrderCreated(orderCreatedEvent)
        
        return savedOrder
    }

    /**
     * Retrieves an order by ID.
     */
    @Transactional(readOnly = true)
    fun getOrderById(id: UUID): Order {
        return orderRepository.findById(id).orElseThrow {
            OrderNotFoundException("Order with ID '$id' not found")
        }
    }

    /**
     * Retrieves orders for a customer with pagination.
     */
    @Transactional(readOnly = true)
    fun getOrdersByCustomer(customerId: UUID, page: Int, size: Int): Page<Order> {
        return orderRepository.findByCustomerId(customerId, PageRequest.of(page, size))
    }

    /**
     * Confirms an order after payment processing - publishes event.
     */
    fun confirmOrder(orderId: UUID): Order {
        val order = getOrderById(orderId)
        order.confirm()
        val savedOrder = orderRepository.save(order)
        
        // Publish OrderConfirmedEvent
        val orderConfirmedEvent = OrderConfirmedEvent(
            aggregateId = savedOrder.id!!,
            correlationId = UUID.randomUUID(),
            causationId = null,
            customerId = savedOrder.customerId,
            orderNumber = savedOrder.orderNumber,
            totalAmount = savedOrder.totalAmount
        )
        
        eventPublisher.publishOrderConfirmed(orderConfirmedEvent)
        
        return savedOrder
    }

    /**
     * Ships an order with tracking information - publishes event.
     */
    fun shipOrder(orderId: UUID, trackingNumber: String): Order {
        val order = getOrderById(orderId)
        order.ship(trackingNumber)
        val savedOrder = orderRepository.save(order)
        
        // Publish OrderShippedEvent
        val orderShippedEvent = OrderShippedEvent(
            aggregateId = savedOrder.id!!,
            correlationId = UUID.randomUUID(),
            causationId = null,
            customerId = savedOrder.customerId,
            orderNumber = savedOrder.orderNumber,
            trackingNumber = trackingNumber
        )
        
        eventPublisher.publishOrderShipped(orderShippedEvent)
        
        return savedOrder
    }

    /**
     * Marks an order as delivered.
     */
    fun deliverOrder(orderId: UUID): Order {
        val order = getOrderById(orderId)
        order.deliver()
        return orderRepository.save(order)
    }

    /**
     * Cancels an order and publishes event for stock release.
     */
    fun cancelOrder(orderId: UUID, reason: String): Order {
        val order = getOrderById(orderId)
        order.cancel(reason)
        val savedOrder = orderRepository.save(order)
        
        // Publish OrderCancelledEvent to trigger stock release
        val orderCancelledEvent = OrderCancelledEvent(
            aggregateId = savedOrder.id!!,
            correlationId = UUID.randomUUID(),
            causationId = null,
            customerId = savedOrder.customerId,
            orderNumber = savedOrder.orderNumber,
            cancellationReason = reason,
            items = savedOrder.items.map { item ->
                OrderItemEvent(
                    productId = item.productId,
                    productSku = item.productSku,
                    productName = item.productName,
                    quantity = item.quantity,
                    unitPrice = item.unitPrice
                )
            }
        )
        
        eventPublisher.publishOrderCancelled(orderCancelledEvent)
        
        return savedOrder
    }
}