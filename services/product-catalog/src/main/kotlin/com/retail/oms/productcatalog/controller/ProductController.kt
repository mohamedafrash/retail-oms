package com.retail.oms.productcatalog.controller

import com.retail.oms.productcatalog.domain.Product
import com.retail.oms.productcatalog.service.*
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.responses.ApiResponse
import io.swagger.v3.oas.annotations.responses.ApiResponses
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.data.domain.Page
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.util.*

/**
 * REST API Controller for Product Catalog operations.
 * 
 * Teaching Note: Controller responsibilities:
 * 1. HTTP request/response handling
 * 2. Input validation and sanitization
 * 3. Status code mapping
 * 4. API documentation with OpenAPI
 */
@RestController
@RequestMapping("/api/v1/products")
@Tag(name = "Product Catalog", description = "Product management operations")
class ProductController(
    private val productService: ProductService
) {

    @PostMapping
    @Operation(
        summary = "Create a new product",
        description = "Creates a new product in the catalog with the provided information"
    )
    @ApiResponses(value = [
        ApiResponse(responseCode = "201", description = "Product created successfully"),
        ApiResponse(responseCode = "400", description = "Invalid input data"),
        ApiResponse(responseCode = "409", description = "Product with SKU already exists")
    ])
    fun createProduct(@Valid @RequestBody request: CreateProductRequest): ResponseEntity<Product> {
        val product = productService.createProduct(request)
        return ResponseEntity.status(HttpStatus.CREATED).body(product)
    }

    @GetMapping("/{id}")
    @Operation(
        summary = "Get product by ID",
        description = "Retrieves a product by its unique identifier"
    )
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Product found"),
        ApiResponse(responseCode = "404", description = "Product not found")
    ])
    fun getProduct(
        @Parameter(description = "Product ID", required = true)
        @PathVariable id: UUID
    ): ResponseEntity<Product> {
        val product = productService.getProductById(id)
        return ResponseEntity.ok(product)
    }

    @GetMapping
    @Operation(
        summary = "Get products with pagination",
        description = "Retrieves a paginated list of products"
    )
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Products retrieved successfully")
    ])
    fun getProducts(
        @Parameter(description = "Page number (0-based)", example = "0")
        @RequestParam(defaultValue = "0") page: Int,
        @Parameter(description = "Page size", example = "10")
        @RequestParam(defaultValue = "10") size: Int
    ): ResponseEntity<Page<Product>> {
        val products = productService.getProducts(page, size)
        return ResponseEntity.ok(products)
    }

    @GetMapping("/sku/{sku}")
    @Operation(
        summary = "Get product by SKU",
        description = "Retrieves a product by its Stock Keeping Unit (SKU)"
    )
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Product found"),
        ApiResponse(responseCode = "404", description = "Product not found")
    ])
    fun getProductBySku(
        @Parameter(description = "Product SKU", required = true)
        @PathVariable sku: String
    ): ResponseEntity<Product> {
        val product = productService.getProductBySku(sku)
        return if (product != null) {
            ResponseEntity.ok(product)
        } else {
            ResponseEntity.notFound().build()
        }
    }

    @PostMapping("/{id}/reserve")
    @Operation(
        summary = "Reserve stock for a product",
        description = "Reserves the specified quantity of stock for order processing"
    )
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Stock reserved successfully"),
        ApiResponse(responseCode = "400", description = "Invalid quantity or insufficient stock"),
        ApiResponse(responseCode = "404", description = "Product not found")
    ])
    fun reserveStock(
        @Parameter(description = "Product ID", required = true)
        @PathVariable id: UUID,
        @Valid @RequestBody request: StockOperationRequest
    ): ResponseEntity<Product> {
        val product = productService.reserveStock(id, request.quantity)
        return ResponseEntity.ok(product)
    }

    @PostMapping("/{id}/release")
    @Operation(
        summary = "Release reserved stock",
        description = "Releases previously reserved stock back to available inventory"
    )
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Stock released successfully"),
        ApiResponse(responseCode = "400", description = "Invalid quantity"),
        ApiResponse(responseCode = "404", description = "Product not found")
    ])
    fun releaseStock(
        @Parameter(description = "Product ID", required = true)
        @PathVariable id: UUID,
        @Valid @RequestBody request: StockOperationRequest
    ): ResponseEntity<Product> {
        val product = productService.releaseStock(id, request.quantity)
        return ResponseEntity.ok(product)
    }

    @PostMapping("/{id}/confirm-sale")
    @Operation(
        summary = "Confirm sale and reduce stock",
        description = "Confirms a sale and permanently reduces the product stock"
    )
    @ApiResponses(value = [
        ApiResponse(responseCode = "200", description = "Sale confirmed successfully"),
        ApiResponse(responseCode = "400", description = "Invalid quantity or insufficient reserved stock"),
        ApiResponse(responseCode = "404", description = "Product not found")
    ])
    fun confirmSale(
        @Parameter(description = "Product ID", required = true)
        @PathVariable id: UUID,
        @Valid @RequestBody request: StockOperationRequest
    ): ResponseEntity<Product> {
        val product = productService.confirmSale(id, request.quantity)
        return ResponseEntity.ok(product)
    }
}