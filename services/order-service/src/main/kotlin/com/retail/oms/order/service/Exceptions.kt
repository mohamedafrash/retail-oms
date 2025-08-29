package com.retail.oms.order.service

/**
 * Custom exceptions for Order service operations.
 */

class OrderNotFoundException(message: String) : RuntimeException(message)

class ProductNotFoundException(message: String) : RuntimeException(message)

class InsufficientStockException(message: String) : RuntimeException(message)

class ProductServiceException(message: String) : RuntimeException(message)

class OrderStatusException(message: String) : RuntimeException(message)