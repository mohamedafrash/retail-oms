package com.retail.oms.order.service

import jakarta.validation.constraints.*
import jakarta.validation.Valid
import java.util.*

/**
 * Data Transfer Objects for Order service operations.
 */

/**
 * Request to create a new order.
 */
data class CreateOrderRequest(
    @field:NotNull(message = "Customer ID is required")
    val customerId: UUID,
    
    @field:NotEmpty(message = "Order must contain at least one item")
    @field:Valid
    val items: List<OrderItemRequest>,
    
    @field:NotNull(message = "Shipping address is required")
    @field:Valid
    val shippingAddress: AddressRequest
)

/**
 * Request for individual order items.
 */
data class OrderItemRequest(
    @field:NotBlank(message = "Product SKU is required")
    val productSku: String,
    
    @field:Min(value = 1, message = "Quantity must be at least 1")
    val quantity: Int
)

/**
 * Request for shipping address.
 */
data class AddressRequest(
    @field:NotBlank(message = "Street is required")
    val street: String,
    
    @field:NotBlank(message = "City is required")
    val city: String,
    
    @field:NotBlank(message = "Postal code is required")
    val postalCode: String,
    
    @field:NotBlank(message = "Country is required")
    val country: String
)

/**
 * Request to update order status.
 */
data class UpdateOrderStatusRequest(
    val trackingNumber: String? = null,
    val cancellationReason: String? = null
)