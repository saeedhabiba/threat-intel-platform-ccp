#!/bin/bash
# ─────────────────────────────────────────────────────────────
# Threat Intelligence Platform - Start All Services
# COMP-370 CCP
# ─────────────────────────────────────────────────────────────

set -e

echo "═══════════════════════════════════════════════════════"
echo "  ThreatIntel Platform - Starting All Services"
echo "═══════════════════════════════════════════════════════"

# Step 1: Start infrastructure
echo ""
echo "[1/3] Starting Docker infrastructure (Kafka + MySQL)..."
docker-compose up -d

echo "Waiting for Kafka to be ready (10s)..."
sleep 10

# Step 2: Build all services
echo ""
echo "[2/3] Building all microservices..."
for svc in database-service ranking-service processing-service kafka-producer-service extraction-service ingestion-service; do
    echo "  → Building $svc..."
    cd $svc && mvn clean package -DskipTests -q && cd ..
done

# Step 3: Start services in order (background)
echo ""
echo "[3/3] Starting microservices..."

start_service() {
    local name=$1
    local dir=$2
    echo "  → Starting $name on port $3..."
    cd $dir
    nohup mvn spring-boot:run > ../logs/${name}.log 2>&1 &
    echo $! > ../logs/${name}.pid
    cd ..
    sleep 3
}

mkdir -p logs

start_service "database-service"      database-service      8086
start_service "ranking-service"       ranking-service       8085
start_service "processing-service"    processing-service    8084
start_service "kafka-producer-service" kafka-producer-service 8083
start_service "extraction-service"    extraction-service    8082
start_service "ingestion-service"     ingestion-service     8081

echo ""
echo "═══════════════════════════════════════════════════════"
echo "  All services started!"
echo ""
echo "  Service URLs:"
echo "  • Ingestion:   http://localhost:8081/api/ingest/health"
echo "  • Extraction:  http://localhost:8082/api/extract/health"
echo "  • Producer:    http://localhost:8083/api/produce/health"
echo "  • Ranking:     http://localhost:8085/api/rank/health"
echo "  • Database:    http://localhost:8086/api/iocs/health"
echo ""
echo "  Frontend: open frontend/index.html in your browser"
echo ""
echo "  Trigger ingestion:"
echo "  curl -X POST http://localhost:8081/api/ingest/start"
echo "═══════════════════════════════════════════════════════"
