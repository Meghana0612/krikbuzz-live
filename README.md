# Krikbuzz Live 🏏

### A Real-Time Cricket Match Centre with AI

**Live Website:** https://krikbuzz-live-production-0574ea7e.up.railway.app/

**GitHub Repository:** https://github.com/Meghana0612/krikbuzz-live

Krikbuzz Live is a full-stack cricket match centre designed to provide fans with a real-time cricket experience. It combines live match updates, ball-by-ball commentary, scorecards, fan engagement and AI-powered match insights.

## Features

- **Live Match Centre:** View live match information and scores.
- **Real-Time Scoring:** Receive automatic ball-by-ball updates.
- **Live Commentary:** Follow match events as they happen.
- **Detailed Scorecard:** View batting, bowling and match statistics.
- **Fan Predictions:** Participate in match predictions.
- **Leaderboard:** Compare prediction performance.
- **Live Chat:** Interact with other cricket fans.
- **AI Match Summary:** Get AI-powered match insights.
- **Ask Match:** Interact with match information using the available voice/text interface.
- **Reconnection Support:** Recover match updates after connection interruptions.

## Technology Stack

| Layer | Technologies |
|---|---|
| Frontend | React, Vite, JavaScript |
| Backend | Java 21, Spring Boot |
| Database | MySQL 8.4 |
| Real-time communication | WebSocket |
| Messaging/cache | Redis |
| Build tools | Maven, npm |
| Deployment | Docker, Railway, Vercel |

## Project Architecture

```text
                 Cricket Fans
                      |
                      v
              React Frontend
                 (Vite)
                      |
             REST API / WebSocket
                      |
                      v
              Spring Boot API
                 (Java 21)
                 /       \
                v         v
             MySQL      Redis
                         |
                    Real-time
                    Messaging
```

## Project Structure

```text
krikbuzz-live/
│
├── backend/
│   ├── src/
│   └── pom.xml
│
├── frontend/
│   ├── src/
│   ├── public/
│   └── package.json
│
├── docker-compose.yml
├── .env.example
├── .gitignore
└── README.md
```

## Prerequisites

- Java 21
- Maven
- Node.js and npm
- Docker Desktop
- Git
- MySQL and Redis (provided through Docker Compose for local development)

## Local Installation and Setup

### 1. Clone the repository

```bash
git clone https://github.com/YOUR_USERNAME/krikbuzz-live.git
cd krikbuzz-live
```

### 2. Configure environment variables

Create a root `.env` file using `.env.example` as a reference.

Example local configuration:

```env
MYSQL_PASSWORD=YOUR_DATABASE_PASSWORD
MYSQL_ROOT_PASSWORD=YOUR_ROOT_PASSWORD

DB_URL=jdbc:mysql://localhost:3308/krikbuzz
DB_USER=krikbuzz
DB_PASSWORD=YOUR_DATABASE_PASSWORD

TOKEN_SECRET=YOUR_RANDOM_SECRET
ADMIN_EMAIL=YOUR_ADMIN_EMAIL
ADMIN_PASSWORD=YOUR_ADMIN_PASSWORD

ALLOWED_ORIGINS=http://localhost:5174
LLM_API_KEY=YOUR_AI_API_KEY
```

Never commit `.env` or actual passwords and API keys.

### 3. Start MySQL and Redis

```bash
docker compose up -d mysql redis
```

### 4. Start the backend

Open a terminal:

```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.arguments=--server.port=8081
```

Backend local URL:

```text
http://localhost:8081
```

### 5. Configure the frontend

Create `frontend/.env`:

```env
VITE_API_URL=http://localhost:8081
```

### 6. Start the frontend

Open another terminal:

```bash
cd frontend
npm install
npm run dev -- --port 5174
```

Frontend local URL:

```text
http://localhost:5174
```

## API Verification

Health endpoint:

```http
GET /api/health
```

Match listing:

```http
GET /api/matches
```

Example local health response:

```json
{
  "status": "ok"
}
```

## Testing

Backend tests:

```bash
cd backend
mvn test
```

Frontend tests:

```bash
cd frontend
npm test
```
## Deployment

Krikbuzz Live is deployed on Railway using Docker.

- **Frontend:** React + Vite, served by Spring Boot
- **Backend:** Spring Boot (Java 21)
- **Database:** Railway MySQL
- **Messaging/cache:** Railway Redis
- **Hosting:** Railway

The frontend and backend are served through a single public application URL.

**Live Application:** https://krikbuzz-live-production-0574ea7e.up.railway.app/

## Future Enhancements

- Push notifications for important match events.
- Additional match analytics.
- Improved prediction insights.
- More advanced AI cricket analysis.

## Project Status

The application has been tested locally with a running match, automatic score updates and the main application features.

## Author

**Meghana**

B.Tech – Computer Science and Engineering

## License

This project is developed as an academic project.
