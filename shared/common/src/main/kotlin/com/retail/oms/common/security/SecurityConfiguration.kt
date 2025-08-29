package com.retail.oms.common.security

import jakarta.servlet.http.HttpServletResponse
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource

/**
 * Security Configuration for retail-oms microservices.
 * 
 * Teaching Note: This demonstrates:
 * 1. JWT-based stateless authentication
 * 2. Method-level security with @PreAuthorize
 * 3. CORS configuration for cross-origin requests
 * 4. Public endpoints for health checks and actuator
 * 5. Role-based access control (RBAC)
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
class SecurityConfiguration(
    private val jwtAuthenticationFilter: JwtAuthenticationFilter
) {

    /**
     * Main security filter chain configuration
     */
    @Bean
    fun filterChain(http: HttpSecurity): SecurityFilterChain {
        http
            // Disable CSRF for stateless APIs
            .csrf { it.disable() }
            
            // Configure CORS
            .cors { cors -> cors.configurationSource(corsConfigurationSource()) }
            
            // Configure session management (stateless)
            .sessionManagement { session ->
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            }
            
            // Configure authorization rules
            .authorizeHttpRequests { auth ->
                auth
                    // Public endpoints - no authentication required
                    .requestMatchers(
                        "/actuator/**",
                        "/health",
                        "/health/**",
                        "/info",
                        "/metrics",
                        "/prometheus",
                        "/swagger-ui/**",
                        "/v3/api-docs/**",
                        "/swagger-resources/**",
                        "/webjars/**"
                    ).permitAll()
                    
                    // Authentication endpoints
                    .requestMatchers(HttpMethod.POST, "/auth/login", "/auth/register").permitAll()
                    .requestMatchers(HttpMethod.POST, "/auth/refresh").permitAll()
                    
                    // Public product catalog endpoints (read-only)
                    .requestMatchers(HttpMethod.GET, "/api/v1/products/**").permitAll()
                    
                    // Admin-only endpoints
                    .requestMatchers("/admin/**").hasRole("ADMIN")
                    .requestMatchers(HttpMethod.DELETE, "/api/v1/**").hasRole("ADMIN")
                    
                    // Service-specific endpoints
                    .requestMatchers("/api/v1/orders/**").hasAnyRole("CUSTOMER", "ADMIN", "SUPPORT")
                    .requestMatchers("/api/v1/payments/**").hasAnyRole("CUSTOMER", "ADMIN", "FINANCE")
                    .requestMatchers("/api/v1/users/**").hasAnyRole("CUSTOMER", "ADMIN", "SUPPORT")
                    .requestMatchers("/api/v1/notifications/**").hasAnyRole("CUSTOMER", "ADMIN", "SUPPORT")
                    
                    // All other endpoints require authentication
                    .anyRequest().authenticated()
            }
            
            // Add JWT filter before username/password authentication filter
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter::class.java)
            
            // Configure exception handling
            .exceptionHandling { exceptions ->
                exceptions
                    .authenticationEntryPoint { _, response, _ ->
                        response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized")
                    }
                    .accessDeniedHandler { _, response, _ ->
                        response.sendError(HttpServletResponse.SC_FORBIDDEN, "Access Denied")
                    }
            }

        return http.build()
    }
    
    /**
     * CORS configuration for cross-origin requests
     */
    @Bean
    fun corsConfigurationSource(): CorsConfigurationSource {
        val configuration = CorsConfiguration()
        
        // Allow specific origins (configure based on your frontend)
        configuration.allowedOriginPatterns = listOf(
            "http://localhost:*",
            "https://*.retail-oms.com",
            "https://retail-oms.com"
        )
        
        // Allow specific methods
        configuration.allowedMethods = listOf(
            "GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"
        )
        
        // Allow specific headers
        configuration.allowedHeaders = listOf(
            "Authorization", 
            "Content-Type", 
            "X-Requested-With",
            "X-API-Version",
            "X-Correlation-ID"
        )
        
        // Allow credentials (cookies, authorization headers)
        configuration.allowCredentials = true
        
        // Cache preflight responses for 1 hour
        configuration.maxAge = 3600L
        
        val source = UrlBasedCorsConfigurationSource()
        source.registerCorsConfiguration("/**", configuration)
        return source
    }
    
    /**
     * Password encoder bean
     */
    @Bean
    fun passwordEncoder(): PasswordEncoder {
        return BCryptPasswordEncoder(12) // Use strength 12 for production
    }
}