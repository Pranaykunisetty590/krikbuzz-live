# Krikbuzz Live – System Architecture

## 1. Overview

Krikbuzz Live is a full-stack cricket match application. It uses a React frontend, Spring Boot REST APIs, an H2 database and WebSocket communication to provide live match updates and fan interactions.

## 2. High-Level Architecture

```text
             FAN / USER
                 |
                 v
          React + Vite UI
                 |
          HTTP REST Requests
                 |
                 v
       Spring Boot REST API
                 |
       +---------+----------+
       |         |          |
       v         v          v
   Match       Prediction   Chat
   Service     Service      Moderation
       |         |          |
       +---------+----------+
                 |
                 v
            H2 Database
                 |
                 v
          Persistent Data

       Spring Boot WebSocket
                 |
                 v
          Connected Fans
```

## 3. Frontend

The frontend is developed using React and Vite.

Responsibilities:

- Display the live cricket scoreboard.
- Show ball-by-ball updates.
- Allow users to sign up and log in.
- Submit over predictions.
- Display leaderboard points.
- Send and receive fan chat messages.
- Submit questions through Ask the Match.
- Handle real-time events through WebSocket.

## 4. Backend

The backend is developed using Java 21 and Spring Boot 3.5.16.

Main responsibilities:

- Handle REST API requests.
- Authenticate registered users.
- Manage match and ball data.
- Process fan predictions.
- Calculate prediction scores.
- Manage chat messages and moderation.
- Generate match commentary and answer supported match questions.
- Broadcast real-time match events.

## 5. Ball Simulation and Match Flow

The MatchService generates a simulated delivery for the `demo` match every three seconds.

For each delivery:

1. Read the latest saved ball.
2. Generate the next sequence number.
3. Calculate the innings and over information.
4. Generate a simulated run or wicket outcome.
5. Update the innings score.
6. Save the delivery in the database.
7. Broadcast the ball through WebSocket.
8. Request AI commentary generation.

The simulator stores deliveries with increasing sequence numbers.

## 6. Database

H2 is used as a file-based database.

The application persists data for:

- Users
- Ball-by-ball deliveries
- Predictions
- Chat messages

The ball records include match ID, sequence number, innings, batter, bowler, runs, wickets and commentary.

## 7. WebSocket Communication

The WebSocket endpoint is:

`/ws?matchId=demo&since=0`

The application broadcasts live ball events to connected clients.

The `since` parameter allows a reconnecting client to request missed deliveries using the last received sequence number.

Chat events are also broadcast to connected fans.

## 8. Prediction System

Fans can predict the runs scored in the next over.

Available buckets:

- 0–5 runs
- 6–10 runs
- 11+ runs

Scoring rules:

- Exact bucket: 10 points
- Adjacent bucket: 3 points
- Otherwise: 0 points

Duplicate predictions for the same user, innings and over are rejected.

## 9. Fan Chat and Moderation

Users can send messages through the chat API.

The backend:

- Validates message content.
- Applies a limit of 5 messages per user within 10 seconds.
- Applies local keyword and phrase-based moderation.
- Rejects blocked messages.
- Saves accepted messages.
- Broadcasts accepted messages through WebSocket.

Current moderation is rule-based, not an AI moderation model.

## 10. Ask the Match

The Ask the Match endpoint accepts cricket-related questions.

It uses saved match data for deterministic answers about:

- Current score
- Wickets
- Overs
- Innings
- Calculated batter run totals

For other questions, the backend can send saved match facts to the configured Gemini API. If the API is unavailable or information is unsupported, a fallback response is returned.

## 11. Current Limitations

- Match data is simulated rather than obtained from a live cricket provider.
- Batter rotation and individual batting statistics are simplified.
- Chat moderation is rule-based.
- Authentication uses in-memory bearer tokens and needs production-grade JWT security.
- External AI service availability is not guaranteed.
- Production deployment requires additional security, testing and monitoring.

## 12. Future Improvements

- Signed JWT authentication and role-based authorization.
- PostgreSQL database.
- Real cricket data integration.
- Improved cricket simulation and batting statistics.
- Reliable AI moderation and commentary.
- Automated integration and unit tests.
- Production deployment and monitoring.