# Architecture Documentation

## System Architecture Overview

The Retail Order Management System follows a **microservices architecture** with **domain-driven design** principles. This architecture enables scalability, maintainability, and technology diversity while maintaining clear business boundaries.

## Core Architectural Principles

### 1. Domain-Driven Design (DDD)

Each microservice represents a distinct **bounded context** with clear business responsibilities:

- **Product Catalog Context**: Product information, inventory management, catalog browsing
- **Order Management Context**: Order lifecycle, order processing, order history
- **Payment Context**: Payment processing, refunds, financial transactions
- **User Management Context**: User authentication, profile management, authorization
- **Notification Context**: Multi-channel communication, message templating

### 2. Service Boundaries

```
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│   API Gateway   │    │  Notification   │    │  User Service   │
│     (8080)      │    │   Service       │    │     (8096)      │
└─────────────────┘    │    (8097)       │    └─────────────────┘
         │              └─────────────────┘             │
         │                       │                      │
    ┌────▼────┐              ┌───▼───┐              ┌───▼───┐
    │ Product │              │ Order │              │Payment│
    │Catalog  │◄────────────►│Service│◄────────────►│Service│
    │ (8093)  │              │(8094) │              │(8095) │
    └─────────┘              └───────┘              └───────┘
```

### 3. Communication Patterns

#### Synchronous Communication (HTTP/REST)
- **API Gateway** → **Services**: Request routing and aggregation
- **Client** → **API Gateway**: All external requests
- **Service** → **Service**: When immediate consistency is required

#### Asynchronous Communication (Events)
- **Order Creation** → **Inventory Reservation**: Stock management
- **Payment Completion** → **Order Confirmation**: Payment verification
- **Order Status Changes** → **Notifications**: Customer updates

## Data Architecture

### Database per Service Pattern

Each service maintains its own database to ensure loose coupling:

```
Product Catalog Service → PostgreSQL (product_catalog_db)
Order Service          → PostgreSQL (order_service_db)
Payment Service        → PostgreSQL (payment_service_db)
User Service          → PostgreSQL (user_service_db)
Notification Service  → PostgreSQL (notification_service_db)
```

### Event Store
- **Apache Kafka** serves as the event store for domain events
- **Event Sourcing** for audit trails and replay capabilities
- **Topic per Aggregate** for clear event boundaries

## Security Architecture

### Multi-Layer Security

```
┌─────────────────────────────────────────────────────────────┐
│                    API Gateway                              │
│  ┌───────────────┐ ┌──────────────┐ ┌─────────────────┐    │
│  │ Rate Limiting │ │     CORS     │ │  JWT Validation │    │
│  └───────────────┘ └──────────────┘ └─────────────────┘    │
└─────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────┐
│                 Microservices                               │
│  ┌───────────────┐ ┌──────────────┐ ┌─────────────────┐    │
│  │Method Security│ │  Role-Based  │ │  Data Encryption│    │
│  │  (@PreAuth)   │ │    Access    │ │     (AES)       │    │
│  └───────────────┘ └──────────────┘ └─────────────────┘    │
└─────────────────────────────────────────────────────────────┘
```

### Authentication Flow

```mermaid
sequenceDiagram
    participant Client
    participant Gateway as API Gateway
    participant Auth as User Service
    participant Service as Any Service
    
    Client->>Gateway: Request with JWT
    Gateway->>Gateway: Validate JWT
    Gateway->>Service: Forward Request + User Context
    Service->>Service: Check Permissions
    Service->>Client: Response
```

## Resilience Patterns

### Circuit Breaker Pattern
- **Resilience4j** implementation across all service calls
- **Fallback mechanisms** for graceful degradation
- **Health indicators** for monitoring circuit state

### Retry and Timeout
- **Exponential backoff** for transient failures
- **Configurable timeouts** per operation type
- **Dead letter queues** for failed event processing

### Bulkhead Pattern
- **Separate thread pools** for different operations
- **Resource isolation** to prevent cascading failures
- **Connection pooling** with circuit breakers

## Event-Driven Architecture

### Event Types

```kotlin
// Domain Events
sealed class DomainEvent {
    data class OrderCreatedEvent(val orderId: UUID, val customerId: UUID) : DomainEvent()
    data class PaymentCompletedEvent(val paymentId: UUID, val orderId: UUID) : DomainEvent()
    data class ProductStockReservedEvent(val productId: UUID, val quantity: Int) : DomainEvent()
}
```

### Event Flow

```
Order Created → Stock Reservation → Payment Processing → Order Confirmation → Notifications
     ↓                ↓                      ↓                   ↓              ↓
   Kafka          Kafka Topic          Kafka Topic         Kafka Topic   Notification
   Topic         (inventory)           (payments)          (orders)      Channels
```

### Event Sourcing Benefits
- **Complete Audit Trail**: Every business state change is recorded
- **Replay Capability**: Reconstruct system state at any point in time
- **Temporal Queries**: Query system state as it was at specific times
- **Debugging Support**: Trace exact sequence of events leading to issues

## Observability Architecture

### Three Pillars of Observability

#### 1. Metrics (Prometheus)
```
Application Metrics:
- HTTP request duration and count
- Database connection pool usage
- Business metrics (orders/minute, revenue)
- JVM metrics (memory, GC, threads)

Infrastructure Metrics:
- CPU and memory usage
- Disk I/O and network traffic
- Kubernetes pod metrics
```

#### 2. Distributed Tracing (Jaeger)
```
Request Flow Tracing:
API Gateway → Product Service → Database
     │
     └→ Order Service → Kafka → Payment Service
```

#### 3. Logging (Structured)
```json
{
  "timestamp": "2024-01-15T10:30:00Z",
  "level": "INFO",
  "service": "order-service",
  "traceId": "abc123",
  "spanId": "def456",
  "message": "Order created successfully",
  "orderId": "order-123",
  "customerId": "user-456"
}
```

## Scalability Architecture

### Horizontal Scaling
- **Kubernetes HPA**: Auto-scaling based on CPU/memory metrics
- **Load Balancing**: Traffic distribution across service instances
- **Database Sharding**: Horizontal partitioning for high-volume data

### Vertical Scaling
- **Resource Limits**: Kubernetes resource requests and limits
- **JVM Tuning**: Garbage collection and memory optimization
- **Connection Pooling**: Optimal database connection management

### Caching Strategy
```
                    ┌─────────────────┐
                    │   Application   │
                    │     Cache       │
                    │    (Redis)      │
                    └─────────────────┘
                             │
                             ▼
    ┌─────────────────┐┌─────────────────┐┌─────────────────┐
    │  Query Cache    ││  Session Cache  ││  Distributed    │
    │                 ││                 ││     Cache       │
    └─────────────────┘└─────────────────┘└─────────────────┘
```

## Deployment Architecture

### Container Orchestration
```yaml
# Kubernetes Deployment Strategy
apiVersion: apps/v1
kind: Deployment
metadata:
  name: product-catalog
spec:
  replicas: 3
  strategy:
    type: RollingUpdate
    rollingUpdate:
      maxUnavailable: 1
      maxSurge: 1
```

### Service Mesh (Future Enhancement)
- **Istio** for advanced traffic management
- **mTLS** for service-to-service communication
- **Traffic splitting** for canary deployments
- **Policy enforcement** at the mesh level

## Quality Attributes

### Performance
- **Target Response Time**: < 200ms for 95th percentile
- **Throughput**: 1000+ requests/second per service
- **Scalability**: Linear scaling with resource addition

### Reliability
- **Availability**: 99.9% uptime
- **Mean Time to Recovery**: < 5 minutes
- **Data Consistency**: Eventual consistency with compensation patterns

### Security
- **Authentication**: JWT with refresh tokens
- **Authorization**: Role-based access control (RBAC)
- **Data Protection**: Encryption at rest and in transit
- **Audit Logging**: Complete audit trail for all operations

### Maintainability
- **Test Coverage**: > 80% code coverage
- **Documentation**: Comprehensive API and architecture docs
- **Monitoring**: Proactive alerts for all critical operations
- **Deployment**: Zero-downtime deployments with automated rollback

## Technology Stack Rationale

### Language Choice: Kotlin
- **Java Interoperability**: Seamless integration with Spring ecosystem
- **Null Safety**: Compile-time null pointer exception prevention
- **Conciseness**: Less boilerplate code than Java
- **Functional Programming**: Support for functional programming paradigms

### Framework Choice: Spring Boot
- **Ecosystem Maturity**: Comprehensive ecosystem with production-ready features
- **Auto-configuration**: Minimal configuration for maximum productivity
- **Production Features**: Built-in metrics, health checks, and management endpoints
- **Testing Support**: Excellent testing framework integration

### Database Choice: PostgreSQL
- **ACID Compliance**: Strong consistency guarantees
- **JSON Support**: Flexible schema for evolving requirements
- **Performance**: Excellent performance for complex queries
- **Extensions**: Rich ecosystem of extensions (PostGIS, pg_stat_statements)

### Message Broker: Apache Kafka
- **High Throughput**: Handle millions of messages per second
- **Durability**: Persistent message storage with replication
- **Scalability**: Horizontal scaling with partitioning
- **Event Sourcing**: Natural fit for event sourcing patterns

This architecture provides a solid foundation for a scalable, maintainable, and observable microservices system while maintaining clear business boundaries and enabling independent service evolution.