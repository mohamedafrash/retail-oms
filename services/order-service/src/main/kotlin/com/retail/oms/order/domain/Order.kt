package com.retail.oms.order.domain

import jakarta.persistence.*
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.*

/**
 * Order aggregate root in DDD.
 * 
 * Teaching Note: This demonstrates:
 * 1. Rich domain model with business logic
 * 2. State machine pattern for order status
 * 3. Embedded value objects (OrderItem, Address)
 * 4. Business rule validation
 */
@Entity
@Table(name = "orders")
class Order(
    @Column(nullable = false)
    val customerId: UUID,
    
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "order_items", joinColumns = [JoinColumn(name = "order_id")])
    val items: List<OrderItem>,
    
    @Embedded
    val shippingAddress: Address
) {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID? = null
    
    @Column(nullable = false, unique = true)
    val orderNumber: String = "ORD-${System.currentTimeMillis()}"
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: OrderStatus = OrderStatus.PENDING
        private set
    
    @Column(nullable = false, precision = 10, scale = 2)
    val totalAmount: BigDecimal
    
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: LocalDateTime? = null
        private set
        
    var confirmedAt: LocalDateTime? = null
        private set
        
    var shippedAt: LocalDateTime? = null
        private set
        
    var deliveredAt: LocalDateTime? = null
        private set
        
    var cancelledAt: LocalDateTime? = null
        private set
        
    var trackingNumber: String? = null
        private set
        
    var cancellationReason: String? = null
        private set
    
    @Version
    var version: Long = 0
        private set
    
    init {
        require(items.isNotEmpty()) { "Order must contain at least one item" }
        totalAmount = calculateTotalAmount()
    }
    
    @PrePersist
    protected fun onCreate() {
        createdAt = LocalDateTime.now()
    }
    
    private fun calculateTotalAmount(): BigDecimal {
        return items.sumOf { it.unitPrice.multiply(BigDecimal.valueOf(it.quantity.toLong())) }
    }
    
    fun confirm() {
        require(status == OrderStatus.PENDING) { "Can only confirm pending orders" }
        status = OrderStatus.CONFIRMED
        confirmedAt = LocalDateTime.now()
    }
    
    fun ship(trackingNumber: String) {
        require(status == OrderStatus.CONFIRMED) { "Can only ship confirmed orders" }
        this.trackingNumber = trackingNumber
        status = OrderStatus.SHIPPED
        shippedAt = LocalDateTime.now()
    }
    
    fun deliver() {
        require(status == OrderStatus.SHIPPED) { "Can only deliver shipped orders" }
        status = OrderStatus.DELIVERED
        deliveredAt = LocalDateTime.now()
    }
    
    fun cancel(reason: String) {
        require(status !in listOf(OrderStatus.SHIPPED, OrderStatus.DELIVERED)) { 
            "Cannot cancel orders that have been shipped or delivered" 
        }
        status = OrderStatus.CANCELLED
        cancellationReason = reason
        cancelledAt = LocalDateTime.now()
    }
}

@Embeddable
data class OrderItem(
    @Column(nullable = false)
    val productId: UUID,
    
    @Column(nullable = false)
    val productSku: String,
    
    @Column(nullable = false)
    val productName: String,
    
    @Column(nullable = false)
    val quantity: Int,
    
    @Column(nullable = false, precision = 10, scale = 2)
    val unitPrice: BigDecimal
)

@Embeddable
data class Address(
    @Column(nullable = false)
    val street: String,
    
    @Column(nullable = false)
    val city: String,
    
    @Column(nullable = false)
    val postalCode: String,
    
    @Column(nullable = false)
    val country: String
)

enum class OrderStatus {
    PENDING,
    CONFIRMED,
    SHIPPED,
    DELIVERED,
    CANCELLED
}