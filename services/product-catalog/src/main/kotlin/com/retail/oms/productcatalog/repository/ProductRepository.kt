package com.retail.oms.productcatalog.repository

import com.retail.oms.productcatalog.domain.Product
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.util.*

/**
 * Repository interface for Product entities.
 * 
 * Teaching Note: Spring Data JPA provides:
 * 1. Automatic CRUD operations through JpaRepository
 * 2. Query derivation from method names
 * 3. Custom query support with @Query annotations
 * 4. Built-in pagination and sorting
 */
@Repository
interface ProductRepository : JpaRepository<Product, UUID> {
    
    /**
     * Find product by SKU (Stock Keeping Unit).
     * SKUs should be unique identifiers for products.
     */
    fun findBySku(sku: String): Product?
    
    /**
     * Find all products in a specific category.
     */
    fun findByCategory(category: String): List<Product>
    
    /**
     * Find products with stock greater than the specified threshold.
     * Useful for inventory management and reordering decisions.
     */
    fun findByStockGreaterThan(threshold: Int): List<Product>
    
    /**
     * Find all active products.
     * This supports soft delete patterns where we mark products as inactive
     * instead of physically deleting them.
     */
    fun findByIsActiveTrue(): List<Product>
    
    /**
     * Find products by category that are also active.
     * Combines multiple criteria in the method name.
     */
    fun findByCategoryAndIsActiveTrue(category: String): List<Product>
    
    /**
     * Find products with low stock (less than or equal to threshold).
     * Useful for generating low stock alerts.
     */
    fun findByStockLessThanEqual(threshold: Int): List<Product>
}