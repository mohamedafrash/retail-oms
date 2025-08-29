package com.retail.oms.common.security

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

/**
 * JWT Authentication Filter for processing JWT tokens in HTTP requests.
 * 
 * Teaching Note: This demonstrates:
 * 1. Servlet filter chain integration
 * 2. JWT token extraction from Authorization header
 * 3. Security context population for authenticated users
 * 4. Role-based authorization setup
 * 5. Service-to-service authentication handling
 */
@Component
class JwtAuthenticationFilter(
    private val jwtTokenProvider: JwtTokenProvider
) : OncePerRequestFilter() {

    companion object {
        private const val AUTHORIZATION_HEADER = "Authorization"
        private const val BEARER_PREFIX = "Bearer "
    }

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        try {
            val token = extractTokenFromRequest(request)
            
            if (token != null && jwtTokenProvider.validateToken(token)) {
                val authentication = createAuthentication(token, request)
                SecurityContextHolder.getContext().authentication = authentication
            }
        } catch (e: Exception) {
            logger.error("Cannot set user authentication", e)
            // Clear security context on error
            SecurityContextHolder.clearContext()
        }

        filterChain.doFilter(request, response)
    }
    
    /**
     * Extract JWT token from Authorization header
     */
    private fun extractTokenFromRequest(request: HttpServletRequest): String? {
        val bearerToken = request.getHeader(AUTHORIZATION_HEADER)
        return if (bearerToken != null && bearerToken.startsWith(BEARER_PREFIX)) {
            bearerToken.substring(BEARER_PREFIX.length)
        } else {
            null
        }
    }
    
    /**
     * Create Spring Security authentication object from JWT token
     */
    private fun createAuthentication(
        token: String,
        request: HttpServletRequest
    ): UsernamePasswordAuthenticationToken {
        
        val userId = jwtTokenProvider.getUserIdFromToken(token)
        val roles = jwtTokenProvider.getRolesFromToken(token)
        val permissions = jwtTokenProvider.getPermissionsFromToken(token)
        
        // Create authorities from roles and permissions
        val authorities = mutableListOf<SimpleGrantedAuthority>()
        
        // Add roles with ROLE_ prefix (Spring Security convention)
        roles.forEach { role ->
            authorities.add(SimpleGrantedAuthority("ROLE_$role"))
        }
        
        // Add permissions as-is
        permissions.forEach { permission ->
            authorities.add(SimpleGrantedAuthority(permission))
        }
        
        // Create authentication token
        val authentication = UsernamePasswordAuthenticationToken(
            userId, 
            null, 
            authorities
        )
        
        // Set additional details
        authentication.details = WebAuthenticationDetailsSource().buildDetails(request)
        
        // Add custom attributes for service tokens
        if (jwtTokenProvider.isServiceToken(token)) {
            val serviceName = jwtTokenProvider.getServiceFromToken(token)
            authentication.details = ServiceAuthenticationDetails(request, serviceName)
        }
        
        return authentication
    }
}

/**
 * Custom authentication details for service-to-service calls
 */
class ServiceAuthenticationDetails(
    request: HttpServletRequest,
    val serviceName: String?
) : WebAuthenticationDetailsSource().buildDetails(request) {
    
    fun isServiceAuthentication(): Boolean = serviceName != null
}