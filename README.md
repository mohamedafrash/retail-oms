# Retail Order Management System - Microservices Architecture

A production-ready e-commerce order management system built with Spring Boot and Kotlin, demonstrating enterprise microservices patterns including event-driven architecture, domain-driven design, distributed tracing, and comprehensive security.

## System Overview

This project implements a complete microservices ecosystem with 6 core services, each handling distinct business capabilities. The architecture follows domain-driven design principles with clear service boundaries and event-driven communication.

**Core Services:**
- API Gateway (8080) - Request routing, authentication, rate limiting
- Product Catalog (8093) - Product management and inventory
- Order Service (8094) - Order processing and lifecycle management
- Payment Service (8095) - Payment processing and refunds  
- User Service (8096) - User management and authentication
- Notification Service (8097) - Multi-channel notifications

**Infrastructure:**
- PostgreSQL databases (one per service)
- Apache Kafka for event streaming
- Redis for caching and sessions
- Prometheus + Grafana for monitoring
- Jaeger for distributed tracing

## Quick Start

### Prerequisites
- Java 21 (Temurin recommended)
- Docker and Docker Compose
- Gradle 8.5+ (wrapper included)

### Development Setup

1. **Clone and setup**
   ```bash
   git clone <repository-url>
   cd retail-oms
   ```

2. **Start infrastructure**
   ```bash
   docker-compose up -d
   ```

3. **Build and run services**
   ```bash
   # Build all services
   ./gradlew build

   # Start each service in separate terminals
   ./gradlew :services:product-catalog:bootRun --args='--server.port=8093'
   ./gradlew :services:order-service:bootRun --args='--server.port=8094'
   ./gradlew :services:payment-service:bootRun --args='--server.port=8095'
   ./gradlew :services:user-service:bootRun --args='--server.port=8096'
   ./gradlew :services:notification-service:bootRun --args='--server.port=8097'
   ./gradlew :infrastructure:api-gateway:bootRun --args='--server.port=8080'
   ```

4. **Verify setup**
   ```bash
   curl http://localhost:8080/actuator/health
   curl http://localhost:8093/api/v1/products
   ```

## API Reference

### Authentication
```http
POST /auth/register    # Create new user account
POST /auth/login       # User login
POST /auth/refresh     # Refresh JWT token
GET  /auth/profile     # Get user profile
```

### Products
```http
GET    /api/v1/products           # List products
GET    /api/v1/products/{id}      # Get product details
POST   /api/v1/products           # Create product (Admin)
PUT    /api/v1/products/{id}      # Update product (Admin)
DELETE /api/v1/products/{id}      # Delete product (Admin)
```

### Orders
```http
POST /api/v1/orders               # Create order
GET  /api/v1/orders               # List user orders
GET  /api/v1/orders/{id}          # Get order details
PUT  /api/v1/orders/{id}/cancel   # Cancel order
PUT  /api/v1/orders/{id}/ship     # Ship order (Admin)
```

### Payments
```http
POST /api/v1/payments             # Process payment
GET  /api/v1/payments/{id}        # Get payment details
POST /api/v1/payments/{id}/refund # Process refund (Admin)
```

## Architecture Implementation

### Domain-Driven Design
Each service implements rich domain models with encapsulated business logic:

```kotlin
@Entity
class Order(
    val customerId: UUID,
    val items: MutableList<OrderItem>,
    var shippingAddress: Address
) {
    fun addItem(productId: UUID, quantity: Int, price: BigDecimal) {
        require(status == OrderStatus.PENDING) { "Cannot modify confirmed order" }
        items.add(OrderItem(productId, quantity, price))
    }
    
    fun confirm(): OrderConfirmedEvent {
        require(status == OrderStatus.PENDING) { "Order already confirmed" }
        status = OrderStatus.CONFIRMED
        return OrderConfirmedEvent(id!!, customerId, getTotalAmount())
    }
}
```

### Event-Driven Communication
Services communicate through domain events published to Kafka:

```kotlin
@Service
class OrderService(private val eventPublisher: OrderEventPublisher) {
    
    fun createOrder(request: CreateOrderRequest): Order {
        val order = Order(request.customerId, request.items, request.address)
        val savedOrder = orderRepository.save(order)
        
        eventPublisher.publishOrderCreated(
            OrderCreatedEvent(savedOrder.id!!, savedOrder.customerId, savedOrder.items)
        )
        return savedOrder
    }
}
```

### Security Implementation
JWT-based authentication with role-based access control:

```kotlin
@RestController
@PreAuthorize("hasRole('CUSTOMER')")
class OrderController {
    
    @PostMapping("/api/v1/orders")
    @PreAuthorize("hasPermission(#request, 'CREATE_ORDER')")
    fun createOrder(@RequestBody request: CreateOrderRequest): ResponseEntity<Order> {
        // Implementation
    }
}
```

## Monitoring and Observability

The system includes comprehensive monitoring:

- **Metrics**: Prometheus collects application and business metrics
- **Tracing**: Jaeger provides distributed request tracing
- **Logging**: Structured JSON logging with correlation IDs
- **Dashboards**: Grafana visualizations and alerting

Access points:
- Prometheus: http://localhost:9090
- Grafana: http://localhost:3001 (admin/admin)
- Jaeger: http://localhost:16686

## Testing Strategy

The project follows the testing pyramid with comprehensive coverage:

- **Unit Tests** (80%): Fast, isolated component testing
- **Integration Tests** (15%): Service interaction testing  
- **End-to-End Tests** (5%): Full workflow testing

```bash
./gradlew test                    # Unit tests
./gradlew integrationTest         # Integration tests
./gradlew contractTest           # Contract tests
```

## Deployment

### Docker Containerization
Each service includes optimized Dockerfiles for production deployment.

### Kubernetes
Complete K8s manifests with:
- Namespace isolation
- ConfigMaps and Secrets
- Horizontal Pod Autoscaling
- Health checks and readiness probes
- Service discovery

```bash
kubectl apply -f k8s/namespace.yaml
kubectl apply -f k8s/infrastructure/
kubectl apply -f k8s/services/
```

### CI/CD Pipeline
GitHub Actions pipeline includes:
- Multi-stage builds with parallel execution
- Automated testing at multiple levels
- Security scanning (Trivy, CodeQL, OWASP)
- Progressive deployment with health checks

## Technology Stack

**Backend**: Kotlin, Spring Boot, Spring Security, Spring Data JPA  
**Databases**: PostgreSQL (per service), Redis  
**Messaging**: Apache Kafka  
**Monitoring**: Prometheus, Grafana, Jaeger, OpenTelemetry  
**Containerization**: Docker, Kubernetes  
**Build**: Gradle with Kotlin DSL  
**Testing**: JUnit 5, TestContainers, MockK  

## Performance Characteristics

- **Response Time**: < 200ms for 95th percentile
- **Throughput**: 1000+ requests/second per service  
- **Availability**: 99.9% uptime target
- **Scalability**: Horizontal scaling via Kubernetes HPA

## Security Features

- JWT-based stateless authentication
- Role-based access control (RBAC)
- Method-level security annotations
- Password encryption with BCrypt
- Comprehensive security scanning in CI/CD
- Secrets management with Kubernetes

## Project Structure

```
retail-oms/
├── shared/
│   ├── common/              # Shared utilities and security
│   └── events/              # Domain events and messaging
├── services/
│   ├── product-catalog/     # Product management
│   ├── order-service/       # Order processing
│   ├── payment-service/     # Payment handling
│   ├── user-service/        # User management
│   └── notification-service/# Notifications
├── infrastructure/
│   └── api-gateway/         # Spring Cloud Gateway
├── k8s/                     # Kubernetes manifests
├── monitoring/              # Prometheus/Grafana configs
└── docs/                    # Technical documentation
```

## Documentation

Technical documentation covering architecture patterns, implementation details, and operational procedures:

- [Microservices Architecture](docs/architecture/microservices.md)
- [Spring Boot Best Practices](docs/technology/spring-boot.md)  
- [Monitoring and Observability](docs/operations/monitoring.md)
- [API Documentation](docs/api/README.md)

## Development Workflow

1. Feature development using Git Flow
2. Test-driven development with comprehensive coverage
3. Code reviews via pull requests
4. Automated quality gates in CI/CD
5. Progressive deployment with monitoring

## Contributing

1. Fork the repository
2. Create feature branch (`git checkout -b feature/new-feature`)
3. Commit changes (`git commit -m 'Add new feature'`)
4. Push branch (`git push origin feature/new-feature`)
5. Open Pull Request

## License

This project is licensed under the MIT License - see [LICENSE](LICENSE) for details.

---

*A comprehensive microservices implementation demonstrating enterprise-grade patterns and practices for scalable e-commerce systems.*