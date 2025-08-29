# Monitoring and Observability Guide

## Overview

This guide covers the comprehensive monitoring and observability strategy implemented in the Retail OMS system, including metrics, logging, tracing, and alerting.

## The Three Pillars of Observability

### 1. Metrics (Prometheus + Grafana)

#### Application Metrics
```kotlin
// Custom business metrics
@Component
class OrderMetrics(private val meterRegistry: MeterRegistry) {
    
    private val orderCounter = Counter.builder("orders_total")
        .description("Total number of orders created")
        .tag("service", "order-service")
        .register(meterRegistry)
    
    private val orderValue = Timer.builder("order_processing_duration")
        .description("Order processing time")
        .register(meterRegistry)
    
    fun incrementOrderCount(status: String) {
        orderCounter.increment(Tags.of("status", status))
    }
    
    fun recordOrderProcessingTime(duration: Duration) {
        orderValue.record(duration)
    }
}
```

#### JVM and System Metrics
```yaml
# Actuator configuration
management:
  endpoints:
    web:
      exposure:
        include: health,info,metrics,prometheus
  metrics:
    distribution:
      percentiles-histogram:
        http.server.requests: true
      percentiles:
        http.server.requests: 0.50, 0.95, 0.99
    export:
      prometheus:
        enabled: true
    tags:
      application: ${spring.application.name}
      environment: ${spring.profiles.active}
```

#### Database Metrics
```kotlin
@Component
class DatabaseMetrics {
    
    @EventListener
    @Async
    fun handleDatabaseEvent(event: DatabaseMetricsEvent) {
        when (event.type) {
            "SLOW_QUERY" -> recordSlowQuery(event.query, event.duration)
            "CONNECTION_POOL" -> recordConnectionPoolUsage(event.activeConnections, event.totalConnections)
        }
    }
}
```

### 2. Distributed Tracing (Jaeger + OpenTelemetry)

#### Automatic Instrumentation
```yaml
# OpenTelemetry configuration
otel:
  service:
    name: ${spring.application.name}
  exporter:
    jaeger:
      endpoint: http://jaeger:14268/api/traces
  resource:
    attributes:
      service.name: ${spring.application.name}
      service.version: "1.0.0"
```

#### Custom Span Creation
```kotlin
@Service
class OrderService(private val tracer: Tracer) {
    
    @NewSpan("order-processing")
    fun processOrder(@SpanTag("order.id") orderId: UUID): Order {
        val span = tracer.nextSpan()
            .name("validate-order-items")
            .tag("order.id", orderId.toString())
            .start()
        
        return span.use { activeSpan ->
            try {
                // Business logic
                val order = validateAndProcessOrder(orderId)
                activeSpan.tag("order.status", order.status.name)
                order
            } catch (e: Exception) {
                activeSpan.tag("error", true)
                activeSpan.tag("error.message", e.message ?: "Unknown error")
                throw e
            }
        }
    }
}
```

#### Cross-Service Correlation
```kotlin
// HTTP header propagation
@Component
class TraceContextInterceptor : HandlerInterceptor {
    
    override fun preHandle(
        request: HttpServletRequest,
        response: HttpServletResponse,
        handler: Any
    ): Boolean {
        val traceId = request.getHeader("X-Trace-Id") ?: UUID.randomUUID().toString()
        val spanId = request.getHeader("X-Span-Id") ?: UUID.randomUUID().toString()
        
        MDC.put("traceId", traceId)
        MDC.put("spanId", spanId)
        
        response.setHeader("X-Trace-Id", traceId)
        return true
    }
}
```

### 3. Structured Logging

#### Logback Configuration
```xml
<!-- logback-spring.xml -->
<configuration>
    <springProfile name="!local">
        <appender name="STDOUT" class="ch.qos.logback.core.ConsoleAppender">
            <encoder class="net.logstash.logback.encoder.LoggingEventCompositeJsonEncoder">
                <providers>
                    <timestamp/>
                    <logLevel/>
                    <loggerName/>
                    <message/>
                    <mdc/>
                    <arguments/>
                    <stackTrace/>
                </providers>
            </encoder>
        </appender>
    </springProfile>
    
    <root level="INFO">
        <appender-ref ref="STDOUT"/>
    </root>
</configuration>
```

#### Structured Logging in Application
```kotlin
@Service
class OrderService {
    
    private val logger = LoggerFactory.getLogger(OrderService::class.java)
    
    fun createOrder(request: CreateOrderRequest): Order {
        logger.info("Creating order") {
            mapOf(
                "customerId" to request.customerId,
                "itemCount" to request.items.size,
                "totalAmount" to request.getTotalAmount()
            )
        }
        
        return try {
            val order = processOrder(request)
            logger.info("Order created successfully") {
                mapOf(
                    "orderId" to order.id,
                    "status" to order.status,
                    "processingTime" to measureTime { /* processing logic */ }
                )
            }
            order
        } catch (e: Exception) {
            logger.error("Order creation failed") {
                mapOf(
                    "customerId" to request.customerId,
                    "error" to e.message,
                    "stackTrace" to e.stackTrace.take(5)
                )
            }
            throw e
        }
    }
}
```

## Monitoring Infrastructure

### Prometheus Configuration
```yaml
# prometheus.yml
global:
  scrape_interval: 15s
  evaluation_interval: 15s

rule_files:
  - "alerts/*.yml"

scrape_configs:
  - job_name: 'spring-boot-services'
    metrics_path: '/actuator/prometheus'
    static_configs:
      - targets:
        - 'product-catalog:8093'
        - 'order-service:8094'
        - 'payment-service:8095'
        - 'user-service:8096'
        - 'notification-service:8097'
        - 'api-gateway:8080'
    relabel_configs:
      - source_labels: [__address__]
        target_label: instance
      - source_labels: [__address__]
        regex: '([^:]+):\d+'
        target_label: service
        replacement: '${1}'
```

### Alert Rules
```yaml
# alerts/application-alerts.yml
groups:
  - name: application.alerts
    rules:
      - alert: HighErrorRate
        expr: rate(http_requests_total{status=~"5.."}[5m]) / rate(http_requests_total[5m]) > 0.05
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "High error rate detected"
          description: "Error rate is {{ $value | humanizePercentage }}"
          
      - alert: HighResponseTime
        expr: histogram_quantile(0.95, rate(http_request_duration_seconds_bucket[5m])) > 1
        for: 5m
        labels:
          severity: warning
        annotations:
          summary: "High response time"
          description: "95th percentile response time is {{ $value }}s"
          
      - alert: ServiceDown
        expr: up == 0
        for: 30s
        labels:
          severity: critical
        annotations:
          summary: "Service {{ $labels.job }} is down"
          description: "Service has been down for more than 30 seconds"
```

### Grafana Dashboards

#### Application Overview Dashboard
```json
{
  "dashboard": {
    "title": "Retail OMS - Application Overview",
    "panels": [
      {
        "title": "Request Rate",
        "type": "graph",
        "targets": [
          {
            "expr": "rate(http_requests_total[5m])",
            "legendFormat": "{{service}} - {{method}} {{uri}}"
          }
        ]
      },
      {
        "title": "Response Time",
        "type": "graph",
        "targets": [
          {
            "expr": "histogram_quantile(0.95, rate(http_request_duration_seconds_bucket[5m]))",
            "legendFormat": "95th percentile"
          }
        ]
      },
      {
        "title": "Error Rate",
        "type": "stat",
        "targets": [
          {
            "expr": "rate(http_requests_total{status=~\"5..\"}[5m]) / rate(http_requests_total[5m])",
            "legendFormat": "Error Rate"
          }
        ]
      }
    ]
  }
}
```

#### Business Metrics Dashboard
```json
{
  "dashboard": {
    "title": "Business Metrics",
    "panels": [
      {
        "title": "Orders per Hour",
        "type": "graph",
        "targets": [
          {
            "expr": "rate(orders_total[1h])",
            "legendFormat": "Orders/hour"
          }
        ]
      },
      {
        "title": "Revenue",
        "type": "stat",
        "targets": [
          {
            "expr": "sum(order_value_total)",
            "legendFormat": "Total Revenue"
          }
        ]
      },
      {
        "title": "Active Users",
        "type": "graph",
        "targets": [
          {
            "expr": "user_sessions_active",
            "legendFormat": "Active Sessions"
          }
        ]
      }
    ]
  }
}
```

## Health Checks and Readiness Probes

### Custom Health Indicators
```kotlin
@Component
class DatabaseHealthIndicator(
    private val dataSource: DataSource
) : HealthIndicator {
    
    override fun health(): Health {
        return try {
            dataSource.connection.use { connection ->
                val isValid = connection.isValid(5)
                if (isValid) {
                    Health.up()
                        .withDetail("database", "PostgreSQL")
                        .withDetail("status", "Connected")
                        .build()
                } else {
                    Health.down()
                        .withDetail("database", "PostgreSQL")
                        .withDetail("error", "Connection timeout")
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

@Component
class KafkaHealthIndicator(
    private val kafkaTemplate: KafkaTemplate<String, Any>
) : HealthIndicator {
    
    override fun health(): Health {
        return try {
            val metadata = kafkaTemplate.execute<Any> { producer ->
                producer.partitionsFor("health-check-topic")
            }
            
            Health.up()
                .withDetail("kafka", "Available")
                .withDetail("brokers", metadata?.size ?: 0)
                .build()
        } catch (e: Exception) {
            Health.down(e)
                .withDetail("kafka", "Unavailable")
                .build()
        }
    }
}
```

### Kubernetes Health Checks
```yaml
# Deployment with health checks
apiVersion: apps/v1
kind: Deployment
spec:
  template:
    spec:
      containers:
        - name: order-service
          livenessProbe:
            httpGet:
              path: /actuator/health/liveness
              port: 8094
            initialDelaySeconds: 60
            periodSeconds: 30
            timeoutSeconds: 5
            failureThreshold: 3
          readinessProbe:
            httpGet:
              path: /actuator/health/readiness
              port: 8094
            initialDelaySeconds: 30
            periodSeconds: 10
            timeoutSeconds: 3
            failureThreshold: 3
```

## Performance Monitoring

### Database Performance
```kotlin
@Component
class DatabasePerformanceMonitor {
    
    @EventListener
    fun onSlowQuery(event: SlowQueryEvent) {
        if (event.executionTime > Duration.ofSeconds(5)) {
            logger.warn("Slow query detected") {
                mapOf(
                    "query" to event.sql,
                    "executionTime" to event.executionTime,
                    "parameters" to event.parameters
                )
            }
            
            // Record metric
            slowQueryCounter.increment(
                Tags.of(
                    "query_type", event.queryType,
                    "table", event.primaryTable
                )
            )
        }
    }
}
```

### Memory and GC Monitoring
```kotlin
@Component
class JvmMetrics(meterRegistry: MeterRegistry) {
    
    init {
        // JVM memory metrics
        JvmMemoryMetrics().bindTo(meterRegistry)
        JvmGcMetrics().bindTo(meterRegistry)
        JvmThreadMetrics().bindTo(meterRegistry)
        
        // Custom GC metrics
        Gauge.builder("jvm.gc.overhead")
            .description("GC overhead percentage")
            .register(meterRegistry) { calculateGcOverhead() }
    }
    
    private fun calculateGcOverhead(): Double {
        val gcBeans = ManagementFactory.getGarbageCollectorMXBeans()
        val totalGcTime = gcBeans.sumOf { it.collectionTime }
        val uptime = ManagementFactory.getRuntimeMXBean().uptime
        return (totalGcTime.toDouble() / uptime) * 100
    }
}
```

## Alerting Strategy

### Alert Severity Levels
```yaml
# Critical alerts (immediate action required)
- alert: ServiceDown
  severity: critical
  
- alert: DatabaseDown
  severity: critical
  
- alert: HighErrorRate
  expr: error_rate > 10%
  severity: critical

# Warning alerts (action required within hours)
- alert: HighResponseTime
  severity: warning
  
- alert: HighMemoryUsage
  expr: memory_usage > 85%
  severity: warning

# Info alerts (monitoring and trending)
- alert: UnusualTrafficPattern
  severity: info
```

### Alert Routing
```yaml
# alertmanager.yml
route:
  group_by: ['alertname', 'service']
  group_wait: 30s
  group_interval: 5m
  repeat_interval: 12h
  receiver: 'default'
  routes:
    - match:
        severity: critical
      receiver: 'critical-alerts'
    - match:
        severity: warning
      receiver: 'warning-alerts'

receivers:
  - name: 'critical-alerts'
    slack_configs:
      - api_url: 'YOUR_SLACK_WEBHOOK_URL'
        channel: '#critical-alerts'
        title: 'CRITICAL: {{ .GroupLabels.alertname }}'
        
  - name: 'warning-alerts'
    email_configs:
      - to: 'team@company.com'
        subject: 'Warning: {{ .GroupLabels.alertname }}'
```

## Observability Best Practices

### 1. Golden Signals Monitoring
- **Latency**: Response time distribution
- **Traffic**: Request rate per service
- **Errors**: Error rate and error types  
- **Saturation**: Resource utilization

### 2. SLI/SLO Definition
```kotlin
// Service Level Indicators
data class ServiceLevelIndicators(
    val availability: Double,      // 99.9%
    val responseTime: Duration,    // < 200ms for 95th percentile
    val errorRate: Double,         // < 0.1%
    val throughput: Double         // > 1000 req/sec
)

// SLO monitoring
@Component
class SloMonitor {
    
    @Scheduled(fixedRate = 60000) // Every minute
    fun checkSlos() {
        val currentSlis = calculateCurrentSlis()
        val sloStatus = evaluateSlos(currentSlis)
        
        if (!sloStatus.isHealthy) {
            alertManager.sendAlert(SloViolationAlert(sloStatus))
        }
    }
}
```

### 3. Correlation and Context
```kotlin
// Request correlation
@Component
class RequestCorrelationFilter : Filter {
    
    override fun doFilter(request: ServletRequest, response: ServletResponse, chain: FilterChain) {
        val httpRequest = request as HttpServletRequest
        val correlationId = httpRequest.getHeader("X-Correlation-ID") 
            ?: UUID.randomUUID().toString()
        
        MDC.put("correlationId", correlationId)
        MDC.put("userId", getCurrentUserId(httpRequest))
        MDC.put("sessionId", httpRequest.session.id)
        
        try {
            chain.doFilter(request, response)
        } finally {
            MDC.clear()
        }
    }
}
```

This comprehensive monitoring strategy ensures full observability across the microservices architecture, enabling proactive issue detection, performance optimization, and reliable operations.