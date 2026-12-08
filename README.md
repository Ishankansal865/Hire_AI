# HireAI

A multi-agent AI hiring platform. A recruiter posts a job, candidates apply, and AI agents take each candidate from resume to hiring recommendation. The recruiter always makes the final call.

```
HireAI
│
├── frontend                      React + Vite (http://localhost:5173)
│   └── src/pages
│       ├── Login                 Login, Register
│       ├── Dashboard             KPIs, the live HireAI pipeline, candidates waiting for a decision
│       ├── Jobs                  Recruiter job list / create / detail, candidate job board, apply, my applications
│       ├── Candidates            Candidate list, candidate profile, full application report + pipeline timeline
│       ├── ResumeAnalyzer        Analysed resumes, and a "try any resume against a job" tool
│       ├── AIMatching            Ranked candidates per job, score breakdown, skill coverage, shortlist override
│       ├── AIInterview           Interview list, live interview room (WebSocket), transcripts
│       ├── InterviewEvaluation   Interview reports with per-question feedback and the hiring recommendation
│       └── Analytics             Funnel, decisions, skill gaps, agent performance, AI-written insights
│
└── backend                       Spring Boot 3.3, Java 17 (http://localhost:8080)
    └── src/main/java/com/hireai
        ├── controller            REST endpoints (one per area above)
        ├── service               Business logic; each pipeline step lives in one service
        ├── agent                 OrchestratorAgent, JobAgent, ResumeAgent, MatchingAgent, InterviewAgent,
        │                         EvaluationAgent, RecommendationAgent, AnalyticsAgent
        ├── entity                User, Candidate, Job, Resume, Interview, InterviewQuestion, InterviewAnswer,
        │                         Evaluation (+ Application, MatchResult, Recommendation, AgentRun)
        ├── repository            Spring Data JPA repositories
        ├── dto                   API request/response records
        ├── websocket             Real-time interview channel (/ws/interview)
        └── config, security, llm, exception
                                  PostgreSQL (H2 available for quick local runs)
```

## End-to-end flow

```
👨‍💼 Recruiter → Create Job → 🤖 Job Agent → Job Published
👨‍🎓 Candidate Applies → 📄 Resume Agent → Resume Analysis
                     → 🎯 Matching Agent → Match Ranking → Candidate Shortlisted
                     → 🎤 Interview Agent → Real-time AI Interview
                     → 🧪 Evaluation Agent → Interview Report
                     → 🧑‍💼 Recommendation Agent → Hiring Recommendation
                     → 📊 Analytics Agent → Recruiter Dashboard
```

`OrchestratorAgent` (backend/src/main/java/com/hireai/agent/OrchestratorAgent.java) runs this flow. Each step starts in the background once the previous step has been saved, so the UI never waits on an AI call; pages refresh themselves while agents work.

Scoring is explainable: match = skills 55% + experience 25% + semantic fit 20%; interview = technical 40% + problem solving 25% + communication 20% + culture 15%; composite = match 35% + interview 65% → Strong hire ≥ 85, Hire ≥ 70, Hold ≥ 55, otherwise No hire. The Recommendation Agent can move the decision by at most one level.

**No API key needed to try it.** Every agent has a rule-based fallback, so the whole flow works without `ANTHROPIC_API_KEY`. Set the key to have Claude do the reasoning.

## Run it on Windows

You need **Java 17+**, **Maven**, **Node.js 18+** and **PostgreSQL**.

### 1. PostgreSQL (one time)

Install PostgreSQL from https://www.postgresql.org/download/windows/ (remember the password you set for the `postgres` user), then create the HireAI database:

```powershell
psql -U postgres -f backend\db\init.sql
```

If `psql` isn't found, use the full path, e.g. `"C:\Program Files\PostgreSQL\16\bin\psql.exe"`.
Have Docker Desktop instead? Run `docker compose up -d postgres` in this folder and skip the install.

### 2. Backend

```powershell
cd backend
$env:ANTHROPIC_API_KEY = "sk-ant-..."   # optional
mvn spring-boot:run
```

Wait for `Started HireAiApplication`. Tables are created automatically. API docs: http://localhost:8080/swagger-ui.html

No PostgreSQL yet? Use the built-in H2 database instead:

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

### 3. Frontend (second terminal)

```powershell
cd frontend
npm install
npm run dev
```

Open **http://localhost:5173**.

### 4. Try the whole flow

1. Sign up as a **recruiter** and create a job (set the shortlist threshold low, e.g. 30, while testing).
2. In a private window, sign up as a **candidate**, open the job and apply with a resume (PDF, DOCX or TXT).
3. Once shortlisted, the candidate takes the **AI interview** (AI Interview page).
4. Back as the recruiter: **Dashboard** shows the pipeline, **Interview Evaluation** has the report and recommendation, and you hire or reject from the candidate's application page.

## Configuration

| Variable | Default | |
|---|---|---|
| `DB_URL` / `DB_USER` / `DB_PASSWORD` | `jdbc:postgresql://localhost:5432/hireai` / `hireai` / `hireai` | PostgreSQL connection |
| `ANTHROPIC_API_KEY` | empty → rule-based fallbacks | Claude API key |
| `ANTHROPIC_MODEL` | `claude-sonnet-4-5` | |
| `JWT_SECRET` | dev value | **at least 32 characters; change in production** |
| `CORS_ORIGINS` | `http://localhost:5173,…` | frontend origins |
| `RESUME_DIR` | `./storage/resumes` | where uploaded resumes are saved |
| `VITE_API_URL` (frontend `.env`) | `http://localhost:8080` | backend URL |

## API overview

| Area | Endpoints |
|---|---|
| Auth | `POST /api/auth/register`, `POST /api/auth/login`, `GET /api/auth/me` |
| Jobs | `GET /api/jobs/public`, `GET /api/jobs/public/{id}`, `POST /api/jobs`, `GET /api/jobs/mine`, `GET /api/jobs/{id}`, `POST /api/jobs/{id}/publish`, `POST /api/jobs/{id}/close` |
| Applications | `POST /api/jobs/{jobId}/applications`, `GET /api/applications/mine`, `GET /api/jobs/{jobId}/applications`, `GET /api/applications/{id}`, `POST /api/applications/{id}/shortlist`, `/reject`, `/hire`, `/reprocess` |
| Candidates | `GET /api/candidates`, `GET /api/candidates/{id}`, `GET /api/candidates/me` |
| Resume Analyzer | `GET /api/resumes?jobId=`, `GET /api/resumes/{id}`, `GET /api/resumes/{id}/file`, `POST /api/resumes/analyze` |
| AI Matching | `GET /api/matching/jobs/{jobId}` |
| AI Interview | `GET /api/interviews`, `GET /api/interviews/mine`, `GET /api/interviews/{id}`, `POST /api/interviews/{id}/start`, `/answers`, `/finish`, `GET /api/interviews/{id}/transcript`, WebSocket `ws://localhost:8080/ws/interview?interviewId={id}&token={jwt}` |
| Interview Evaluation | `GET /api/evaluations`, `GET /api/evaluations/{id}` |
| Analytics | `GET /api/analytics/dashboard?insights=true` |

## Tests

`backend/src/test/java/com/hireai/HiringFlowIntegrationTest.java` runs the complete flow (job → apply → match → interview → evaluation → recommendation → dashboard) with the AI fallbacks: `cd backend` then `mvn test`.
