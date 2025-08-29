package com.retail.oms.common.exceptions

import java.util.*

/**
 * Custom business exceptions for the retail OMS system.
 * 
 * Teaching Note: Custom exceptions help with:
 * 1. Clear error handling
 * 2. Specific HTTP status codes
 * 3. Better logging and monitoring
 */

/**
 * Base exception for all business logic errors.
 */
abstract class BusinessException(
    message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)

/**
 * Thrown when a requested resource cannot be found.
 */
class ResourceNotFoundException(
    resourceType: String,
    identifier: String
) : BusinessException("$resourceType not found with identifier: $identifier")

/**
 * Thrown when a business rule is violated.
 */
class BusinessRuleViolationException(
    rule: String,
    details: String? = null
) : BusinessException("Business rule violation: $rule${details?.let { " - $it" } ?: ""}")

/**
 * Thrown when there's insufficient inventory.
 */
class InsufficientInventoryException(
    productId: UUID,
    requested: Int,
    available: Int
) : BusinessException("Insufficient inventory for product $productId. Requested: $requested, Available: $available")

/**
 * Thrown when a payment operation fails.
 */
class PaymentProcessingException(
    reason: String,
    cause: Throwable? = null
) : BusinessException("Payment processing failed: $reason", cause)

/**
 * Thrown when an operation is not allowed in current state.
 */
class InvalidStateTransitionException(
    currentState: String,
    attemptedState: String,
    entityType: String
) : BusinessException("Cannot transition $entityType from $currentState to $attemptedState")