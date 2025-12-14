# Shadow Ledger System

A simplified but realistic banking backend system built with Spring Boot microservices, Kafka, and PostgreSQL. The system processes financial events, maintains a shadow ledger, verifies accuracy against CBS reports, and handles drift correction.

## 🚀 Overview

The system consists of four main components designed to demonstrate event-driven architecture, distributed consistency, and financial reconcilliation.

### Microservices
1.  **API Gateway** (`8080`): Single entry point. Handles JWT authentication, RBAC, and request routing.
2.  **Event Service** (`8081`): Ingests raw financial events (Credits/Debits), persists them to the `event_log` table, and publishes to Kafka.
3.  **Shadow Ledger Service** (`8082`): Consumes events, maintains the authoritative `ledger`, enforces ordering, and calculates balances.
4.  **Drift Correction Service** (`8083`): Reconciles the Shadow Ledger against external Core Banking System (CBS) reports and issues correction events if mismatches (drift) are detected.

### Technology Stack
*   **Java 17** / **Spring Boot 3.2**
*   **Apache Kafka** (Event Streaming)
*   **PostgreSQL 15** (Persistence)
*   **Spring Cloud Gateway**
*   **Docker & Docker Compose** (Containerization)

---

## 🛠️ Getting Started

### Prerequisites
*   Docker & Docker Compose
*   Java 17+ (for local development)
*   Maven 3.8+ (for local development)

### Installation & Running

1.  **Clone the Repository**
    ```bash
    git clone <repository-url>
    cd shadow-ledger-system
    ```

2.  **Configure Environment**
    Copy the example environment file and secure your secrets.
    ```bash
    cp .env.example .env
    # Edit .env if you want to change credentials
    ```

3.  **Build and Start Services**
    Use Docker Compose to build and start the entire stack.
    ```bash
    docker-compose up -d --build
    ```
    *Wait for about 30-60 seconds for all services (especially Kafka) to initialize.*

4.  **Verify System Status**
    Check if services are up:
    ```bash
    docker ps
    # or curl the health endpoint
    curl http://localhost:8080/actuator/health
    ```

### Documentation (Swagger UI)
*   **API Gateway**: http://localhost:8080/swagger-ui.html

---

## 🔑 Authentication

The system uses JWT for security. You must generate a token to access endpoints.

**Generate USER Token** (for Transaction API):
```bash
curl -X POST "http://localhost:8080/auth/token?user=testuser&role=USER"
```

**Generate AUDITOR Token** (for Drift Check API):
```bash
curl -X POST "http://localhost:8080/auth/token?user=auditor&role=AUDITOR"
```

**Generate ADMIN Token** (for Manual Correction API):
```bash
curl -X POST "http://localhost:8080/auth/token?user=admin&role=ADMIN"
```

---

## 📡 API Usage

### 1. Ingest Transaction (Happy Path)
**Role**: `USER`
```bash
TOKEN=$(curl -s -X POST "http://localhost:8080/auth/token?user=me&role=USER")

curl -X POST http://localhost:8080/events \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "eventId": "evt-001",
    "accountId": "ACC-100",
    "amount": 500,
    "type": "credit",
    "timestamp": 1700000000000
  }'
```

### 2. Check Balance
**Role**: `USER`
```bash
curl -X GET http://localhost:8080/accounts/ACC-100/shadow-balance \
  -H "Authorization: Bearer $TOKEN"
```

### 3. Report Drift (CBS Reconciliation)
**Role**: `AUDITOR`
```bash
AUDIT_TOKEN=$(curl -s -X POST "http://localhost:8080/auth/token?user=audit&role=AUDITOR")

curl -X POST http://localhost:8080/drift-check \
  -H "Authorization: Bearer $AUDIT_TOKEN" \
  -H "Content-Type: application/json" \
  -d '[{
    "accountId": "ACC-100",
    "reportedBalance": 450.0
  }]'
```
*If the reported balance (450) differs from the shadow ledger, a correction event is automatically generated.*

### 4. Manual Correction
**Role**: `ADMIN`
```bash
ADMIN_TOKEN=$(curl -s -X POST "http://localhost:8080/auth/token?user=admin&role=ADMIN")

curl -X POST http://localhost:8080/correct/ACC-100 \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{
    "amount": 50.0,
    "type": "credit"
  }'
```

---

## 🧪 Testing

### Automated E2E Tests
A Python script is provided to run full End-to-End acceptance tests.

1.  **Install Dependencies**:
    ```bash
    pip install requests
    ```
2.  **Run Test Suite**:
    ```bash
    ./scripts/run-acceptance.sh
    # or
    python3 scripts/e2e_tests.py
    ```

### Manual Verification
Refer to `manual_test_guide.md` in the docs for step-by-step manual testing instructions using cURL and SQL.

---

## 📂 Project Structure

```
├── api-gateway/            # Spring Cloud Gateway & Security
├── event-service/          # Ingestion & Persistence
├── shadow-ledger-service/  # Ledger Logic & Window Functions
├── drift-correction-service/ # Reconciliation Logic
├── docker-compose.yml      # Orchestration
├── api-specs.yaml          # OpenAPI Inteface Definition
├── aws-deployment.md       # Cloud Deployment Guide
└── scripts/                # Test Scripts
```

## 📜 License
[MIT](LICENSE)
