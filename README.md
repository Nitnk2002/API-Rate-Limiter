# API Rate Limiter Backend

A robust, enterprise-grade rate limiting gateway built with **Spring Boot 3**, **MySQL**, and **Redis**. It provides rate limiting, API key management, real-time analytics, and webhooks for alert monitoring.

## 🚀 Features
- **Rate Limiting Engine:** Implements the Token Bucket algorithm using Redis and Resilience4J for fast, distributed rate limits.
- **Dynamic Rules:** Configure global limits, endpoint-specific limits, and whitelist/blacklist IPs via the API or dashboard.
- **Real-Time Analytics:** Ingests and aggregates traffic data to display requests, throttles, and peak RPS.
- **Security:** JWT-based authentication for the dashboard and secure, hashed API keys for the gateway.
- **Webhooks & Alerts:** Sends automated alerts (Email, Webhook) when rate limits reach defined thresholds.

## 🛠️ Tech Stack
- **Java 17 / Spring Boot 3**
- **Spring Security & JWT**
- **Spring Data JPA & Hibernate**
- **MySQL** (Relational Data)
- **Redis** (Token Buckets & Caching)
- **Flyway** (Database Migrations)
- **Resilience4J** (Rate Limiter implementation)
- **Lombok**

## 📦 Getting Started

### Prerequisites
- Java 17
- Maven 3.8+
- MySQL 8.x
- Redis 6+

### Setup

1. **Database Setup**
Create a MySQL database named `apiratelimiter`:
```sql
CREATE DATABASE apiratelimiter;
```

2. **Configure Environment Variables**
Copy `.env.example` (or edit `.env` directly) and configure your database and Redis credentials:
```properties
DATABASE_URL=jdbc:mysql://127.0.0.1:3306/apiratelimiter?useSSL=false&serverTimezone=UTC
DATABASE_USERNAME=root
DATABASE_PASSWORD=yourpassword
REDIS_HOST=localhost
REDIS_PORT=6379
JWT_SECRET=yoursecretkeythatneedstobelongenoughforhs512algorithm
```

3. **Run Migrations & Start Server**
The application uses Flyway to automatically create tables on startup.
```bash
mvn clean install
mvn spring-boot:run
```

The server will start on `http://localhost:8080`.

## 📚 API Endpoints
All dashboard/management endpoints are authenticated via Bearer token (JWT) under `/api/v1/`. The proxy endpoints are routed through the rate limiter logic.

### Auth
- `POST /api/v1/auth/register` - Create an account
- `POST /api/v1/auth/login` - Authenticate and receive JWT

### Projects & API Keys
- `GET /api/v1/projects` - List user projects
- `POST /api/v1/projects/{projectId}/keys` - Generate a new API key for a project

### Rate Limiting Rules
- `GET /api/v1/projects/{projectId}/rules` - Get rules for a project
- `POST /api/v1/projects/{projectId}/rules` - Create a new rule

### Analytics
- `GET /api/v1/analytics/overview` - KPIs and usage summaries (Total requests, Throttled, Active limits)
- `GET /api/v1/analytics/timeseries` - Granular timeseries data for charting
- `GET /api/v1/analytics/top-clients` - Identifies highest traffic IPs/Endpoints

## 🧪 Testing with JMeter
To load test the API:
1. Generate an API Key in the dashboard.
2. Send requests to a dummy endpoint (e.g. `/api/v1/test`) with the header `X-API-Key: YOUR_API_KEY`.
3. Check the `X-Rate-Limit-Remaining` header in the response to track the token bucket.
