# Krikbuzz Live 🏏

**A live cricket match centre with real-time updates, fan predictions, chat and AI-powered match assistance.**

Krikbuzz Live is a full-stack cricket application built using React, Spring Boot and an H2 database.

## Tech Stack

- **Frontend:** React, Vite, JavaScript, CSS
- **Backend:** Java 21, Spring Boot 3.5.16
- **Database:** H2 file-based database with Spring Data JPA
- **Real-time communication:** WebSocket
- **AI integration:** Gemini API with fallback responses
- **Build tool:** Maven

## Features

- Live India vs Australia demo scoreboard.
- Automatic ball simulator generating a delivery every 3 seconds.
- Persistent ball-by-ball match feed with increasing sequence numbers.
- WebSocket live updates and missed-ball replay using sequence numbers.
- User signup and login with bearer-token authentication.
- Fan predictions with duplicate prediction protection.
- Prediction scoring: 10 points for an exact bucket and 3 points for an adjacent bucket.
- Live fan leaderboard.
- Match-specific fan chat with real-time updates.
- Chat rate limiting: 5 messages per 10 seconds.
- Local rule-based chat moderation that blocks configured abusive words and phrases.
- Ask the Match for saved score, wickets, overs and calculated batter statistics.
- Responsive React user interface.

## Run Locally

### Prerequisites

- Java 21
- Maven 3.10+
- Node.js and npm

### 1. Start the backend

Open PowerShell in the project root:

```powershell
& "C:\apache-maven-3.10.3\bin\mvn.cmd" spring-boot:run
```

Backend:

`http://localhost:8080`

Health check:

`http://localhost:8080/api/health`

### 2. Start the frontend

Open a second terminal:

```powershell
cd web
npm install
npm run dev
```

Open:

`http://localhost:5173`

Keep both terminals running while using the application.

## API Overview

| Method | Endpoint | Purpose |
|---|---|---|
| GET | `/api/health` | Health check |
| POST | `/api/auth/signup` | Register a user |
| POST | `/api/auth/login` | Login |
| GET | `/api/matches` | Get matches |
| GET | `/api/matches/demo/balls?since=0` | Get ball feed |
| POST | `/api/matches/demo/predictions` | Submit prediction |
| GET | `/api/matches/demo/leaderboard` | Get leaderboard |
| GET | `/api/matches/demo/chat` | Get chat messages |
| POST | `/api/matches/demo/chat` | Send chat message |
| POST | `/api/matches/demo/ask` | Ask a match question |
| WebSocket | `/ws?matchId=demo&since=0` | Live match updates |

## Authentication

Signup request:

```json
{
  "name": "Fan",
  "email": "fan@example.com",
  "password": "secret123"
}
```

Login request:

```json
{
  "email": "fan@example.com",
  "password": "secret123"
}
```

Use the returned token in authenticated requests:

```text
Authorization: Bearer <token>
```

## Prediction Rules

Fans predict the total runs expected in the next over using one of three buckets:

- `0-5`
- `6-10`
- `11+`

Scoring:

- Exact bucket: 10 points
- Adjacent bucket: 3 points
- Otherwise: 0 points

A fan cannot submit another prediction for the same innings and over.

## Project Structure

```text
krikbuzz-live/
├── src/
│   └── main/
│       ├── java/
│       └── resources/
├── web/
│   ├── src/
│   ├── public/
│   └── package.json
├── data/
├── pom.xml
└── README.md
```

## Current Limitations

- The demo match uses simulated cricket deliveries and batter names, not a real cricket data provider.
- Batter statistics are calculated from simulated ball records and do not represent realistic strike rotation.
- Chat moderation currently uses local keyword and phrase rules; it is not an AI moderation model.
- AI services depend on external API availability and may return fallback responses when unavailable.
- Authentication currently uses in-memory bearer tokens, not persistent signed JWTs.
- The application is a development/demo implementation and requires further security and production-readiness work before public deployment.

## Future Improvements

- Signed JWT authentication and role-based authorization.
- PostgreSQL production database.
- More realistic cricket simulation and batting statistics.
- Reliable AI commentary and grounded match Q&A.
- Automated backend and frontend tests.
- Production deployment and monitoring.

## Project Goal

To build an interactive cricket experience where fans can follow live match events, predict over outcomes, compete on a leaderboard and ask questions about saved match data.