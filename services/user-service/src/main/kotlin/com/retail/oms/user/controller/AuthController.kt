package com.retail.oms.user.controller

import com.retail.oms.common.security.JwtTokenProvider
import com.retail.oms.user.domain.User
import com.retail.oms.user.service.UserService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.web.bind.annotation.*
import java.time.LocalDateTime

/**
 * Authentication Controller for user login, registration, and token management.
 * 
 * Teaching Note: This demonstrates:
 * 1. JWT-based authentication endpoints
 * 2. User registration with validation
 * 3. Login with credential verification
 * 4. Token refresh mechanism
 * 5. Secure API design patterns
 */
@RestController
@RequestMapping("/auth")
@CrossOrigin(origins = ["*"])
class AuthController(
    private val userService: UserService,
    private val jwtTokenProvider: JwtTokenProvider
) {
    
    /**
     * User registration endpoint
     */
    @PostMapping("/register")
    fun register(@Valid @RequestBody request: RegisterRequest): ResponseEntity<AuthResponse> {
        return try {
            // Check if user already exists
            if (userService.existsByEmail(request.email)) {
                return ResponseEntity.badRequest()
                    .body(AuthResponse.error("User with email ${request.email} already exists"))
            }
            
            // Create new user
            val user = userService.createUser(
                email = request.email,
                password = request.password,
                firstName = request.firstName,
                lastName = request.lastName,
                phoneNumber = request.phoneNumber
            )
            
            // Generate JWT token
            val token = jwtTokenProvider.generateToken(
                userId = user.id.toString(),
                email = user.email,
                roles = user.roles.map { it.name }
            )
            
            ResponseEntity.ok(
                AuthResponse.success(
                    token = token,
                    refreshToken = generateRefreshToken(user),
                    user = UserInfo.fromUser(user)
                )
            )
            
        } catch (e: Exception) {
            ResponseEntity.badRequest()
                .body(AuthResponse.error("Registration failed: ${e.message}"))
        }
    }
    
    /**
     * User login endpoint
     */
    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequest): ResponseEntity<AuthResponse> {
        return try {
            // Authenticate user
            val user = userService.authenticate(request.email, request.password)
            
            // Record login
            user.recordLogin()
            userService.save(user)
            
            // Generate JWT token
            val token = jwtTokenProvider.generateToken(
                userId = user.id.toString(),
                email = user.email,
                roles = user.roles.map { it.name }
            )
            
            ResponseEntity.ok(
                AuthResponse.success(
                    token = token,
                    refreshToken = generateRefreshToken(user),
                    user = UserInfo.fromUser(user)
                )
            )
            
        } catch (e: BadCredentialsException) {
            ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(AuthResponse.error("Invalid email or password"))
        } catch (e: Exception) {
            ResponseEntity.badRequest()
                .body(AuthResponse.error("Login failed: ${e.message}"))
        }
    }
    
    /**
     * Token refresh endpoint
     */
    @PostMapping("/refresh")
    fun refreshToken(@Valid @RequestBody request: RefreshTokenRequest): ResponseEntity<AuthResponse> {
        return try {
            // Validate refresh token (implement refresh token logic)
            if (!isValidRefreshToken(request.refreshToken)) {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(AuthResponse.error("Invalid refresh token"))
            }
            
            // Extract user info from refresh token
            val userId = extractUserIdFromRefreshToken(request.refreshToken)
            val user = userService.getUserById(userId)
            
            // Generate new access token
            val newToken = jwtTokenProvider.generateToken(
                userId = user.id.toString(),
                email = user.email,
                roles = user.roles.map { it.name }
            )
            
            ResponseEntity.ok(
                AuthResponse.success(
                    token = newToken,
                    refreshToken = request.refreshToken, // Keep same refresh token
                    user = UserInfo.fromUser(user)
                )
            )
            
        } catch (e: Exception) {
            ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(AuthResponse.error("Token refresh failed: ${e.message}"))
        }
    }
    
    /**
     * Get current user profile
     */
    @GetMapping("/profile")
    fun getProfile(@RequestHeader("Authorization") authHeader: String): ResponseEntity<UserInfo> {
        return try {
            val token = authHeader.removePrefix("Bearer ")
            val userId = jwtTokenProvider.getUserIdFromToken(token)
            val user = userService.getUserById(java.util.UUID.fromString(userId))
            
            ResponseEntity.ok(UserInfo.fromUser(user))
            
        } catch (e: Exception) {
            ResponseEntity.status(HttpStatus.UNAUTHORIZED).build()
        }
    }
    
    /**
     * Logout endpoint (for completeness, JWT is stateless)
     */
    @PostMapping("/logout")
    fun logout(): ResponseEntity<Map<String, String>> {
        // In a stateless JWT system, logout is handled client-side
        // by removing the token. This endpoint is for consistency.
        return ResponseEntity.ok(mapOf("message" to "Logged out successfully"))
    }
    
    // Helper methods for refresh token management
    private fun generateRefreshToken(user: User): String {
        // Simple refresh token implementation - in production, use a separate token store
        return jwtTokenProvider.generateToken(
            userId = user.id.toString(),
            email = user.email,
            roles = listOf("REFRESH")
        )
    }
    
    private fun isValidRefreshToken(refreshToken: String): Boolean {
        return try {
            val roles = jwtTokenProvider.getRolesFromToken(refreshToken)
            roles.contains("REFRESH") && jwtTokenProvider.validateToken(refreshToken)
        } catch (e: Exception) {
            false
        }
    }
    
    private fun extractUserIdFromRefreshToken(refreshToken: String): java.util.UUID {
        val userId = jwtTokenProvider.getUserIdFromToken(refreshToken)
        return java.util.UUID.fromString(userId)
    }
}

/**
 * Data Transfer Objects for authentication
 */
data class RegisterRequest(
    val email: String,
    val password: String,
    val firstName: String,
    val lastName: String,
    val phoneNumber: String?
)

data class LoginRequest(
    val email: String,
    val password: String
)

data class RefreshTokenRequest(
    val refreshToken: String
)

data class AuthResponse(
    val success: Boolean,
    val message: String?,
    val token: String?,
    val refreshToken: String?,
    val user: UserInfo?,
    val timestamp: LocalDateTime = LocalDateTime.now()
) {
    companion object {
        fun success(token: String, refreshToken: String, user: UserInfo): AuthResponse {
            return AuthResponse(
                success = true,
                message = null,
                token = token,
                refreshToken = refreshToken,
                user = user
            )
        }
        
        fun error(message: String): AuthResponse {
            return AuthResponse(
                success = false,
                message = message,
                token = null,
                refreshToken = null,
                user = null
            )
        }
    }
}

data class UserInfo(
    val id: String,
    val email: String,
    val firstName: String,
    val lastName: String,
    val phoneNumber: String?,
    val roles: List<String>,
    val emailVerified: Boolean,
    val lastLogin: LocalDateTime?
) {
    companion object {
        fun fromUser(user: User): UserInfo {
            return UserInfo(
                id = user.id.toString(),
                email = user.email,
                firstName = user.firstName,
                lastName = user.lastName,
                phoneNumber = user.phoneNumber,
                roles = user.roles.map { it.name },
                emailVerified = user.isEmailVerified(),
                lastLogin = user.lastLoginAt
            )
        }
    }
}