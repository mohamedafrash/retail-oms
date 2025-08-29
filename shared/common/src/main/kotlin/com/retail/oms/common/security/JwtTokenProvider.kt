package com.retail.oms.common.security

import io.jsonwebtoken.Claims
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.springframework.beans.factory.annotation.Value
import org.springframework.security.core.userdetails.UserDetails
import org.springframework.stereotype.Component
import java.util.*
import javax.crypto.SecretKey

/**
 * JWT Token Provider for microservices authentication.
 * 
 * Teaching Note: This demonstrates:
 * 1. JWT token generation and validation
 * 2. Stateless authentication across microservices
 * 3. Claims-based authorization
 * 4. Token expiration and refresh strategies
 * 5. Cryptographic security with HMAC-SHA algorithms
 */
@Component
class JwtTokenProvider(
    @Value("\${jwt.secret:myVeryLongSecretKeyThatShouldBeAtLeast256BitsForHS256Algorithm}")
    private val jwtSecret: String,
    
    @Value("\${jwt.expiration:86400000}")
    private val jwtExpirationInMs: Long = 86400000 // 24 hours
) {
    
    private val key: SecretKey by lazy {
        Keys.hmacShaKeyFor(jwtSecret.toByteArray())
    }
    
    /**
     * Generate JWT token for user with roles and permissions
     */
    fun generateToken(
        userId: String,
        email: String,
        roles: List<String>,
        permissions: List<String> = emptyList()
    ): String {
        val now = Date()
        val expiryDate = Date(now.time + jwtExpirationInMs)
        
        return Jwts.builder()
            .subject(userId)
            .claim("email", email)
            .claim("roles", roles)
            .claim("permissions", permissions)
            .claim("iat", now)
            .expiration(expiryDate)
            .signWith(key)
            .compact()
    }
    
    /**
     * Generate token for service-to-service communication
     */
    fun generateServiceToken(serviceName: String, permissions: List<String>): String {
        val now = Date()
        val expiryDate = Date(now.time + jwtExpirationInMs)
        
        return Jwts.builder()
            .subject("service:$serviceName")
            .claim("service", serviceName)
            .claim("permissions", permissions)
            .claim("type", "service")
            .claim("iat", now)
            .expiration(expiryDate)
            .signWith(key)
            .compact()
    }
    
    /**
     * Extract user ID from token
     */
    fun getUserIdFromToken(token: String): String {
        val claims = getAllClaimsFromToken(token)
        return claims.subject
    }
    
    /**
     * Extract user email from token
     */
    fun getEmailFromToken(token: String): String? {
        val claims = getAllClaimsFromToken(token)
        return claims.get("email", String::class.java)
    }
    
    /**
     * Extract user roles from token
     */
    fun getRolesFromToken(token: String): List<String> {
        val claims = getAllClaimsFromToken(token)
        @Suppress("UNCHECKED_CAST")
        return claims.get("roles", List::class.java) as? List<String> ?: emptyList()
    }
    
    /**
     * Extract permissions from token
     */
    fun getPermissionsFromToken(token: String): List<String> {
        val claims = getAllClaimsFromToken(token)
        @Suppress("UNCHECKED_CAST")
        return claims.get("permissions", List::class.java) as? List<String> ?: emptyList()
    }
    
    /**
     * Check if token is for service-to-service communication
     */
    fun isServiceToken(token: String): Boolean {
        val claims = getAllClaimsFromToken(token)
        return claims.get("type", String::class.java) == "service"
    }
    
    /**
     * Get service name from service token
     */
    fun getServiceFromToken(token: String): String? {
        if (!isServiceToken(token)) return null
        val claims = getAllClaimsFromToken(token)
        return claims.get("service", String::class.java)
    }
    
    /**
     * Extract expiration date from token
     */
    fun getExpirationDateFromToken(token: String): Date {
        val claims = getAllClaimsFromToken(token)
        return claims.expiration
    }
    
    /**
     * Check if token is expired
     */
    fun isTokenExpired(token: String): Boolean {
        val expirationDate = getExpirationDateFromToken(token)
        return expirationDate.before(Date())
    }
    
    /**
     * Validate token against user details
     */
    fun validateToken(token: String, userDetails: UserDetails): Boolean {
        val userId = getUserIdFromToken(token)
        return userId == userDetails.username && !isTokenExpired(token)
    }
    
    /**
     * Validate token (generic validation)
     */
    fun validateToken(token: String): Boolean {
        return try {
            getAllClaimsFromToken(token)
            !isTokenExpired(token)
        } catch (e: Exception) {
            false
        }
    }
    
    /**
     * Extract all claims from token
     */
    private fun getAllClaimsFromToken(token: String): Claims {
        return Jwts.parser()
            .verifyWith(key)
            .build()
            .parseSignedClaims(token)
            .payload
    }
    
    /**
     * Get token expiration time in milliseconds
     */
    fun getTokenExpirationTime(): Long = jwtExpirationInMs
}