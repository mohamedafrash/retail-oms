package com.retail.oms.productcatalog.service

import com.retail.oms.productcatalog.domain.Product
import com.retail.oms.productcatalog.repository.ProductRepository
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.given
import org.mockito.kotlin.verify
import org.mockito.kotlin.any
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import java.util.*

/**
 * Unit tests for ProductService.
 * 
 * Teaching Note: We use @ExtendWith(MockitoExtension::class) for service testing because:
 * 1. Services coordinate between different layers
 * 2. We want to isolate the service logic from repository implementations
 * 3. Mocking allows us to test various scenarios (success, failure, edge cases)
 * 4. It's faster than integration tests
 */
@ExtendWith(MockitoExtension::class)
class ProductServiceTest {

    @Mock
    private lateinit var repository: ProductRepository

    private lateinit var productService: ProductService

    @BeforeEach
    fun setUp() {
        productService = ProductService(repository)
    }

    @Test
    fun `should create product successfully`() {
        // Arrange
        val productData = CreateProductRequest(
            name = "iPhone 15",
            description = "Latest iPhone",
            price = 999.99,
            stock = 50,
            category = "Electronics",
            sku = "IPH15-001"
        )
        
        val expectedProduct = Product(
            name = productData.name,
            description = productData.description,
            price = productData.price,
            initialStock = productData.stock,
            category = productData.category,
            sku = productData.sku
        )
        
        given(repository.findBySku(productData.sku)).willReturn(null)
        given(repository.save(any<Product>())).willReturn(expectedProduct)

        // Act
        val result = productService.createProduct(productData)

        // Assert
        assertNotNull(result)
        assertEquals("iPhone 15", result.name)
        assertEquals("IPH15-001", result.sku)
        assertEquals(999.99, result.price)
        verify(repository).findBySku("IPH15-001")
        verify(repository).save(any<Product>())
    }

    @Test
    fun `should throw exception when creating product with duplicate SKU`() {
        // Arrange
        val existingProduct = Product(
            name = "Existing iPhone",
            description = "Already exists",
            price = 999.99,
            initialStock = 10,
            category = "Electronics",
            sku = "IPH15-001"
        )
        
        val productData = CreateProductRequest(
            name = "New iPhone",
            description = "Should not be created",
            price = 1099.99,
            stock = 5,
            category = "Electronics",
            sku = "IPH15-001" // Duplicate SKU
        )
        
        given(repository.findBySku("IPH15-001")).willReturn(existingProduct)

        // Act & Assert
        val exception = assertThrows<ProductAlreadyExistsException> {
            productService.createProduct(productData)
        }
        
        assertEquals("Product with SKU 'IPH15-001' already exists", exception.message)
        verify(repository).findBySku("IPH15-001")
    }

    @Test
    fun `should find product by id successfully`() {
        // Arrange
        val productId = UUID.randomUUID()
        val product = Product(
            name = "iPhone 15",
            description = "Latest iPhone",
            price = 999.99,
            initialStock = 50,
            category = "Electronics",
            sku = "IPH15-001"
        )
        
        given(repository.findById(productId)).willReturn(Optional.of(product))

        // Act
        val result = productService.getProductById(productId)

        // Assert
        assertNotNull(result)
        assertEquals("iPhone 15", result.name)
        assertEquals("IPH15-001", result.sku)
        verify(repository).findById(productId)
    }

    @Test
    fun `should throw exception when product not found by id`() {
        // Arrange
        val productId = UUID.randomUUID()
        given(repository.findById(productId)).willReturn(Optional.empty())

        // Act & Assert
        val exception = assertThrows<ProductNotFoundException> {
            productService.getProductById(productId)
        }
        
        assertEquals("Product with ID '$productId' not found", exception.message)
        verify(repository).findById(productId)
    }

    @Test
    fun `should get products with pagination`() {
        // Arrange
        val product1 = Product("Product 1", "Desc 1", 100.0, 10, "Cat 1", "SKU1")
        val product2 = Product("Product 2", "Desc 2", 200.0, 20, "Cat 2", "SKU2")
        val products = listOf(product1, product2)
        val page = PageImpl(products, PageRequest.of(0, 10), 2L)
        
        given(repository.findAll(PageRequest.of(0, 10))).willReturn(page)

        // Act
        val result = productService.getProducts(0, 10)

        // Assert
        assertEquals(2, result.content.size)
        assertEquals(2L, result.totalElements)
        assertEquals("Product 1", result.content[0].name)
        assertEquals("Product 2", result.content[1].name)
        verify(repository).findAll(PageRequest.of(0, 10))
    }

    @Test
    fun `should reserve stock successfully`() {
        // Arrange
        val productId = UUID.randomUUID()
        val product = Product(
            name = "iPhone 15",
            description = "Latest iPhone",
            price = 999.99,
            initialStock = 50,
            category = "Electronics",
            sku = "IPH15-001"
        )
        
        given(repository.findById(productId)).willReturn(Optional.of(product))
        given(repository.save(product)).willReturn(product)

        // Act
        val result = productService.reserveStock(productId, 10)

        // Assert
        assertNotNull(result)
        assertEquals(10, product.reservedStock)
        assertEquals(40, product.availableStock)
        verify(repository).findById(productId)
        verify(repository).save(product)
    }

    @Test
    fun `should throw exception when reserving more stock than available`() {
        // Arrange
        val productId = UUID.randomUUID()
        val product = Product(
            name = "iPhone 15",
            description = "Latest iPhone",
            price = 999.99,
            initialStock = 5, // Only 5 items available
            category = "Electronics",
            sku = "IPH15-001"
        )
        
        given(repository.findById(productId)).willReturn(Optional.of(product))

        // Act & Assert
        val exception = assertThrows<InsufficientStockException> {
            productService.reserveStock(productId, 10) // Trying to reserve 10
        }
        
        assertTrue(exception.message!!.contains("insufficient stock"))
        verify(repository).findById(productId)
    }
}