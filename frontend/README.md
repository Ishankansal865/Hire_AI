# HireAI Frontend

React + Vite. See the main README in the folder above for the full setup.

```powershell
npm install
npm run dev      # http://localhost:5173
npm run build    # production build in dist/
```

The app talks to `http://localhost:8080` by default; copy `.env.example` to `.env` and change `VITE_API_URL` to use another backend.

`src/pages` has one folder per area: Login, Dashboard, Jobs, Candidates, ResumeAnalyzer, AIMatching, AIInterview, InterviewEvaluation, Analytics.
`src/api` wraps every backend endpoint, `src/components` holds shared UI (layout, pipeline flow, timeline, score views).
