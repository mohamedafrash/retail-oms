package com.retail.oms.notification.service

import com.retail.oms.notification.domain.Notification
import com.retail.oms.notification.domain.NotificationStatus
import com.retail.oms.notification.domain.NotificationType
import com.retail.oms.notification.repository.NotificationRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.*

/**
 * Notification Service with multi-channel communication.
 * 
 * Teaching Note: This demonstrates:
 * 1. Event-driven notification processing
 * 2. Multi-channel communication (Email, SMS, Push)
 * 3. Template-based message generation
 * 4. Delivery tracking and retry logic
 * 5. User preference management
 */
@Service
@Transactional
class NotificationService(
    private val notificationRepository: NotificationRepository,
    private val emailService: EmailService,
    private val smsService: SmsService,
    private val pushNotificationService: PushNotificationService,
    private val templateService: TemplateService
) {

    /**
     * Send notification with automatic channel selection
     */
    fun sendNotification(request: SendNotificationRequest): Notification {
        // Step 1: Create notification record
        val notification = Notification(
            userId = request.userId,
            type = request.type,
            channel = request.preferredChannel,
            subject = request.subject,
            content = request.content,
            metadata = request.metadata
        )
        
        val savedNotification = notificationRepository.save(notification)
        
        // Step 2: Send via appropriate channel
        try {
            when (request.preferredChannel) {
                NotificationChannel.EMAIL -> {
                    val emailRequest = EmailRequest(
                        to = request.recipientEmail!!,
                        subject = request.subject,
                        content = request.content,
                        isHtml = request.isHtmlContent,
                        templateId = request.templateId
                    )
                    
                    val result = emailService.sendEmail(emailRequest)
                    if (result.isSuccessful) {
                        savedNotification.markAsSent(result.externalId)
                    } else {
                        savedNotification.markAsFailed(result.errorMessage)
                    }
                }
                
                NotificationChannel.SMS -> {
                    val smsRequest = SmsRequest(
                        phoneNumber = request.recipientPhone!!,
                        message = request.content,
                        templateId = request.templateId
                    )
                    
                    val result = smsService.sendSms(smsRequest)
                    if (result.isSuccessful) {
                        savedNotification.markAsSent(result.externalId)
                    } else {
                        savedNotification.markAsFailed(result.errorMessage)
                    }
                }
                
                NotificationChannel.PUSH -> {
                    val pushRequest = PushNotificationRequest(
                        userId = request.userId,
                        title = request.subject,
                        body = request.content,
                        data = request.metadata
                    )
                    
                    val result = pushNotificationService.sendPush(pushRequest)
                    if (result.isSuccessful) {
                        savedNotification.markAsSent(result.externalId)
                    } else {
                        savedNotification.markAsFailed(result.errorMessage)
                    }
                }
            }
            
            return notificationRepository.save(savedNotification)
            
        } catch (e: Exception) {
            savedNotification.markAsFailed("Service error: ${e.message}")
            return notificationRepository.save(savedNotification)
        }
    }
    
    /**
     * Send templated notification
     */
    fun sendTemplatedNotification(request: TemplatedNotificationRequest): Notification {
        // Generate content from template
        val templateContent = templateService.generateContent(
            templateId = request.templateId,
            variables = request.templateVariables
        )
        
        val notificationRequest = SendNotificationRequest(
            userId = request.userId,
            type = request.type,
            preferredChannel = request.preferredChannel,
            subject = templateContent.subject,
            content = templateContent.body,
            isHtmlContent = templateContent.isHtml,
            recipientEmail = request.recipientEmail,
            recipientPhone = request.recipientPhone,
            templateId = request.templateId,
            metadata = request.metadata
        )
        
        return sendNotification(notificationRequest)
    }
    
    /**
     * Retry failed notifications
     */
    fun retryFailedNotifications(maxAge: Int = 24): List<Notification> {
        val failedNotifications = notificationRepository.findFailedNotificationsForRetry(maxAge)
        val retriedNotifications = mutableListOf<Notification>()
        
        for (notification in failedNotifications) {
            if (notification.canRetry()) {
                try {
                    // Reconstruct and retry the notification
                    notification.retry()
                    notificationRepository.save(notification)
                    retriedNotifications.add(notification)
                } catch (e: Exception) {
                    notification.markAsFailed("Retry failed: ${e.message}")
                    notificationRepository.save(notification)
                }
            }
        }
        
        return retriedNotifications
    }
    
    /**
     * Get notification history for user
     */
    @Transactional(readOnly = true)
    fun getNotificationHistory(userId: UUID, page: Int = 0, size: Int = 20): List<Notification> {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(
            userId, 
            org.springframework.data.domain.PageRequest.of(page, size)
        ).content
    }
    
    /**
     * Mark notification as read
     */
    fun markAsRead(notificationId: UUID): Notification {
        val notification = getNotificationById(notificationId)
        notification.markAsRead()
        return notificationRepository.save(notification)
    }
    
    /**
     * Get notification by ID
     */
    @Transactional(readOnly = true)
    fun getNotificationById(id: UUID): Notification {
        return notificationRepository.findById(id).orElseThrow {
            NotificationNotFoundException("Notification with ID '$id' not found")
        }
    }
    
    /**
     * Get unread notification count for user
     */
    @Transactional(readOnly = true)
    fun getUnreadCount(userId: UUID): Int {
        return notificationRepository.countByUserIdAndReadAtIsNull(userId)
    }
}

/**
 * DTOs for notification service
 */
data class SendNotificationRequest(
    val userId: UUID,
    val type: NotificationType,
    val preferredChannel: NotificationChannel,
    val subject: String,
    val content: String,
    val isHtmlContent: Boolean = false,
    val recipientEmail: String? = null,
    val recipientPhone: String? = null,
    val templateId: String? = null,
    val metadata: Map<String, Any> = emptyMap()
)

data class TemplatedNotificationRequest(
    val userId: UUID,
    val type: NotificationType,
    val preferredChannel: NotificationChannel,
    val templateId: String,
    val templateVariables: Map<String, Any>,
    val recipientEmail: String? = null,
    val recipientPhone: String? = null,
    val metadata: Map<String, Any> = emptyMap()
)

enum class NotificationChannel {
    EMAIL,
    SMS,
    PUSH,
    IN_APP
}

/**
 * Template content result
 */
data class TemplateContent(
    val subject: String,
    val body: String,
    val isHtml: Boolean = false
)

/**
 * Service response classes
 */
data class NotificationResult(
    val isSuccessful: Boolean,
    val externalId: String? = null,
    val errorMessage: String? = null
)

/**
 * Exception classes
 */
class NotificationNotFoundException(message: String) : RuntimeException(message)
class NotificationSendingException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)