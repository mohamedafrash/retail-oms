package com.retail.oms.productcatalog.controller

import com.retail.oms.productcatalog.service.ProductAlreadyExistsException
import com.retail.oms.productcatalog.service.ProductNotFoundException
import com.retail.oms.productcatalog.service.InsufficientStockException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import java.time.LocalDateTime

/**
 * Global exception handler for consistent error responses.
 * 
 * Teaching Note: @RestControllerAdvice provides:
 * 1. Centralized exception handling across all controllers
 * 2. Consistent error response format
 * 3. Proper HTTP status code mapping
 * 4. Request/response logging integration
 */
@RestControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(ProductNotFoundException::class)
    fun handleProductNotFound(ex: ProductNotFoundException): ResponseEntity<ErrorResponse> {
        val error = ErrorResponse(
            error = ex.message ?: "Product not found",
            timestamp = LocalDateTime.now(),
            status = HttpStatus.NOT_FOUND.value()
        )
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error)
    }

    @ExceptionHandler(ProductAlreadyExistsException::class)
    fun handleProductAlreadyExists(ex: ProductAlreadyExistsException): ResponseEntity<ErrorResponse> {
        val error = ErrorResponse(
            error = ex.message ?: "Product already exists",
            timestamp = LocalDateTime.now(),
            status = HttpStatus.CONFLICT.value()
        )
        return ResponseEntity.status(HttpStatus.CONFLICT).body(error)
    }

    @ExceptionHandler(InsufficientStockException::class)
    fun handleInsufficientStock(ex: InsufficientStockException): ResponseEntity<ErrorResponse> {
        val error = ErrorResponse(
            error = ex.message ?: "Insufficient stock",
            timestamp = LocalDateTime.now(),
            status = HttpStatus.BAD_REQUEST.value()
        )
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error)
    }

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidationErrors(ex: MethodArgumentNotValidException): ResponseEntity<ErrorResponse> {
        val errors = ex.bindingResult.fieldErrors
            .map { "${it.field}: ${it.defaultMessage}" }
            .joinToString(", ")
            
        val error = ErrorResponse(
            error = "Validation failed: $errors",
            timestamp = LocalDateTime.now(),
            status = HttpStatus.BAD_REQUEST.value()
        )
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error)
    }

    @ExceptionHandler(IllegalArgumentException::class)
    fun handleIllegalArgument(ex: IllegalArgumentException): ResponseEntity<ErrorResponse> {
        val error = ErrorResponse(
            error = ex.message ?: "Invalid argument",
            timestamp = LocalDateTime.now(),
            status = HttpStatus.BAD_REQUEST.value()
        )
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error)
    }

    @ExceptionHandler(Exception::class)
    fun handleGenericException(ex: Exception): ResponseEntity<ErrorResponse> {
        val error = ErrorResponse(
            error = "An internal error occurred",
            timestamp = LocalDateTime.now(),
            status = HttpStatus.INTERNAL_SERVER_ERROR.value()
        )
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(error)
    }
}

/**
 * Standardized error response format.
 */
data class ErrorResponse(
    val error: String,
    val timestamp: LocalDateTime,
    val status: Int
)