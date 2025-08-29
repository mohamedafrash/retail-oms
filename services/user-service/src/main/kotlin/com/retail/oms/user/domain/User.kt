package com.retail.oms.user.domain

import jakarta.persistence.*
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import java.time.LocalDateTime
import java.util.*

/**
 * User aggregate root in DDD with authentication capabilities.
 * 
 * Teaching Note: This demonstrates:
 * 1. User authentication and authorization
 * 2. Password security with BCrypt
 * 3. User profile management
 * 4. Role-based access control (RBAC)
 * 5. Account lifecycle management
 */
@Entity
@Table(name = "users")
class User(
    @Column(nullable = false, unique = true)
    val email: String,
    
    @Column(nullable = false)
    private var passwordHash: String,
    
    @Column(nullable = false)
    val firstName: String,
    
    @Column(nullable = false)
    val lastName: String,
    
    @Column
    val phoneNumber: String? = null
) {
    
    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    val id: UUID? = null
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: UserStatus = UserStatus.ACTIVE
        private set
    
    @ElementCollection(targetClass = UserRole::class, fetch = FetchType.EAGER)
    @CollectionTable(name = "user_roles", joinColumns = [JoinColumn(name = "user_id")])
    @Enumerated(EnumType.STRING)
    @Column(name = "role")
    val roles: MutableSet<UserRole> = mutableSetOf(UserRole.CUSTOMER)
    
    @Embedded
    var profile: UserProfile? = null
    
    @Column(nullable = false)
    val createdAt: LocalDateTime = LocalDateTime.now()
    
    @Column
    var lastLoginAt: LocalDateTime? = null
        private set
    
    @Column
    var emailVerifiedAt: LocalDateTime? = null
        private set
    
    @Version
    var version: Long = 0
    
    companion object {
        private val passwordEncoder = BCryptPasswordEncoder()
        
        fun createUser(
            email: String, 
            rawPassword: String, 
            firstName: String, 
            lastName: String,
            phoneNumber: String? = null
        ): User {
            require(email.isValidEmail()) { "Invalid email format" }
            require(rawPassword.isValidPassword()) { "Password must be at least 8 characters with upper, lower, number and special char" }
            require(firstName.isNotBlank()) { "First name is required" }
            require(lastName.isNotBlank()) { "Last name is required" }
            
            val hashedPassword = passwordEncoder.encode(rawPassword)
            return User(email, hashedPassword, firstName, lastName, phoneNumber)
        }
    }
    
    /**
     * Business rule: Authenticate user
     */
    fun authenticate(rawPassword: String): Boolean {
        return when (status) {
            UserStatus.ACTIVE -> passwordEncoder.matches(rawPassword, passwordHash)
            UserStatus.SUSPENDED -> throw UserSuspendedException("Account is suspended")
            UserStatus.DEACTIVATED -> throw UserDeactivatedException("Account is deactivated")
        }
    }
    
    /**
     * Business rule: Update password
     */
    fun updatePassword(oldPassword: String, newPassword: String) {
        require(authenticate(oldPassword)) { "Current password is incorrect" }
        require(newPassword.isValidPassword()) { "New password does not meet requirements" }
        
        passwordHash = passwordEncoder.encode(newPassword)
    }
    
    /**
     * Business rule: Add role
     */
    fun addRole(role: UserRole) {
        roles.add(role)
    }
    
    /**
     * Business rule: Remove role
     */
    fun removeRole(role: UserRole) {
        require(role != UserRole.CUSTOMER || roles.size > 1) { 
            "Cannot remove CUSTOMER role if it's the only role" 
        }
        roles.remove(role)
    }
    
    /**
     * Business rule: Check if user has role
     */
    fun hasRole(role: UserRole): Boolean = roles.contains(role)
    
    /**
     * Business rule: Check if user has any admin role
     */
    fun isAdmin(): Boolean = roles.any { it in listOf(UserRole.ADMIN, UserRole.SUPER_ADMIN) }
    
    /**
     * Business rule: Suspend user account
     */
    fun suspend() {
        require(status == UserStatus.ACTIVE) { "Can only suspend active users" }
        status = UserStatus.SUSPENDED
    }
    
    /**
     * Business rule: Reactivate suspended user
     */
    fun reactivate() {
        require(status == UserStatus.SUSPENDED) { "Can only reactivate suspended users" }
        status = UserStatus.ACTIVE
    }
    
    /**
     * Business rule: Deactivate user account
     */
    fun deactivate() {
        require(status == UserStatus.ACTIVE) { "Can only deactivate active users" }
        status = UserStatus.DEACTIVATED
    }
    
    /**
     * Business rule: Verify email
     */
    fun verifyEmail() {
        emailVerifiedAt = LocalDateTime.now()
    }
    
    /**
     * Business rule: Record successful login
     */
    fun recordLogin() {
        lastLoginAt = LocalDateTime.now()
    }
    
    /**
     * Business rule: Update profile
     */
    fun updateProfile(profile: UserProfile) {
        this.profile = profile
    }
    
    /**
     * Business rule: Check if email is verified
     */
    fun isEmailVerified(): Boolean = emailVerifiedAt != null
    
    /**
     * Business rule: Get full name
     */
    fun getFullName(): String = "$firstName $lastName"
}

/**
 * User status enum
 */
enum class UserStatus {
    ACTIVE,      // User can login and use system
    SUSPENDED,   // User temporarily blocked
    DEACTIVATED  // User permanently deactivated
}

/**
 * User roles for authorization
 */
enum class UserRole {
    CUSTOMER,      // Regular customer
    ADMIN,         // System administrator
    SUPER_ADMIN,   // Super administrator
    SUPPORT,       // Customer support
    FINANCE,       // Finance team
    INVENTORY      // Inventory management
}

/**
 * User profile value object
 */
@Embeddable
data class UserProfile(
    @Column(name = "date_of_birth")
    val dateOfBirth: LocalDateTime? = null,
    
    @Column(name = "preferred_language")
    val preferredLanguage: String = "en",
    
    @Column(name = "marketing_opt_in")
    val marketingOptIn: Boolean = false,
    
    @Column(name = "newsletter_opt_in")
    val newsletterOptIn: Boolean = false,
    
    @Embedded
    val defaultAddress: Address? = null
)

/**
 * Address value object
 */
@Embeddable
data class Address(
    @Column(name = "address_street")
    val street: String,
    
    @Column(name = "address_city")
    val city: String,
    
    @Column(name = "address_postal_code")
    val postalCode: String,
    
    @Column(name = "address_country")
    val country: String
)

/**
 * Extension functions for validation
 */
fun String.isValidEmail(): Boolean = matches(Regex("^[A-Za-z0-9+_.-]+@(.+)$"))

fun String.isValidPassword(): Boolean = 
    length >= 8 && 
    contains(Regex("[A-Z]")) && 
    contains(Regex("[a-z]")) && 
    contains(Regex("\\d")) && 
    contains(Regex("[!@#$%^&*(),.?\":{}|<>]"))

/**
 * Exception classes
 */
class UserSuspendedException(message: String) : RuntimeException(message)
class UserDeactivatedException(message: String) : RuntimeException(message)