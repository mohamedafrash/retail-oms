package com.retail.oms.payment.domain

import jakarta.persistence.*
import java.math.BigDecimal
import java.time.LocalDateTime
import java.util.*

/**
 * Payment aggregate root in DDD.
 * 
 * Teaching Note: This demonstrates:
 * 1. Rich domain model with payment business rules
 * 2. State machine pattern for payment status
 * 3. Support for multiple payment methods
 * 4. Refund and chargeback handling
 * 5. Audit trail for financial transactions
 */
@Entity
@Table(name = "payments")
class Payment(
    @Column(nullable = false)
    val orderId: UUID,
    
    @Column(nullable = false)
    val customerId: UUID,
    
    @Column(nullable = false, precision = 10, scale = 2)
    val amount: BigDecimal,
    
    @Column(nullable = false, length = 3)
    val currency: String = "GBP",
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    val method: PaymentMethod,
    
    @Embedded
    val paymentDetails: PaymentDetails
) {
    
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    val id: UUID? = null
    
    @Column(nullable = false, unique = true)
    val paymentNumber: String = "PAY-${System.currentTimeMillis()}"
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: PaymentStatus = PaymentStatus.PENDING
        private set
    
    @Column(precision = 10, scale = 2)
    var refundedAmount: BigDecimal = BigDecimal.ZERO
        private set
    
    @Column
    var processedAt: LocalDateTime? = null
        private set
    
    @Column
    var failedAt: LocalDateTime? = null
        private set
    
    @Column
    var refundedAt: LocalDateTime? = null
        private set
    
    @Column(length = 500)
    var failureReason: String? = null
        private set
    
    @Column
    var externalTransactionId: String? = null
        private set
    
    @Column(nullable = false)
    val createdAt: LocalDateTime = LocalDateTime.now()
    
    @Version
    var version: Long = 0
    
    /**
     * Business rule: Process payment
     */
    fun process(externalTxnId: String) {
        require(status == PaymentStatus.PENDING) { "Can only process pending payments" }
        require(amount > BigDecimal.ZERO) { "Payment amount must be positive" }
        
        status = PaymentStatus.COMPLETED
        processedAt = LocalDateTime.now()
        externalTransactionId = externalTxnId
    }
    
    /**
     * Business rule: Fail payment with reason
     */
    fun fail(reason: String) {
        require(status == PaymentStatus.PENDING) { "Can only fail pending payments" }
        require(reason.isNotBlank()) { "Failure reason is required" }
        
        status = PaymentStatus.FAILED
        failedAt = LocalDateTime.now()
        failureReason = reason
    }
    
    /**
     * Business rule: Refund payment (full or partial)
     */
    fun refund(refundAmount: BigDecimal) {
        require(status == PaymentStatus.COMPLETED) { "Can only refund completed payments" }
        require(refundAmount > BigDecimal.ZERO) { "Refund amount must be positive" }
        require(refundedAmount + refundAmount <= amount) { 
            "Total refund amount cannot exceed original payment amount" 
        }
        
        refundedAmount += refundAmount
        refundedAt = LocalDateTime.now()
        
        // If fully refunded, update status
        if (refundedAmount >= amount) {
            status = PaymentStatus.REFUNDED
        }
    }
    
    /**
     * Business rule: Cancel pending payment
     */
    fun cancel() {
        require(status == PaymentStatus.PENDING) { "Can only cancel pending payments" }
        
        status = PaymentStatus.CANCELLED
        failedAt = LocalDateTime.now()
        failureReason = "Payment cancelled by user or system"
    }
    
    /**
     * Business rule: Check if payment is successful
     */
    fun isSuccessful(): Boolean = status == PaymentStatus.COMPLETED
    
    /**
     * Business rule: Check if payment can be refunded
     */
    fun canBeRefunded(): Boolean = status == PaymentStatus.COMPLETED && refundedAmount < amount
    
    /**
     * Business rule: Get remaining refundable amount
     */
    fun getRefundableAmount(): BigDecimal = amount - refundedAmount
}

/**
 * Payment status enum representing the payment lifecycle
 */
enum class PaymentStatus {
    PENDING,    // Payment initiated but not processed
    COMPLETED,  // Payment successfully processed
    FAILED,     // Payment failed during processing
    CANCELLED,  // Payment cancelled before processing
    REFUNDED    // Payment fully refunded
}

/**
 * Payment method enum
 */
enum class PaymentMethod {
    CREDIT_CARD,
    DEBIT_CARD,
    PAYPAL,
    STRIPE,
    APPLE_PAY,
    GOOGLE_PAY,
    BANK_TRANSFER
}

/**
 * Payment details value object
 */
@Embeddable
data class PaymentDetails(
    @Column(name = "card_last_four")
    val cardLastFour: String? = null,
    
    @Column(name = "card_type")
    val cardType: String? = null,
    
    @Column(name = "payment_email")
    val paymentEmail: String? = null,
    
    @Column(name = "billing_address_street")
    val billingStreet: String? = null,
    
    @Column(name = "billing_address_city")
    val billingCity: String? = null,
    
    @Column(name = "billing_address_postal_code")
    val billingPostalCode: String? = null,
    
    @Column(name = "billing_address_country")
    val billingCountry: String? = null
)