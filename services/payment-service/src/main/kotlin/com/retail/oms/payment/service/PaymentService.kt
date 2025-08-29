package com.retail.oms.payment.service

import com.retail.oms.payment.domain.Payment
import com.retail.oms.payment.domain.PaymentMethod
import com.retail.oms.payment.domain.PaymentStatus
import com.retail.oms.payment.events.PaymentEventPublisher
import com.retail.oms.payment.events.PaymentCompletedEvent
import com.retail.oms.payment.events.PaymentFailedEvent
import com.retail.oms.payment.events.RefundProcessedEvent
import com.retail.oms.payment.repository.PaymentRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.util.*

/**
 * Payment Service with event-driven architecture.
 * 
 * Teaching Note: This demonstrates:
 * 1. Payment processing with external payment gateways
 * 2. Event-driven notifications to other services
 * 3. Compensation patterns for failed payments
 * 4. Audit trails for financial transactions
 * 5. Integration with fraud detection systems
 */
@Service
@Transactional
class PaymentService(
    private val paymentRepository: PaymentRepository,
    private val paymentEventPublisher: PaymentEventPublisher,
    private val paymentGatewayService: PaymentGatewayService
) {

    /**
     * Process a payment with external gateway integration
     */
    fun processPayment(request: ProcessPaymentRequest): Payment {
        // Step 1: Create payment record
        val payment = Payment(
            orderId = request.orderId,
            customerId = request.customerId,
            amount = request.amount,
            currency = request.currency,
            method = request.method,
            paymentDetails = request.paymentDetails
        )
        
        val savedPayment = paymentRepository.save(payment)
        
        try {
            // Step 2: Process with external gateway
            val gatewayResponse = paymentGatewayService.processPayment(request)
            
            if (gatewayResponse.isSuccessful) {
                // Step 3: Mark payment as completed
                savedPayment.process(gatewayResponse.transactionId)
                val completedPayment = paymentRepository.save(savedPayment)
                
                // Step 4: Publish success event
                val event = PaymentCompletedEvent(
                    aggregateId = completedPayment.id!!,
                    correlationId = request.correlationId,
                    causationId = null,
                    orderId = completedPayment.orderId,
                    customerId = completedPayment.customerId,
                    amount = completedPayment.amount,
                    currency = completedPayment.currency,
                    method = completedPayment.method.name,
                    transactionId = gatewayResponse.transactionId
                )
                
                paymentEventPublisher.publishPaymentCompleted(event)
                return completedPayment
                
            } else {
                // Step 3: Mark payment as failed
                savedPayment.fail(gatewayResponse.errorMessage ?: "Payment failed")
                val failedPayment = paymentRepository.save(savedPayment)
                
                // Step 4: Publish failure event
                val event = PaymentFailedEvent(
                    aggregateId = failedPayment.id!!,
                    correlationId = request.correlationId,
                    causationId = null,
                    orderId = failedPayment.orderId,
                    customerId = failedPayment.customerId,
                    amount = failedPayment.amount,
                    failureReason = gatewayResponse.errorMessage ?: "Payment failed"
                )
                
                paymentEventPublisher.publishPaymentFailed(event)
                return failedPayment
            }
            
        } catch (e: Exception) {
            // Handle gateway communication errors
            savedPayment.fail("Payment gateway error: ${e.message}")
            val failedPayment = paymentRepository.save(savedPayment)
            
            val event = PaymentFailedEvent(
                aggregateId = failedPayment.id!!,
                correlationId = request.correlationId,
                causationId = null,
                orderId = failedPayment.orderId,
                customerId = failedPayment.customerId,
                amount = failedPayment.amount,
                failureReason = "Gateway error: ${e.message}"
            )
            
            paymentEventPublisher.publishPaymentFailed(event)
            throw PaymentProcessingException("Failed to process payment", e)
        }
    }
    
    /**
     * Process a refund
     */
    fun processRefund(paymentId: UUID, refundAmount: BigDecimal, reason: String): Payment {
        val payment = getPaymentById(paymentId)
        
        // Business rule validation
        if (!payment.canBeRefunded()) {
            throw RefundNotAllowedException("Payment cannot be refunded in current state")
        }
        
        try {
            // Process refund with gateway
            val gatewayResponse = paymentGatewayService.processRefund(
                payment.externalTransactionId!!, 
                refundAmount
            )
            
            if (gatewayResponse.isSuccessful) {
                payment.refund(refundAmount)
                val updatedPayment = paymentRepository.save(payment)
                
                // Publish refund event
                val event = RefundProcessedEvent(
                    aggregateId = updatedPayment.id!!,
                    correlationId = UUID.randomUUID(),
                    causationId = null,
                    orderId = updatedPayment.orderId,
                    customerId = updatedPayment.customerId,
                    refundAmount = refundAmount,
                    reason = reason,
                    refundTransactionId = gatewayResponse.transactionId
                )
                
                paymentEventPublisher.publishRefundProcessed(event)
                return updatedPayment
                
            } else {
                throw RefundProcessingException("Refund failed: ${gatewayResponse.errorMessage}")
            }
            
        } catch (e: Exception) {
            throw RefundProcessingException("Failed to process refund", e)
        }
    }
    
    /**
     * Get payment by ID
     */
    @Transactional(readOnly = true)
    fun getPaymentById(id: UUID): Payment {
        return paymentRepository.findById(id).orElseThrow {
            PaymentNotFoundException("Payment with ID '$id' not found")
        }
    }
    
    /**
     * Get payments by order ID
     */
    @Transactional(readOnly = true)
    fun getPaymentsByOrderId(orderId: UUID): List<Payment> {
        return paymentRepository.findByOrderId(orderId)
    }
    
    /**
     * Get payments by customer ID with pagination
     */
    @Transactional(readOnly = true)
    fun getPaymentsByCustomerId(customerId: UUID, page: Int, size: Int): Page<Payment> {
        return paymentRepository.findByCustomerId(customerId, PageRequest.of(page, size))
    }
    
    /**
     * Cancel a pending payment
     */
    fun cancelPayment(paymentId: UUID): Payment {
        val payment = getPaymentById(paymentId)
        payment.cancel()
        return paymentRepository.save(payment)
    }
    
    /**
     * Get payment status
     */
    @Transactional(readOnly = true)
    fun getPaymentStatus(paymentId: UUID): PaymentStatus {
        return getPaymentById(paymentId).status
    }
}

/**
 * Exception classes for payment processing
 */
class PaymentNotFoundException(message: String) : RuntimeException(message)
class PaymentProcessingException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
class RefundProcessingException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
class RefundNotAllowedException(message: String) : RuntimeException(message)