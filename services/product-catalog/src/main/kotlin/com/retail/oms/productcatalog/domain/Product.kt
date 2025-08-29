package com.retail.oms.productcatalog.domain

import jakarta.persistence.*
import java.time.LocalDateTime
import java.util.*

/**
 * Product entity representing items in our catalog.
 * 
 * Teaching Note: This is our domain model - the core business entity.
 * We're implementing business rules directly in the entity (Domain-Driven Design).
 */
@Entity
@Table(name = "products")
class Product(
    @Column(nullable = false)
    val name: String,
    
    @Column(length = 1000)
    val description: String,
    
    @Column(nullable = false)
    val price: Double,
    
    initialStock: Int,
    
    @Column(nullable = false)
    val category: String,
    
    @Column(nullable = false, unique = true)
    val sku: String
) {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    val id: UUID? = null
    
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: LocalDateTime? = null
        private set
    
    @Column(name = "updated_at", nullable = false)
    var updatedAt: LocalDateTime? = null
        private set
    
    @Version
    var version: Long = 0
        private set
    
    // Business rule validation in constructor
    init {
        require(name.isNotBlank()) { "Product name cannot be empty" }
        require(sku.isNotBlank()) { "Product SKU cannot be empty" }
        require(price >= 0) { "Product price cannot be negative" }
        require(initialStock >= 0) { "Product stock cannot be negative" }
    }
    
    // Mutable properties for stock management
    @Column(nullable = false)
    var stock: Int = initialStock
        private set
    
    @Column(nullable = false)
    var reservedStock: Int = 0
        private set
        
    val availableStock: Int
        get() = stock - reservedStock
    
    @Column(nullable = false)
    val isActive: Boolean = true
    
    @PrePersist
    protected fun onCreate() {
        val now = LocalDateTime.now()
        createdAt = now
        updatedAt = now
    }
    
    @PreUpdate
    protected fun onUpdate() {
        updatedAt = LocalDateTime.now()
    }
    
    // Business methods
    fun reserveStock(quantity: Int) {
        require(quantity > 0) { "Reserve quantity must be positive" }
        require(quantity <= availableStock) { 
            "Cannot reserve $quantity items. Only $availableStock available" 
        }
        reservedStock += quantity
    }
    
    fun releaseReservedStock(quantity: Int) {
        require(quantity > 0) { "Release quantity must be positive" }
        require(quantity <= reservedStock) { 
            "Cannot release $quantity items. Only $reservedStock reserved" 
        }
        reservedStock -= quantity
    }
    
    fun confirmSale(quantity: Int) {
        require(quantity > 0) { "Sale quantity must be positive" }
        require(quantity <= reservedStock) { 
            "Cannot confirm sale of $quantity items. Only $reservedStock reserved" 
        }
        reservedStock -= quantity
        stock -= quantity // Actually reduce the total stock when sale is confirmed
    }
}