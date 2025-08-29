package com.retail.oms.productcatalog.repository

import com.retail.oms.productcatalog.domain.Product
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager
import org.springframework.test.context.ActiveProfiles
import org.junit.jupiter.api.Assertions.*

/**
 * Simple repository tests using H2 in-memory database.
 * 
 * Teaching Note: We start with simpler tests using H2 to get our TDD cycle working,
 * then we can add more complex integration tests with Testcontainers later.
 */
@DataJpaTest
@ActiveProfiles("test")
class ProductRepositorySimpleTest {

    @Autowired
    private lateinit var repository: ProductRepository
    
    @Autowired
    private lateinit var entityManager: TestEntityManager

    @Test
    fun `should save and find product by id`() {
        // Arrange
        val product = Product(
            name = "iPhone 15 Pro",
            description = "Latest iPhone with Pro features",
            price = 1199.99,
            initialStock = 25,
            category = "Electronics",
            sku = "IPH15PRO-001"
        )

        // Act
        val savedProduct = repository.save(product)
        entityManager.flush()
        val foundProduct = repository.findById(savedProduct.id!!)

        // Assert
        assertNotNull(foundProduct)
        assertTrue(foundProduct.isPresent)
        val retrievedProduct = foundProduct.get()
        assertEquals("iPhone 15 Pro", retrievedProduct.name)
        assertEquals("IPH15PRO-001", retrievedProduct.sku)
        assertEquals(1199.99, retrievedProduct.price)
        assertEquals(25, retrievedProduct.stock)
    }

    @Test
    fun `should find product by SKU`() {
        // Arrange
        val product = Product(
            name = "MacBook Air",
            description = "Lightweight laptop",
            price = 999.99,
            initialStock = 15,
            category = "Computers",
            sku = "MBA-M2-001"
        )
        entityManager.persist(product)
        entityManager.flush()

        // Act
        val foundProduct = repository.findBySku("MBA-M2-001")

        // Assert
        assertNotNull(foundProduct)
        assertEquals("MacBook Air", foundProduct?.name)
        assertEquals("MBA-M2-001", foundProduct?.sku)
    }

    @Test
    fun `should return null when product SKU not found`() {
        // Act
        val foundProduct = repository.findBySku("NONEXISTENT")

        // Assert
        assertNull(foundProduct)
    }
}