package com.retail.oms.order.repository

import com.retail.oms.order.domain.Order
import com.retail.oms.order.domain.OrderStatus
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.time.LocalDateTime
import java.util.*

/**
 * Repository interface for Order entities.
 * 
 * Teaching Note: This demonstrates:
 * 1. Spring Data JPA repository patterns
 * 2. Complex query methods for business requirements
 * 3. Custom queries for reporting and analytics
 */
@Repository
interface OrderRepository : JpaRepository<Order, UUID> {
    
    /**
     * Find orders by customer ID with pagination.
     */
    fun findByCustomerId(customerId: UUID, pageable: Pageable): Page<Order>
    
    /**
     * Find orders by status.
     */
    fun findByStatus(status: OrderStatus): List<Order>
    
    /**
     * Find orders by status with pagination.
     */
    fun findByStatus(status: OrderStatus, pageable: Pageable): Page<Order>
    
    /**
     * Find orders created within a date range.
     */
    fun findByCreatedAtBetween(startDate: LocalDateTime, endDate: LocalDateTime): List<Order>
    
    /**
     * Find orders by customer and status.
     */
    fun findByCustomerIdAndStatus(customerId: UUID, status: OrderStatus): List<Order>
    
    /**
     * Find orders by order number.
     */
    fun findByOrderNumber(orderNumber: String): Order?
    
    /**
     * Count orders by customer.
     */
    fun countByCustomerId(customerId: UUID): Long
    
    /**
     * Find pending orders older than specified date.
     */
    fun findByStatusAndCreatedAtBefore(status: OrderStatus, date: LocalDateTime): List<Order>
}