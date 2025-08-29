package com.retail.oms.order.service

import com.retail.oms.order.domain.Address
import com.retail.oms.order.domain.Order
import com.retail.oms.order.domain.OrderItem
import com.retail.oms.order.repository.OrderRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.*

/**
 * Service layer for Order operations with inter-service communication.
 * 
 * Teaching Note: This demonstrates:
 * 1. Orchestration pattern - Order service coordinates with Product service
 * 2. Distributed transaction handling
 * 3. Circuit breaker and resilience patterns
 * 4. Compensating transactions for rollback scenarios
 */
@Service
@Transactional
class OrderService(
    private val orderRepository: OrderRepository,
    private val productServiceClient: ProductServiceClient,
    private val eventPublisher: com.retail.oms.order.events.OrderEventPublisher
) {

    /**
     * Creates a new order with product validation and stock reservation.
     * This method demonstrates inter-service communication patterns.
     */
    fun createOrder(request: CreateOrderRequest): Order {
        // Step 1: Validate products exist and have sufficient stock
        val validatedItems = mutableListOf<OrderItem>()
        val productReservations = mutableListOf<Pair<String, Int>>()
        
        try {
            for (itemRequest in request.items) {
                // Inter-service call: Check product availability
                val product = productServiceClient.getProductBySku(itemRequest.productSku)
                
                // Step 2: Reserve stock across services (this will throw if insufficient)
                productServiceClient.reserveStock(itemRequest.productSku, itemRequest.quantity)
                productReservations.add(itemRequest.productSku to itemRequest.quantity)
                
                // Create order item with validated product data
                validatedItems.add(
                    OrderItem(
                        productId = product.id,
                        productSku = product.sku,
                        productName = product.name,
                        quantity = itemRequest.quantity,
                        unitPrice = product.price
                    )
                )
            }
            
            // Step 3: Create and save order
            val order = Order(
                customerId = request.customerId,
                items = validatedItems,
                shippingAddress = Address(
                    street = request.shippingAddress.street,
                    city = request.shippingAddress.city,
                    postalCode = request.shippingAddress.postalCode,
                    country = request.shippingAddress.country
                )
            )
            
            return orderRepository.save(order)
            
        } catch (e: Exception) {
            // Compensating transaction: Release reserved stock
            productReservations.forEach { (sku, quantity) ->
                try {
                    productServiceClient.releaseStock(sku, quantity)
                } catch (releaseException: Exception) {
                    // Log error but don't fail the rollback
                    println("Failed to release stock for $sku: ${releaseException.message}")
                }
            }
            throw e
        }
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
     * Confirms an order after payment processing.
     */
    fun confirmOrder(orderId: UUID): Order {
        val order = getOrderById(orderId)
        order.confirm()
        return orderRepository.save(order)
    }

    /**
     * Ships an order with tracking information.
     */
    fun shipOrder(orderId: UUID, trackingNumber: String): Order {
        val order = getOrderById(orderId)
        order.ship(trackingNumber)
        return orderRepository.save(order)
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
     * Cancels an order and releases reserved stock.
     */
    fun cancelOrder(orderId: UUID, reason: String): Order {
        val order = getOrderById(orderId)
        
        // Release stock reservations
        order.items.forEach { item ->
            try {
                productServiceClient.releaseStock(item.productSku, item.quantity)
            } catch (e: Exception) {
                // Log warning but continue with cancellation
                println("Warning: Failed to release stock for ${item.productSku}: ${e.message}")
            }
        }
        
        order.cancel(reason)
        return orderRepository.save(order)
    }
}