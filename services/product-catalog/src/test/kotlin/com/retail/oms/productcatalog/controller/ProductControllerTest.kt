package com.retail.oms.productcatalog.controller

import com.fasterxml.jackson.databind.ObjectMapper
import com.retail.oms.productcatalog.domain.Product
import com.retail.oms.productcatalog.service.CreateProductRequest
import com.retail.oms.productcatalog.service.ProductService
import com.retail.oms.productcatalog.service.ProductNotFoundException
import com.retail.oms.productcatalog.service.ProductAlreadyExistsException
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.mock.mockito.MockBean
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import org.mockito.kotlin.given
import org.mockito.kotlin.any
import java.util.*

/**
 * Integration tests for ProductController.
 * 
 * Teaching Note: @WebMvcTest provides:
 * 1. Only web layer components (controllers, filters, etc.)
 * 2. MockMvc for testing HTTP interactions
 * 3. Automatic JSON serialization/deserialization testing
 * 4. Spring Security integration testing (if needed)
 */
@WebMvcTest(ProductController::class)
class ProductControllerTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    @MockBean
    private lateinit var productService: ProductService

    @Test
    fun `should create product successfully`() {
        // Arrange
        val request = CreateProductRequest(
            name = "iPhone 15",
            description = "Latest iPhone model",
            price = 999.99,
            stock = 50,
            category = "Electronics",
            sku = "IPH15-001"
        )
        
        val createdProduct = Product(
            name = request.name,
            description = request.description,
            price = request.price,
            initialStock = request.stock,
            category = request.category,
            sku = request.sku
        )
        
        given(productService.createProduct(any())).willReturn(createdProduct)

        // Act & Assert
        mockMvc.perform(post("/api/v1/products")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.name").value("iPhone 15"))
            .andExpect(jsonPath("$.sku").value("IPH15-001"))
            .andExpect(jsonPath("$.price").value(999.99))
            .andExpect(jsonPath("$.stock").value(50))
            .andExpect(jsonPath("$.category").value("Electronics"))
    }

    @Test
    fun `should return 400 when creating product with invalid data`() {
        // Arrange
        val invalidRequest = mapOf(
            "name" to "", // Invalid empty name
            "price" to -10.0, // Invalid negative price
            "sku" to "invalid-sku!" // Invalid SKU format
        )

        // Act & Assert
        mockMvc.perform(post("/api/v1/products")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(invalidRequest)))
            .andExpect(status().isBadRequest)
    }

    @Test
    fun `should return 409 when creating product with duplicate SKU`() {
        // Arrange
        val request = CreateProductRequest(
            name = "iPhone 15",
            description = "Latest iPhone model",
            price = 999.99,
            stock = 50,
            category = "Electronics",
            sku = "IPH15-001"
        )
        
        given(productService.createProduct(any()))
            .willThrow(ProductAlreadyExistsException("Product with SKU 'IPH15-001' already exists"))

        // Act & Assert
        mockMvc.perform(post("/api/v1/products")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isConflict)
            .andExpect(jsonPath("$.error").value("Product with SKU 'IPH15-001' already exists"))
    }

    @Test
    fun `should get product by id successfully`() {
        // Arrange
        val productId = UUID.randomUUID()
        val product = Product(
            name = "iPhone 15",
            description = "Latest iPhone model",
            price = 999.99,
            initialStock = 50,
            category = "Electronics",
            sku = "IPH15-001"
        )
        
        given(productService.getProductById(productId)).willReturn(product)

        // Act & Assert
        mockMvc.perform(get("/api/v1/products/$productId"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.name").value("iPhone 15"))
            .andExpect(jsonPath("$.sku").value("IPH15-001"))
    }

    @Test
    fun `should return 404 when product not found`() {
        // Arrange
        val productId = UUID.randomUUID()
        given(productService.getProductById(productId))
            .willThrow(ProductNotFoundException("Product with ID '$productId' not found"))

        // Act & Assert
        mockMvc.perform(get("/api/v1/products/$productId"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.error").value("Product with ID '$productId' not found"))
    }

    @Test
    fun `should get products with pagination`() {
        // Arrange
        val product1 = Product("Product 1", "Desc 1", 100.0, 10, "Cat 1", "SKU1")
        val product2 = Product("Product 2", "Desc 2", 200.0, 20, "Cat 2", "SKU2")
        val page = PageImpl(listOf(product1, product2), PageRequest.of(0, 10), 2L)
        
        given(productService.getProducts(0, 10)).willReturn(page)

        // Act & Assert
        mockMvc.perform(get("/api/v1/products")
            .param("page", "0")
            .param("size", "10"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.content").isArray)
            .andExpect(jsonPath("$.content.length()").value(2))
            .andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.content[0].name").value("Product 1"))
            .andExpect(jsonPath("$.content[1].name").value("Product 2"))
    }

    @Test
    fun `should reserve stock successfully`() {
        // Arrange
        val productId = UUID.randomUUID()
        val product = Product(
            name = "iPhone 15",
            description = "Latest iPhone model",
            price = 999.99,
            initialStock = 50,
            category = "Electronics",
            sku = "IPH15-001"
        )
        product.reserveStock(10) // Simulate stock reservation
        
        given(productService.reserveStock(productId, 10)).willReturn(product)

        // Act & Assert
        mockMvc.perform(post("/api/v1/products/$productId/reserve")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""{"quantity": 10}"""))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.reservedStock").value(10))
            .andExpect(jsonPath("$.availableStock").value(40))
    }
}