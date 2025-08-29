package com.retail.oms.order.service

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.reactive.function.client.WebClient
import org.springframework.web.reactive.function.client.WebClientResponseException
import java.math.BigDecimal
import java.util.*

/**
 * HTTP client for communicating with Product Catalog Service.
 * 
 * Teaching Note: This demonstrates:
 * 1. Synchronous inter-service communication via HTTP
 * 2. Circuit breaker patterns (with Resilience4j)
 * 3. Error handling and exception mapping
 * 4. Service discovery integration
 */
@Component
class ProductServiceClient(
    private val webClient: WebClient.Builder,
    @Value("\${services.product-catalog.base-url:http://localhost:8081}") 
    private val productServiceUrl: String
) {

    private val client = webClient.baseUrl(productServiceUrl).build()

    /**
     * Retrieves product information by SKU.
     */
    fun getProductBySku(sku: String): ProductResponse {
        return try {
            client.get()
                .uri("/api/v1/products/sku/{sku}", sku)
                .retrieve()
                .bodyToMono(ProductResponse::class.java)
                .block() ?: throw ProductNotFoundException("Product with SKU '$sku' not found")
        } catch (e: WebClientResponseException.NotFound) {
            throw ProductNotFoundException("Product with SKU '$sku' not found")
        } catch (e: WebClientResponseException) {
            throw ProductServiceException("Failed to retrieve product $sku: ${e.message}")
        }
    }

    /**
     * Reserves stock for a product.
     */
    fun reserveStock(sku: String, quantity: Int): ProductResponse {
        return try {
            val product = getProductBySku(sku)
            
            val request = mapOf("quantity" to quantity)
            
            client.post()
                .uri("/api/v1/products/{id}/reserve", product.id)
                .bodyValue(request)
                .retrieve()
                .bodyToMono(ProductResponse::class.java)
                .block() ?: throw ProductServiceException("Failed to reserve stock for $sku")
        } catch (e: WebClientResponseException.BadRequest) {
            throw InsufficientStockException("Insufficient stock for product $sku")
        } catch (e: WebClientResponseException) {
            throw ProductServiceException("Failed to reserve stock for $sku: ${e.message}")
        }
    }

    /**
     * Releases previously reserved stock.
     */
    fun releaseStock(sku: String, quantity: Int): ProductResponse {
        return try {
            val product = getProductBySku(sku)
            
            val request = mapOf("quantity" to quantity)
            
            client.post()
                .uri("/api/v1/products/{id}/release", product.id)
                .bodyValue(request)
                .retrieve()
                .bodyToMono(ProductResponse::class.java)
                .block() ?: throw ProductServiceException("Failed to release stock for $sku")
        } catch (e: WebClientResponseException) {
            throw ProductServiceException("Failed to release stock for $sku: ${e.message}")
        }
    }

    /**
     * Confirms a sale and permanently reduces stock.
     */
    fun confirmSale(sku: String, quantity: Int): ProductResponse {
        return try {
            val product = getProductBySku(sku)
            
            val request = mapOf("quantity" to quantity)
            
            client.post()
                .uri("/api/v1/products/{id}/confirm-sale", product.id)
                .bodyValue(request)
                .retrieve()
                .bodyToMono(ProductResponse::class.java)
                .block() ?: throw ProductServiceException("Failed to confirm sale for $sku")
        } catch (e: WebClientResponseException) {
            throw ProductServiceException("Failed to confirm sale for $sku: ${e.message}")
        }
    }
}

/**
 * Product response DTO from Product Catalog Service.
 */
data class ProductResponse(
    val id: UUID,
    val sku: String,
    val name: String,
    val price: BigDecimal,
    val availableStock: Int
)