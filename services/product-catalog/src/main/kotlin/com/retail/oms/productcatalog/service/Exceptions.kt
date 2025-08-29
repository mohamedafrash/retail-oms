package com.retail.oms.productcatalog.service

/**
 * Custom exceptions for Product service operations.
 * 
 * Teaching Note: Custom exceptions provide:
 * 1. Clear error semantics
 * 2. Specific HTTP status code mapping
 * 3. Better error handling and logging
 * 4. Type-safe error handling
 */

/**
 * Thrown when attempting to create a product with an existing SKU.
 */
class ProductAlreadyExistsException(message: String) : RuntimeException(message)

/**
 * Thrown when a requested product cannot be found.
 */
class ProductNotFoundException(message: String) : RuntimeException(message)

/**
 * Thrown when there's insufficient stock for an operation.
 */
class InsufficientStockException(message: String) : RuntimeException(message)

/**
 * Thrown when a business rule validation fails.
 */
class ProductBusinessRuleException(message: String) : RuntimeException(message)