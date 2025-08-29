package com.retail.oms.productcatalog.domain

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.assertThrows

/**
 * Unit tests for Product entity.
 * 
 * Teaching Note: We start with domain tests because:
 * 1. Domain logic is the heart of our business
 * 2. It has no external dependencies
 * 3. It's fast to test and provides quick feedback
 */
class ProductTest {

    @Test
    fun `should create product with valid data`() {
        // Arrange & Act
        val product = Product(
            name = "iPhone 15",
            description = "Latest iPhone with amazing features",
            price = 999.99,
            initialStock = 50,
            category = "Electronics",
            sku = "IPH15-001"
        )

        // Assert
        assertEquals("iPhone 15", product.name)
        assertEquals("Latest iPhone with amazing features", product.description)
        assertEquals(999.99, product.price)
        assertEquals(50, product.stock)
        assertEquals("Electronics", product.category)
        assertEquals("IPH15-001", product.sku)
        assertTrue(product.isActive)
    }

    @Test
    fun `should not allow negative price`() {
        // Act & Assert
        assertThrows<IllegalArgumentException> {
            Product(
                name = "iPhone 15",
                description = "Latest iPhone",
                price = -100.0, // Invalid negative price
                initialStock = 50,
                category = "Electronics",
                sku = "IPH15-001"
            )
        }
    }

    @Test
    fun `should not allow negative stock`() {
        // Act & Assert
        assertThrows<IllegalArgumentException> {
            Product(
                name = "iPhone 15",
                description = "Latest iPhone",
                price = 999.99,
                initialStock = -10, // Invalid negative stock
                category = "Electronics",
                sku = "IPH15-001"
            )
        }
    }

    @Test
    fun `should not allow empty name`() {
        // Act & Assert
        assertThrows<IllegalArgumentException> {
            Product(
                name = "", // Invalid empty name
                description = "Latest iPhone",
                price = 999.99,
                initialStock = 50,
                category = "Electronics",
                sku = "IPH15-001"
            )
        }
    }

    @Test
    fun `should not allow empty SKU`() {
        // Act & Assert
        assertThrows<IllegalArgumentException> {
            Product(
                name = "iPhone 15",
                description = "Latest iPhone",
                price = 999.99,
                initialStock = 50,
                category = "Electronics",
                sku = "" // Invalid empty SKU
            )
        }
    }

    @Test
    fun `should reserve stock successfully`() {
        // Arrange
        val product = Product(
            name = "iPhone 15",
            description = "Latest iPhone",
            price = 999.99,
            initialStock = 50,
            category = "Electronics",
            sku = "IPH15-001"
        )

        // Act
        product.reserveStock(10)

        // Assert
        assertEquals(40, product.availableStock)
        assertEquals(10, product.reservedStock)
    }

    @Test
    fun `should not reserve more stock than available`() {
        // Arrange
        val product = Product(
            name = "iPhone 15",
            description = "Latest iPhone",
            price = 999.99,
            initialStock = 50,
            category = "Electronics",
            sku = "IPH15-001"
        )

        // Act & Assert
        assertThrows<IllegalArgumentException> {
            product.reserveStock(60) // More than available stock
        }
    }

    @Test
    fun `should release reserved stock`() {
        // Arrange
        val product = Product(
            name = "iPhone 15",
            description = "Latest iPhone",
            price = 999.99,
            initialStock = 50,
            category = "Electronics",
            sku = "IPH15-001"
        )
        product.reserveStock(10)

        // Act
        product.releaseReservedStock(5)

        // Assert
        assertEquals(45, product.availableStock)
        assertEquals(5, product.reservedStock)
    }

    @Test
    fun `should confirm sale and reduce stock`() {
        // Arrange
        val product = Product(
            name = "iPhone 15", 
            description = "Latest iPhone",
            price = 999.99,
            initialStock = 50,
            category = "Electronics",
            sku = "IPH15-001"
        )
        product.reserveStock(10)

        // Act
        product.confirmSale(5)

        // Assert
        assertEquals(40, product.availableStock) // 45 total - 5 reserved = 40 available
        assertEquals(5, product.reservedStock)
        assertEquals(45, product.stock) // Total stock reduced
    }
}