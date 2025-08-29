# Spring Boot Best Practices

## Overview

This document outlines the Spring Boot best practices implemented in the Retail OMS system, covering configuration, security, testing, and production readiness.

## Project Structure

### Multi-Module Gradle Setup
```
retail-oms/
├── shared/
│   ├── common/          # Shared utilities and configurations
│   └── events/          # Domain events and messaging
├── services/
│   ├── product-catalog/ # Product management service
│   ├── order-service/   # Order processing service
│   └── payment-service/ # Payment processing service
└── infrastructure/
    └── api-gateway/     # Spring Cloud Gateway
```

### Package Organization
```kotlin
com.retail.oms.productcatalog/
├── controller/          # REST controllers
├── service/            # Business logic
├── repository/         # Data access layer
├── domain/            # Domain entities and value objects
├── config/            # Configuration classes
└── events/            # Event handling
```

## Configuration Management

### Application Properties Hierarchy
```yaml
# application.yml (base configuration)
spring:
  application:
    name: product-catalog-service
  profiles:
    active: ${SPRING_PROFILES_ACTIVE:development}

# application-development.yml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/product_catalog
    
# application-kubernetes.yml  
spring:
  datasource:
    url: jdbc:postgresql://${POSTGRES_HOST}:${POSTGRES_PORT}/${POSTGRES_DB}
```

### Configuration Properties Classes
```kotlin
@ConfigurationProperties(prefix = "app.jwt")
@ConstructorBinding
data class JwtProperties(
    val secret: String,
    val expiration: Long,
    val refreshExpiration: Long
)

// Usage in configuration class
@Configuration
@EnableConfigurationProperties(JwtProperties::class)
class SecurityConfig(private val jwtProperties: JwtProperties)
```

## Dependency Injection Best Practices

### Constructor Injection (Preferred)
```kotlin
@Service
class OrderService(
    private val orderRepository: OrderRepository,
    private val eventPublisher: OrderEventPublisher,
    private val productService: ProductService
) {
    // Service implementation
}
```

### Avoid Field Injection
```kotlin
// ❌ Avoid field injection
@Service
class BadService {
    @Autowired
    private lateinit var dependency: SomeDependency
}

// ✅ Use constructor injection instead
@Service
class GoodService(private val dependency: SomeDependency)
```

### Conditional Bean Creation
```kotlin
@Configuration
class MessagingConfig {
    
    @Bean
    @ConditionalOnProperty(name = ["app.messaging.enabled"], havingValue = "true")
    fun kafkaTemplate(): KafkaTemplate<String, Any> {
        return KafkaTemplate(producerFactory())
    }
}
```

## Data Access Layer

### Repository Pattern with Spring Data JPA
```kotlin
@Repository
interface ProductRepository : JpaRepository<Product, UUID> {
    
    fun findByCategory(category: String): List<Product>
    
    @Query("SELECT p FROM Product p WHERE p.stock < :threshold")
    fun findLowStockProducts(@Param("threshold") threshold: Int): List<Product>
    
    @Modifying
    @Query("UPDATE Product p SET p.stock = p.stock - :quantity WHERE p.id = :id")
    fun decreaseStock(@Param("id") id: UUID, @Param("quantity") quantity: Int)
}
```

### Custom Repository Implementation
```kotlin
interface CustomProductRepository {
    fun findProductsWithComplexCriteria(criteria: SearchCriteria): List<Product>
}

@Repository
class CustomProductRepositoryImpl(
    private val entityManager: EntityManager
) : CustomProductRepository {
    
    override fun findProductsWithComplexCriteria(criteria: SearchCriteria): List<Product> {
        val cb = entityManager.criteriaBuilder
        val query = cb.createQuery(Product::class.java)
        // Custom query implementation
        return entityManager.createQuery(query).resultList
    }
}
```

### Transaction Management
```kotlin
@Service
@Transactional
class OrderService {
    
    @Transactional(readOnly = true)
    fun getOrder(id: UUID): Order {
        return orderRepository.findById(id)
            .orElseThrow { OrderNotFoundException("Order not found: $id") }
    }
    
    @Transactional(isolation = Isolation.SERIALIZABLE)
    fun processPayment(orderId: UUID, paymentData: PaymentData): Payment {
        // Critical financial transaction
    }
}
```

## REST API Best Practices

### Controller Design
```kotlin
@RestController
@RequestMapping("/api/v1/products")
@Validated
class ProductController(private val productService: ProductService) {
    
    @GetMapping
    fun getProducts(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
        @RequestParam(required = false) category: String?
    ): ResponseEntity<Page<ProductDto>> {
        val pageable = PageRequest.of(page, size)
        val products = productService.getProducts(pageable, category)
        return ResponseEntity.ok(products)
    }
    
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    fun createProduct(@Valid @RequestBody request: CreateProductRequest): ResponseEntity<ProductDto> {
        val product = productService.createProduct(request)
        return ResponseEntity.status(HttpStatus.CREATED).body(product)
    }
}
```

### Global Exception Handling
```kotlin
@ControllerAdvice
class GlobalExceptionHandler {
    
    @ExceptionHandler(ValidationException::class)
    fun handleValidation(ex: ValidationException): ResponseEntity<ErrorResponse> {
        val error = ErrorResponse(
            code = "VALIDATION_ERROR",
            message = ex.message,
            timestamp = LocalDateTime.now()
        )
        return ResponseEntity.badRequest().body(error)
    }
    
    @ExceptionHandler(EntityNotFoundException::class)
    fun handleNotFound(ex: EntityNotFoundException): ResponseEntity<ErrorResponse> {
        val error = ErrorResponse(
            code = "NOT_FOUND",
            message = ex.message,
            timestamp = LocalDateTime.now()
        )
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(error)
    }
}
```

### Input Validation
```kotlin
data class CreateProductRequest(
    @field:NotBlank(message = "Product name is required")
    @field:Size(max = 100, message = "Product name must not exceed 100 characters")
    val name: String,
    
    @field:NotNull(message = "Price is required")
    @field:DecimalMin(value = "0.01", message = "Price must be positive")
    val price: BigDecimal,
    
    @field:Email(message = "Invalid email format")
    val contactEmail: String?
)
```

## Testing Strategies

### Unit Testing with MockK
```kotlin
@ExtendWith(MockKExtension::class)
class ProductServiceTest {
    
    @MockK
    private lateinit var productRepository: ProductRepository
    
    @MockK
    private lateinit var eventPublisher: ProductEventPublisher
    
    @InjectMockKs
    private lateinit var productService: ProductService
    
    @Test
    fun `should create product successfully`() {
        // Given
        val request = CreateProductRequest("Test Product", BigDecimal("19.99"), "Electronics")
        val expectedProduct = Product("Test Product", BigDecimal("19.99"), "Electronics")
        
        every { productRepository.save(any()) } returns expectedProduct
        every { eventPublisher.publishProductCreated(any()) } just Runs
        
        // When
        val result = productService.createProduct(request)
        
        // Then
        assertThat(result.name).isEqualTo("Test Product")
        verify { productRepository.save(any()) }
        verify { eventPublisher.publishProductCreated(any()) }
    }
}
```

### Integration Testing with TestContainers
```kotlin
@SpringBootTest
@Testcontainers
class ProductRepositoryIntegrationTest {
    
    @Container
    companion object {
        @JvmStatic
        val postgres = PostgreSQLContainer<Nothing>("postgres:16-alpine").apply {
            withDatabaseName("test_db")
            withUsername("test")
            withPassword("test")
        }
    }
    
    @Autowired
    private lateinit var productRepository: ProductRepository
    
    @Test
    fun `should save and retrieve product`() {
        // Given
        val product = Product("Test Product", BigDecimal("29.99"), "Electronics")
        
        // When
        val savedProduct = productRepository.save(product)
        val retrievedProduct = productRepository.findById(savedProduct.id!!)
        
        // Then
        assertThat(retrievedProduct).isPresent
        assertThat(retrievedProduct.get().name).isEqualTo("Test Product")
    }
}
```

### Web Layer Testing
```kotlin
@WebMvcTest(ProductController::class)
class ProductControllerTest {
    
    @Autowired
    private lateinit var mockMvc: MockMvc
    
    @MockBean
    private lateinit var productService: ProductService
    
    @Test
    fun `should return products list`() {
        // Given
        val products = listOf(
            ProductDto("1", "Product 1", BigDecimal("19.99")),
            ProductDto("2", "Product 2", BigDecimal("29.99"))
        )
        val page = PageImpl(products)
        
        every { productService.getProducts(any(), any()) } returns page
        
        // When & Then
        mockMvc.perform(get("/api/v1/products"))
            .andExpect(status().isOk)
            .andExpected(jsonPath("$.content").isArray)
            .andExpect(jsonPath("$.content.length()").value(2))
    }
}
```

## Production Readiness

### Health Checks
```kotlin
@Component
class DatabaseHealthIndicator(
    private val dataSource: DataSource
) : HealthIndicator {
    
    override fun health(): Health {
        return try {
            dataSource.connection.use { connection ->
                if (connection.isValid(5)) {
                    Health.up()
                        .withDetail("database", "PostgreSQL")
                        .withDetail("status", "Connected")
                        .build()
                } else {
                    Health.down()
                        .withDetail("database", "PostgreSQL")
                        .withDetail("error", "Connection invalid")
                        .build()
                }
            }
        } catch (e: Exception) {
            Health.down(e)
                .withDetail("database", "PostgreSQL")
                .build()
        }
    }
}
```

### Custom Metrics
```kotlin
@Component
class BusinessMetrics(private val meterRegistry: MeterRegistry) {
    
    private val orderCounter = Counter.builder("orders.created")
        .description("Number of orders created")
        .register(meterRegistry)
    
    private val revenueGauge = AtomicDouble(0.0).also { revenue ->
        Gauge.builder("revenue.total")
            .description("Total revenue")
            .register(meterRegistry) { revenue.get() }
    }
    
    fun incrementOrderCount() {
        orderCounter.increment()
    }
    
    fun updateRevenue(amount: Double) {
        revenueGauge.set(amount)
    }
}
```

### Graceful Shutdown
```kotlin
@Configuration
class GracefulShutdownConfig {
    
    @Bean
    fun gracefulShutdown(): TomcatServletWebServerFactory {
        return TomcatServletWebServerFactory().apply {
            addConnectorCustomizers { connector ->
                connector.addUpgradeProtocol(Http2Protocol())
            }
        }
    }
    
    @EventListener(ContextClosedEvent::class)
    fun onShutdown() {
        log.info("Application is shutting down gracefully...")
        // Cleanup resources, close connections, etc.
    }
}
```

## Security Configuration

### Method-Level Security
```kotlin
@EnableMethodSecurity(prePostEnabled = true)
@Configuration
class MethodSecurityConfig {
    
    @Bean
    fun permissionEvaluator(): PermissionEvaluator {
        return CustomPermissionEvaluator()
    }
}

@Service
class OrderService {
    
    @PreAuthorize("hasRole('USER') and #order.customerId == authentication.name")
    fun updateOrder(order: Order): Order {
        // Only order owner can update
    }
    
    @PostAuthorize("returnObject.customerId == authentication.name or hasRole('ADMIN')")
    fun getOrder(id: UUID): Order {
        // Filter results based on permissions
    }
}
```

### Custom Authentication Provider
```kotlin
@Component
class JwtAuthenticationProvider(
    private val jwtTokenProvider: JwtTokenProvider,
    private val userDetailsService: UserDetailsService
) : AuthenticationProvider {
    
    override fun authenticate(authentication: Authentication): Authentication {
        val token = authentication.credentials as String
        
        if (!jwtTokenProvider.validateToken(token)) {
            throw BadCredentialsException("Invalid JWT token")
        }
        
        val username = jwtTokenProvider.getUsernameFromToken(token)
        val userDetails = userDetailsService.loadUserByUsername(username)
        
        return UsernamePasswordAuthenticationToken(
            userDetails, token, userDetails.authorities
        )
    }
    
    override fun supports(authentication: Class<*>): Boolean {
        return JwtAuthenticationToken::class.java.isAssignableFrom(authentication)
    }
}
```

## Performance Optimization

### Connection Pooling
```yaml
spring:
  datasource:
    hikari:
      maximum-pool-size: 20
      minimum-idle: 5
      idle-timeout: 300000
      max-lifetime: 1200000
      connection-timeout: 20000
      validation-timeout: 5000
      leak-detection-threshold: 60000
```

### Caching Configuration
```kotlin
@EnableCaching
@Configuration
class CacheConfig {
    
    @Bean
    fun cacheManager(): CacheManager {
        return RedisCacheManager.builder(jedisConnectionFactory())
            .cacheDefaults(cacheConfiguration())
            .build()
    }
    
    private fun cacheConfiguration(): RedisCacheConfiguration {
        return RedisCacheConfiguration.defaultCacheConfig()
            .entryTtl(Duration.ofHours(1))
            .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(StringRedisSerializer()))
            .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(GenericJackson2JsonRedisSerializer()))
    }
}

@Service
class ProductService {
    
    @Cacheable("products")
    fun getProduct(id: UUID): Product {
        return productRepository.findById(id)
            .orElseThrow { ProductNotFoundException("Product not found: $id") }
    }
    
    @CacheEvict("products", key = "#product.id")
    fun updateProduct(product: Product): Product {
        return productRepository.save(product)
    }
}
```

## Monitoring and Observability

### Custom Actuator Endpoints
```kotlin
@Component
@Endpoint(id = "business-metrics")
class BusinessMetricsEndpoint(
    private val orderService: OrderService
) {
    
    @ReadOperation
    fun businessMetrics(): Map<String, Any> {
        return mapOf(
            "totalOrders" to orderService.getTotalOrderCount(),
            "todayRevenue" to orderService.getTodayRevenue(),
            "averageOrderValue" to orderService.getAverageOrderValue()
        )
    }
}
```

### Distributed Tracing
```kotlin
@NewSpan("product-creation")
@Service
class ProductService {
    
    fun createProduct(
        @SpanTag("product.category") category: String,
        request: CreateProductRequest
    ): Product {
        val span = tracer.nextSpan().name("validate-product").start()
        try {
            // Business logic with automatic span creation
            return productRepository.save(product)
        } finally {
            span.end()
        }
    }
}
```

This comprehensive guide covers the essential Spring Boot practices implemented in our microservices architecture, ensuring maintainable, testable, and production-ready applications.