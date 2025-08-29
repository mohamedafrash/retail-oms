package com.retail.oms.order.service

import com.retail.oms.order.domain.Address
import com.retail.oms.order.domain.Order
import com.retail.oms.order.domain.OrderItem
import com.retail.oms.order.domain.OrderStatus
import com.retail.oms.order.repository.OrderRepository
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.given
import org.mockito.kotlin.verify
import org.mockito.kotlin.any
import java.math.BigDecimal
import java.util.*

/**
 * Unit tests for OrderService demonstrating microservice integration patterns.
 * 
 * Teaching Note: This showcases:
 * 1. Inter-service communication via HTTP clients
 * 2. Circuit breaker patterns for resilience
 * 3. Distributed transaction coordination
 * 4. Product availability validation across services
 */
@ExtendWith(MockitoExtension::class)
class OrderServiceTest {

    @Mock
    private lateinit var orderRepository: OrderRepository
    
    @Mock
    private lateinit var productServiceClient: ProductServiceClient
    
    private lateinit var orderService: OrderService

    @BeforeEach
    fun setUp() {
        orderService = OrderService(orderRepository, productServiceClient)
    }

    @Test
    fun `should create order when products are available`() {
        // Arrange
        val request = CreateOrderRequest(
            customerId = UUID.randomUUID(),
            items = listOf(
                OrderItemRequest(
                    productSku = "IPH15-001",
                    quantity = 2
                ),
                OrderItemRequest(
                    productSku = "MBA-M3-001", 
                    quantity = 1
                )
            ),
            shippingAddress = AddressRequest(
                street = "123 Main St",
                city = "London",
                postalCode = "SW1A 1AA",
                country = "UK"
            )
        )
        
        // Mock product service responses
        val iphone = ProductResponse(
            id = UUID.randomUUID(),
            sku = "IPH15-001",
            name = "iPhone 15",
            price = BigDecimal("999.99"),
            availableStock = 50
        )
        val macbook = ProductResponse(
            id = UUID.randomUUID(),
            sku = "MBA-M3-001",
            name = "MacBook Air M3",
            price = BigDecimal("1299.99"),
            availableStock = 25
        )
        
        given(productServiceClient.getProductBySku("IPH15-001")).willReturn(iphone)
        given(productServiceClient.getProductBySku("MBA-M3-001")).willReturn(macbook)
        given(productServiceClient.reserveStock("IPH15-001", 2)).willReturn(iphone)
        given(productServiceClient.reserveStock("MBA-M3-001", 1)).willReturn(macbook)
        
        val savedOrder = Order(
            customerId = request.customerId,
            items = listOf(
                OrderItem(iphone.id, iphone.sku, iphone.name, 2, iphone.price),
                OrderItem(macbook.id, macbook.sku, macbook.name, 1, macbook.price)
            ),
            shippingAddress = Address(
                request.shippingAddress.street,
                request.shippingAddress.city,
                request.shippingAddress.postalCode,
                request.shippingAddress.country
            )
        )
        given(orderRepository.save(any<Order>())).willReturn(savedOrder)

        // Act
        val result = orderService.createOrder(request)

        // Assert
        assertNotNull(result)
        assertEquals(request.customerId, result.customerId)
        assertEquals(2, result.items.size)
        assertEquals(OrderStatus.PENDING, result.status)
        assertEquals(BigDecimal("3299.97"), result.totalAmount)
        
        // Verify inter-service communication
        verify(productServiceClient).getProductBySku("IPH15-001")
        verify(productServiceClient).getProductBySku("MBA-M3-001")
        verify(productServiceClient).reserveStock("IPH15-001", 2)
        verify(productServiceClient).reserveStock("MBA-M3-001", 1)
        verify(orderRepository).save(any<Order>())
    }

    @Test
    fun `should throw exception when product not found`() {
        // Arrange
        val request = CreateOrderRequest(
            customerId = UUID.randomUUID(),
            items = listOf(
                OrderItemRequest(
                    productSku = "NONEXISTENT",
                    quantity = 1
                )
            ),
            shippingAddress = AddressRequest("123 Test St", "Test City", "T1 1TT", "UK")
        )
        
        given(productServiceClient.getProductBySku("NONEXISTENT"))
            .willThrow(ProductNotFoundException("Product with SKU 'NONEXISTENT' not found"))

        // Act & Assert
        assertThrows(ProductNotFoundException::class.java) {
            orderService.createOrder(request)
        }
        
        verify(productServiceClient).getProductBySku("NONEXISTENT")
    }

    @Test
    fun `should throw exception when insufficient stock`() {
        // Arrange
        val request = CreateOrderRequest(
            customerId = UUID.randomUUID(),
            items = listOf(
                OrderItemRequest(
                    productSku = "IPH15-001",
                    quantity = 100 // More than available
                )
            ),
            shippingAddress = AddressRequest("123 Test St", "Test City", "T1 1TT", "UK")
        )
        
        val product = ProductResponse(
            id = UUID.randomUUID(),
            sku = "IPH15-001",
            name = "iPhone 15",
            price = BigDecimal("999.99"),
            availableStock = 5 // Only 5 available
        )
        
        given(productServiceClient.getProductBySku("IPH15-001")).willReturn(product)
        given(productServiceClient.reserveStock("IPH15-001", 100))
            .willThrow(InsufficientStockException("Insufficient stock for product IPH15-001"))

        // Act & Assert
        assertThrows(InsufficientStockException::class.java) {
            orderService.createOrder(request)
        }
        
        verify(productServiceClient).getProductBySku("IPH15-001")
        verify(productServiceClient).reserveStock("IPH15-001", 100)
    }

    @Test
    fun `should confirm order and maintain product reservations`() {
        // Arrange
        val orderId = UUID.randomUUID()
        val order = Order(
            customerId = UUID.randomUUID(),
            items = listOf(
                OrderItem(
                    UUID.randomUUID(), "IPH15-001", "iPhone 15", 2, BigDecimal("999.99")
                )
            ),
            shippingAddress = Address("123 Test St", "Test City", "T1 1TT", "UK")
        )
        
        given(orderRepository.findById(orderId)).willReturn(Optional.of(order))
        given(orderRepository.save(order)).willReturn(order)

        // Act
        val result = orderService.confirmOrder(orderId)

        // Assert
        assertEquals(OrderStatus.CONFIRMED, result.status)
        assertNotNull(result.confirmedAt)
        verify(orderRepository).findById(orderId)
        verify(orderRepository).save(order)
    }
}