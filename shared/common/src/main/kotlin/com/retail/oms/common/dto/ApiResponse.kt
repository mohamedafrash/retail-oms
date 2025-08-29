package com.retail.oms.common.dto

import com.fasterxml.jackson.annotation.JsonInclude
import java.time.LocalDateTime

/**
 * Standardized API response wrapper.
 * 
 * Teaching Note: Consistent response format across all services:
 * 1. Makes frontend integration easier
 * 2. Provides consistent error handling
 * 3. Includes metadata like timestamps and request IDs
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
data class ApiResponse<T>(
    val success: Boolean,
    val data: T? = null,
    val error: ErrorDetails? = null,
    val timestamp: LocalDateTime = LocalDateTime.now(),
    val requestId: String? = null
) {
    companion object {
        /**
         * Creates a successful response with data.
         */
        fun <T> success(data: T, requestId: String? = null): ApiResponse<T> {
            return ApiResponse(
                success = true,
                data = data,
                requestId = requestId
            )
        }
        
        /**
         * Creates an error response.
         */
        fun <T> error(
            code: String,
            message: String,
            details: String? = null,
            requestId: String? = null
        ): ApiResponse<T> {
            return ApiResponse(
                success = false,
                error = ErrorDetails(code, message, details),
                requestId = requestId
            )
        }
        
        /**
         * Creates an error response from exception.
         */
        fun <T> error(
            exception: Exception,
            code: String = "INTERNAL_ERROR",
            requestId: String? = null
        ): ApiResponse<T> {
            return ApiResponse(
                success = false,
                error = ErrorDetails(code, exception.message ?: "Unknown error", null),
                requestId = requestId
            )
        }
    }
}

/**
 * Detailed error information.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
data class ErrorDetails(
    val code: String,
    val message: String,
    val details: String? = null
)