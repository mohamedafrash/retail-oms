package com.retail.oms.order.controller

import com.retail.oms.order.domain.Order
import com.retail.oms.order.service.CreateOrderRequest
import com.retail.oms.order.service.EventDrivenOrderService
import com.retail.oms.order.service.UpdateOrderStatusRequest
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.data.domain.Page
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.util.*

/**
 * Event-driven REST API Controller for Order management operations.
 * 
 * Teaching Note: This demonstrates the difference between synchronous and event-driven approaches:
 * 1. Orders are created immediately without waiting for stock validation
 * 2. Clients receive immediate response with order ID
 * 3. Stock validation happens asynchronously via events
 * 4. Better user experience - no waiting for external service calls
 * 5. Better system resilience - no cascading failures from service outages
 */
@RestController
@RequestMapping("/api/v2/orders") // v2 for event-driven version
@Tag(name = "Event-Driven Order Management", description = "Event-driven APIs for managing customer orders")
class EventDrivenOrderController(
    private val orderService: EventDrivenOrderService
) {

    @Operation(
        summary = "Create a new order (Event-Driven)", 
        description = "Creates a new order immediately and publishes events for async stock validation. " +
                "Returns immediately without waiting for stock reservation, providing better performance and user experience."
    )
    @ApiResponses(value = [
        ApiResponse(responseCode = "202", description = "Order created and events published for processing"),
        ApiResponse(responseCode = "400", description = "Invalid request data"),
        ApiResponse(responseCode = "500", description = "Internal server error")
    ])
    @PostMapping
    fun createOrder(
        @Valid @RequestBody request: CreateOrderRequest
    ): ResponseEntity<OrderCreatedResponse> {
        val order = orderService.createOrder(request)
        
        val response = OrderCreatedResponse(
            orderId = order.id!!,
            orderNumber = order.orderNumber,
            status = order.status.name,
            message = "Order created successfully. Stock validation is being processed asynchronously.",
            estimatedProcessingTime = "Processing typically completes within 30 seconds"
        )
        
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response)
    }

    @Operation(summary = "Get order by ID", description = "Retrieves order details by order ID")
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Order found"),
        ApiResponse(responseCode = "404", description = "Order not found")
    ])
    @GetMapping("/{id}")
    fun getOrderById(
        @Parameter(description = "Order ID", required = true) @PathVariable id: UUID
    ): ResponseEntity<Order> {
        val order = orderService.getOrderById(id)
        return ResponseEntity.ok(order)
    }

    @Operation(summary = "Get orders by customer", description = "Retrieves paginated orders for a specific customer")
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Orders retrieved successfully"),
        ApiResponse(responseCode = "400", description = "Invalid pagination parameters")
    ])
    @GetMapping("/customer/{customerId}")
    fun getOrdersByCustomer(
        @Parameter(description = "Customer ID", required = true) @PathVariable customerId: UUID,
        @Parameter(description = "Page number (0-based)") @RequestParam(defaultValue = "0") page: Int,
        @Parameter(description = "Page size") @RequestParam(defaultValue = "20") size: Int
    ): ResponseEntity<Page<Order>> {
        val orders = orderService.getOrdersByCustomer(customerId, page, size)
        return ResponseEntity.ok(orders)
    }

    @Operation(summary = "Confirm order", description = "Confirms an order and publishes events for sale confirmation")
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Order confirmed successfully"),
        ApiResponse(responseCode = "400", description = "Order cannot be confirmed in current state"),
        ApiResponse(responseCode = "404", description = "Order not found")
    ])
    @PutMapping("/{id}/confirm")
    fun confirmOrder(
        @Parameter(description = "Order ID", required = true) @PathVariable id: UUID
    ): ResponseEntity<Order> {
        val order = orderService.confirmOrder(id)
        return ResponseEntity.ok(order)
    }

    @Operation(summary = "Ship order", description = "Marks order as shipped and publishes shipping events")
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Order shipped successfully"),
        ApiResponse(responseCode = "400", description = "Order cannot be shipped in current state"),
        ApiResponse(responseCode = "404", description = "Order not found")
    ])
    @PutMapping("/{id}/ship")
    fun shipOrder(
        @Parameter(description = "Order ID", required = true) @PathVariable id: UUID,
        @Valid @RequestBody request: UpdateOrderStatusRequest
    ): ResponseEntity<Order> {
        requireNotNull(request.trackingNumber) { "Tracking number is required for shipping" }
        val order = orderService.shipOrder(id, request.trackingNumber)
        return ResponseEntity.ok(order)
    }

    @Operation(summary = "Deliver order", description = "Marks order as delivered")
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Order delivered successfully"),
        ApiResponse(responseCode = "400", description = "Order cannot be delivered in current state"),
        ApiResponse(responseCode = "404", description = "Order not found")
    ])
    @PutMapping("/{id}/deliver")
    fun deliverOrder(
        @Parameter(description = "Order ID", required = true) @PathVariable id: UUID
    ): ResponseEntity<Order> {
        val order = orderService.deliverOrder(id)
        return ResponseEntity.ok(order)
    }

    @Operation(summary = "Cancel order", description = "Cancels an order and publishes events for stock release")
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Order cancelled successfully"),
        ApiResponse(responseCode = "400", description = "Order cannot be cancelled in current state"),
        ApiResponse(responseCode = "404", description = "Order not found")
    ])
    @PutMapping("/{id}/cancel")
    fun cancelOrder(
        @Parameter(description = "Order ID", required = true) @PathVariable id: UUID,
        @Valid @RequestBody request: UpdateOrderStatusRequest
    ): ResponseEntity<Order> {
        requireNotNull(request.cancellationReason) { "Cancellation reason is required" }
        val order = orderService.cancelOrder(id, request.cancellationReason)
        return ResponseEntity.ok(order)
    }
}

/**
 * Response DTO for order creation in event-driven mode.
 */
data class OrderCreatedResponse(
    val orderId: UUID,
    val orderNumber: String,
    val status: String,
    val message: String,
    val estimatedProcessingTime: String
)