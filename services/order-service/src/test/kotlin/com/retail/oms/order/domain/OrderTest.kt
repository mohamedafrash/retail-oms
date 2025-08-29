package com.retail.oms.order.domain

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.assertThrows
import java.math.BigDecimal
import java.util.*

/**
 * Unit tests for Order domain entity.
 * 
 * Teaching Note: Order is an aggregate root in DDD that:
 * 1. Contains OrderItems (value objects)
 * 2. Manages order state transitions
 * 3. Calculates totals and validates business rules
 * 4. Emits domain events for important state changes
 */
class OrderTest {

    @Test
    fun `should create order with valid data`() {
        // Arrange
        val customerId = UUID.randomUUID()
        val items = listOf(
            OrderItem(
                productId = UUID.randomUUID(),
                productSku = "IPH15-001",
                productName = "iPhone 15",
                quantity = 2,
                unitPrice = BigDecimal("999.99")
            ),
            OrderItem(
                productId = UUID.randomUUID(),
                productSku = "MBA-M3-001", 
                productName = "MacBook Air M3",
                quantity = 1,
                unitPrice = BigDecimal("1299.99")
            )
        )

        // Act
        val order = Order(
            customerId = customerId,
            items = items,
            shippingAddress = Address(
                street = "123 Main St",
                city = "London",
                postalCode = "SW1A 1AA",
                country = "UK"
            )
        )

        // Assert
        assertEquals(customerId, order.customerId)
        assertEquals(2, order.items.size)
        assertEquals(OrderStatus.PENDING, order.status)
        assertEquals(BigDecimal("3299.97"), order.totalAmount) // 2*999.99 + 1*1299.99
        assertNotNull(order.orderNumber)
        assertTrue(order.orderNumber.startsWith("ORD-"))
    }

    @Test
    fun `should not allow empty items`() {
        // Act & Assert
        assertThrows<IllegalArgumentException> {
            Order(
                customerId = UUID.randomUUID(),
                items = emptyList(), // Invalid empty items
                shippingAddress = Address("123 Main St", "London", "SW1A 1AA", "UK")
            )
        }
    }

    @Test
    fun `should calculate total amount correctly`() {
        // Arrange
        val items = listOf(
            OrderItem(UUID.randomUUID(), "SKU1", "Product 1", 3, BigDecimal("10.50")),
            OrderItem(UUID.randomUUID(), "SKU2", "Product 2", 2, BigDecimal("25.75"))
        )

        // Act
        val order = Order(
            customerId = UUID.randomUUID(),
            items = items,
            shippingAddress = Address("123 Main St", "London", "SW1A 1AA", "UK")
        )

        // Assert
        assertEquals(BigDecimal("83.00"), order.totalAmount) // 3*10.50 + 2*25.75 = 31.50 + 51.50
    }

    @Test
    fun `should confirm order successfully`() {
        // Arrange
        val order = createTestOrder()

        // Act
        order.confirm()

        // Assert
        assertEquals(OrderStatus.CONFIRMED, order.status)
        assertNotNull(order.confirmedAt)
    }

    @Test
    fun `should not confirm already confirmed order`() {
        // Arrange
        val order = createTestOrder()
        order.confirm()

        // Act & Assert
        assertThrows<IllegalArgumentException> {
            order.confirm()
        }
    }

    @Test
    fun `should ship order successfully`() {
        // Arrange
        val order = createTestOrder()
        order.confirm()

        // Act
        order.ship("TRACK123")

        // Assert
        assertEquals(OrderStatus.SHIPPED, order.status)
        assertEquals("TRACK123", order.trackingNumber)
        assertNotNull(order.shippedAt)
    }

    @Test
    fun `should not ship unconfirmed order`() {
        // Arrange
        val order = createTestOrder()

        // Act & Assert
        assertThrows<IllegalArgumentException> {
            order.ship("TRACK123")
        }
    }

    @Test
    fun `should deliver order successfully`() {
        // Arrange
        val order = createTestOrder()
        order.confirm()
        order.ship("TRACK123")

        // Act
        order.deliver()

        // Assert
        assertEquals(OrderStatus.DELIVERED, order.status)
        assertNotNull(order.deliveredAt)
    }

    @Test
    fun `should cancel pending order`() {
        // Arrange
        val order = createTestOrder()
        val reason = "Customer requested cancellation"

        // Act
        order.cancel(reason)

        // Assert
        assertEquals(OrderStatus.CANCELLED, order.status)
        assertEquals(reason, order.cancellationReason)
        assertNotNull(order.cancelledAt)
    }

    @Test
    fun `should not cancel delivered order`() {
        // Arrange
        val order = createTestOrder()
        order.confirm()
        order.ship("TRACK123")
        order.deliver()

        // Act & Assert
        assertThrows<IllegalArgumentException> {
            order.cancel("Too late")
        }
    }

    private fun createTestOrder(): Order {
        return Order(
            customerId = UUID.randomUUID(),
            items = listOf(
                OrderItem(UUID.randomUUID(), "TEST-SKU", "Test Product", 1, BigDecimal("100.00"))
            ),
            shippingAddress = Address("123 Test St", "Test City", "T1 1TT", "UK")
        )
    }
}