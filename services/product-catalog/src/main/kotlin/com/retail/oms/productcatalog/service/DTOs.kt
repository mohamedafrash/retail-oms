package com.retail.oms.productcatalog.service

import jakarta.validation.constraints.*

/**
 * Data Transfer Objects for Product service operations.
 * 
 * Teaching Note: DTOs serve as:
 * 1. API contracts between layers
 * 2. Validation boundaries
 * 3. Data transformation points
 * 4. Version management for external APIs
 */

/**
 * Request DTO for creating a new product.
 */
data class CreateProductRequest(
    @field:NotBlank(message = "Product name is required")
    @field:Size(min = 1, max = 255, message = "Product name must be between 1 and 255 characters")
    val name: String,
    
    @field:Size(max = 1000, message = "Description cannot exceed 1000 characters")
    val description: String,
    
    @field:DecimalMin(value = "0.0", inclusive = false, message = "Price must be greater than 0")
    val price: Double,
    
    @field:Min(value = 0, message = "Stock cannot be negative")
    val stock: Int,
    
    @field:NotBlank(message = "Category is required")
    @field:Size(min = 1, max = 100, message = "Category must be between 1 and 100 characters")
    val category: String,
    
    @field:NotBlank(message = "SKU is required")
    @field:Pattern(regexp = "^[A-Z0-9-]+$", message = "SKU must contain only uppercase letters, numbers, and hyphens")
    val sku: String
)

/**
 * Request DTO for updating a product.
 */
data class UpdateProductRequest(
    @field:Size(min = 1, max = 255, message = "Product name must be between 1 and 255 characters")
    val name: String?,
    
    @field:Size(max = 1000, message = "Description cannot exceed 1000 characters")
    val description: String?,
    
    @field:DecimalMin(value = "0.0", inclusive = false, message = "Price must be greater than 0")
    val price: Double?,
    
    @field:Size(min = 1, max = 100, message = "Category must be between 1 and 100 characters")
    val category: String?
)

/**
 * Request DTO for stock operations.
 */
data class StockOperationRequest(
    @field:Min(value = 1, message = "Quantity must be at least 1")
    val quantity: Int,
    
    @field:Size(max = 255, message = "Reason cannot exceed 255 characters")
    val reason: String? = null
)