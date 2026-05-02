#!/bin/bash
# Stop all microservices

echo "Stopping all ThreatIntel services..."

for svc in ingestion-service extraction-service kafka-producer-service processing-service ranking-service database-service; do
    if [ -f logs/${svc}.pid ]; then
        PID=$(cat logs/${svc}.pid)
        kill $PID 2>/dev/null && echo "  Stopped $svc (PID $PID)" || echo "  $svc already stopped"
        rm -f logs/${svc}.pid
    fi
done

echo "Stopping Docker infrastructure..."
docker-compose down

echo "All services stopped."
