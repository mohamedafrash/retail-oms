package com.retail.oms.order.controller

import com.retail.oms.order.domain.Order
import com.retail.oms.order.service.CreateOrderRequest
import com.retail.oms.order.service.OrderService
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
 * REST API Controller for Order management operations.
 * 
 * Teaching Note: This demonstrates:
 * 1. RESTful API design principles
 * 2. Proper HTTP status code usage
 * 3. Request validation with Bean Validation
 * 4. OpenAPI documentation integration
 * 5. Error handling with proper responses
 */
@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Order Management", description = "APIs for managing customer orders")
class OrderController(
    private val orderService: OrderService
) {

    @Operation(summary = "Create a new order", description = "Creates a new order with product validation and stock reservation")
    @ApiResponses(value = [
        ApiResponse(responseCode = "201", description = "Order created successfully"),
        ApiResponse(responseCode = "400", description = "Invalid request data or insufficient stock"),
        ApiResponse(responseCode = "404", description = "Product not found"),
        ApiResponse(responseCode = "500", description = "Internal server error")
    ])
    @PostMapping
    fun createOrder(
        @Valid @RequestBody request: CreateOrderRequest
    ): ResponseEntity<Order> {
        val order = orderService.createOrder(request)
        return ResponseEntity.status(HttpStatus.CREATED).body(order)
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

    @Operation(summary = "Confirm order", description = "Confirms an order after payment processing")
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

    @Operation(summary = "Ship order", description = "Marks order as shipped with tracking information")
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

    @Operation(summary = "Cancel order", description = "Cancels an order and releases reserved stock")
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