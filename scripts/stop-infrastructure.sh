#!/bin/bash

# Stop infrastructure services
echo "🛑 Stopping Retail OMS infrastructure..."

docker-compose down

echo "✅ Infrastructure stopped!"