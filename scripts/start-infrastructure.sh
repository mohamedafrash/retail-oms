#!/bin/bash

# Start infrastructure services for local development
echo "🚀 Starting Retail OMS infrastructure..."

# Start all infrastructure services
docker-compose up -d product-catalog-db user-service-db order-service-db payment-service-db redis zookeeper kafka kafka-ui pgadmin

echo "⏳ Waiting for services to be ready..."

# Wait for PostgreSQL databases to be ready
echo "📊 Waiting for databases..."
until docker exec product-catalog-db pg_isready -U product_user -d product_catalog; do
  sleep 2
done

until docker exec user-service-db pg_isready -U user_user -d user_service; do
  sleep 2
done

until docker exec order-service-db pg_isready -U order_user -d order_service; do
  sleep 2
done

until docker exec payment-service-db pg_isready -U payment_user -d payment_service; do
  sleep 2
done

echo "📨 Waiting for Kafka..."
until docker exec kafka kafka-topics --bootstrap-server localhost:9092 --list > /dev/null 2>&1; do
  sleep 2
done

echo "✅ All infrastructure services are ready!"
echo ""
echo "📋 Service URLs:"
echo "   Kafka UI: http://localhost:8080"
echo "   pgAdmin: http://localhost:5050 (admin@retail-oms.com / admin123)"
echo "   Redis: localhost:6379"
echo ""
echo "📊 Database Connections:"
echo "   Product Catalog: localhost:5432 (product_user/product_pass/product_catalog)"
echo "   User Service: localhost:5433 (user_user/user_pass/user_service)"
echo "   Order Service: localhost:5434 (order_user/order_pass/order_service)"
echo "   Payment Service: localhost:5435 (payment_user/payment_pass/payment_service)"