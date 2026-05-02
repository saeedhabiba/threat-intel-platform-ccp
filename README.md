# 🛡️ Threat Intelligence Processing Platform

**COMP-370 – Software Construction and Development**  
**CCP: Development of Security System using Microservices**  
**Instructor: Dr. Malik Nabeel Ahmed Awan**

---

## 📌 Overview

A distributed microservices-based cybersecurity platform that:
- Ingests threat intelligence from AbuseIPDB & AlienVault (or mock APIs)
- Extracts Indicators of Compromise (IOCs): IP addresses & domain names
- Streams data through Apache Kafka (event-driven architecture)
- Ranks IOCs via an external/mock ranking API
- Stores enriched data in MySQL
- Exposes REST APIs for querying and analytics
- Provides a clean HTML/CSS/JS frontend dashboard

---

## 🏗️ Architecture

```
[AbuseIPDB / AlienVault APIs]
          │
          ▼
 ┌─────────────────────┐
 │  Ingestion Service  │  :8081
 └────────┬────────────┘
          │ REST
          ▼
 ┌─────────────────────┐
 │ Extraction Service  │  :8082
 └────────┬────────────┘
          │ REST
          ▼
 ┌────────────────────────────┐
 │  Kafka Producer Service    │  :8083  ──► Kafka Topic: ioc-raw
 └────────────────────────────┘
                                              │
                                              ▼
                                  ┌────────────────────────────┐
                                  │  Processing/Consumer Svc   │  :8084
                                  └────────────┬───────────────┘
                                               │ REST
                                               ▼
                                   ┌─────────────────────┐
                                   │   Ranking Service   │  :8085
                                   └──────────┬──────────┘
                                              │ REST
                                              ▼
                                   ┌─────────────────────┐
                                   │   Database Service  │  :8086
                                   └──────────┬──────────┘
                                              │
                                           MySQL
                                              │
                                   ┌──────────▼──────────┐
                                   │   Frontend (HTML)   │  browser
                                   └─────────────────────┘
```

---

## 🧩 Microservices

| Service | Port | Description |
|---|---|---|
| ingestion-service | 8081 | Fetches data from AbuseIPDB/AlienVault |
| extraction-service | 8082 | Parses JSON, extracts IPs & domains |
| kafka-producer-service | 8083 | Publishes IOCs to Kafka |
| processing-service | 8084 | Consumes from Kafka, validates IOCs |
| ranking-service | 8085 | Assigns severity scores |
| database-service | 8086 | Stores & queries IOC data (MySQL) |

---

## ⚙️ Tech Stack

- **Backend**: Spring Boot 3.x (Java 17)
- **Messaging**: Apache Kafka 3.x
- **Database**: MySQL 8.x
- **Frontend**: HTML5, CSS3, Vanilla JavaScript
- **Build**: Maven

---

## 🚀 Quick Start

### Prerequisites
- Java 17+
- Maven 3.8+
- Docker & Docker Compose (recommended for Kafka + MySQL)
- OR: Local Kafka + MySQL installation

### Step 1 – Start Infrastructure

```bash
docker-compose up -d
```

This starts:
- Zookeeper on port 2181
- Kafka on port 9092
- MySQL on port 3306

### Step 2 – Initialize Database

```bash
mysql -u root -p < database-service/src/main/resources/schema.sql
```

### Step 3 – Start All Services (in order)

```bash
# Terminal 1 – Database Service
cd database-service && mvn spring-boot:run

# Terminal 2 – Ranking Service
cd ranking-service && mvn spring-boot:run

# Terminal 3 – Processing Service
cd processing-service && mvn spring-boot:run

# Terminal 4 – Kafka Producer Service
cd kafka-producer-service && mvn spring-boot:run

# Terminal 5 – Extraction Service
cd extraction-service && mvn spring-boot:run

# Terminal 6 – Ingestion Service
cd ingestion-service && mvn spring-boot:run
```

### Step 4 – Open Frontend

Open `frontend/index.html` in your browser.

---

## 📡 Trigger the Pipeline

```bash
# Trigger ingestion from AbuseIPDB (mock)
curl -X POST http://localhost:8081/api/ingest/start

# Check extracted IOCs
curl http://localhost:8086/api/iocs

# Get high-risk IOCs
curl http://localhost:8086/api/iocs/high-risk
```

---

## 📊 Kafka Topics

| Topic | Purpose |
|---|---|
| `ioc-raw` | Raw IOCs from extraction service |
| `ioc-processed` | Validated IOCs from processing service |
| `ioc-ranked` | IOCs with severity scores |

---

## 🧪 Postman Collection

Import `postman_collection.json` from the root directory.

---

## 📁 Project Structure

```
threat-intel-platform/
├── docker-compose.yml
├── ingestion-service/
├── extraction-service/
├── kafka-producer-service/
├── processing-service/
├── ranking-service/
├── database-service/
├── frontend/
│   ├── index.html
│   ├── css/styles.css
│   ├── js/app.js
│   └── assets/
├── postman_collection.json
└── README.md
```
