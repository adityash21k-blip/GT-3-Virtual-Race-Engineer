# GT-3 Virtual Race Engineer

Real-time telemetry ingestion, race strategy, and pit-wall dashboard for **Assetto Corsa Competizione (ACC)** (focused on GT3 endurance runs such as the BMW M4 GT3 at Nürburgring 24H).

## Prerequisites

- **Java 21 (LTS)** (e.g., Eclipse Temurin 21)
- **Node.js (LTS)** (for the `frontend/` dashboard)
- **PostgreSQL 16** (via Docker `gt3-postgres` or local install)
- **Git**

## Repository Layout

- `backend/` — Java 21 / Spring Boot 3 application (UDP telemetry ingestor, strategy engine, REST + WebSocket API, PostgreSQL persistence)
- `frontend/` — React or Angular pit-wall dashboard and session-history UI
- `sample-logs/` — Recorded UDP/JSON telemetry fixtures for offline replay and testing without launching ACC

### Backend Package Structure (`com.gt3.raceengineer`)

- `ingestor.udp` — `DatagramSocket` loop, ACC broadcasting handshake/registration, and binary packet decoders
- `model.dto` — Telemetry snapshots, lap records, stint state, setup snapshots, and pit-wall callout DTOs
- `service.strategy` — Pure Java strategy calculations (fuel burn per lap, laps remaining, stint timer, fuel-to-add)
- `api.websocket` — REST endpoints for historical sessions/setups and WebSocket/SSE topics for live telemetry
- `repository` — Spring Data JPA repositories backed by PostgreSQL

## Setup & Run

### 1. Start PostgreSQL (Docker)

```powershell
docker run --name gt3-postgres -e POSTGRES_PASSWORD=postgres -e POSTGRES_DB=gt3_race_engineer -p 5432:5432 -d postgres:16
```

If the container already exists, start it with:

```powershell
docker start gt3-postgres
```

### 2. Build & Test Backend

```powershell
cd backend
.\mvnw.cmd test
```

Run the backend server:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

## ACC Broadcasting Notes

In ACC's `Documents\Assetto Corsa Competizione\Config\broadcasting.json`:
- Default UDP port: `9000`
- Set `connectionPassword` and `commandPassword` to match your backend configuration (`acc.broadcasting.*` in `application.properties`).

## Milestone Checklist

- [x] **Step 1:** Workspace layout, `.gitignore`, `README.md`, and Spring Boot backend skeleton
- [ ] **Step 2:** ACC UDP broadcasting handshake & packet decoder
- [ ] **Step 3:** Strategy engine (fuel burn, stint timer, pit-wall callouts)
- [ ] **Step 4:** PostgreSQL entities/repositories & REST/WebSocket API
- [ ] **Step 5:** Pit-wall frontend dashboard
