# StudyBloom — AI Study & Exam Readiness Planner

A Java 17 web application with a responsive HTML/CSS/JavaScript interface. It keeps the original task, exam, progress, Pomodoro and notes features, and adds an AI study assistant, timetable generator, AI quiz generator, resource library, and study streak/rewards.

## Features

### Existing planner features
- Add, complete and delete study tasks with subject, due date and priority.
- Add and delete exam dates and venues.
- Dashboard totals and completion percentage.
- Subject-wise progress bars.
- 25-minute Pomodoro focus timer.
- Quick revision notes.

### Added features
- **AI Study Assistant:** asks an AI model for study priorities, explanations, revision advice and learning-resource suggestions. The Java server sends requests to the OpenAI API; the browser never receives the API key.
- **Automatic Timetable Generator:** creates a repeatable daily study plan from the student's subjects, available hours and selected number of days. This feature works without an AI key.
- **AI Quiz Generator:** requests five multiple-choice questions with an answer key and explanations for a chosen subject/topic.
- **Learning Resources Library:** searchable links to official documentation and reputable free learning resources.
- **Study Streak & Rewards:** counts days the site is opened and awards local points/badges for completed tasks. Streak/reward information is kept in this browser's local storage.

## Requirements
- JDK 17 or newer.
- A modern browser.
- For live AI responses: an OpenAI API key and an API account with available usage/billing. API usage is separate from a ChatGPT subscription and may incur charges. A parent/guardian or the responsible account owner should manage any API account and billing. Never publish the key or put it in frontend files or GitHub.

## Run locally on Windows
1. Extract the ZIP.
2. Install JDK 17 or newer.
3. Double-click `RUN-WINDOWS.bat`.
4. Open `http://localhost:8080`.
5. Keep the command window open while using the app. Press Ctrl+C to stop it.

The website and non-AI features work without an API key. To enable live AI locally on Windows, open PowerShell in the extracted project folder, set `$env:OPENAI_API_KEY="your-secret-key"`, then run `\.\RUN-WINDOWS.bat` in that same PowerShell window. Do not paste the key into this README, JavaScript, HTML, or GitHub.

Optional server environment variables:

| Variable | Default | Purpose |
|---|---|---|
| `PORT` | `8080` | Web server port (Render supplies this). |
| `OPENAI_API_KEY` | unset | Secret API key; required for live AI. |
| `OPENAI_MODEL` | `gpt-4o-mini` | Model name available to the API account. |
| `OPENAI_API_URL` | `https://api.openai.com/v1/chat/completions` | OpenAI-compatible chat-completions endpoint. |

## Deploy to GitHub + Render
1. Create a GitHub repository.
2. Extract this ZIP on your computer.
3. Upload the **contents** of the extracted folder to the repository root. `render.yaml` and `Dockerfile` must be visible on the first page of the repository, beside `src/` and `web/`.
4. In Render, choose **New + → Blueprint**, connect the repository and deploy the detected `studybloom-ai-planner` service.
5. In the Render service's **Environment** settings, add `OPENAI_API_KEY` as a secret environment variable. Add it directly in Render; do not commit it to GitHub. Set `OPENAI_MODEL` only if your API account uses a different supported model.
6. Save changes and redeploy. Visit the `onrender.com` URL shown by Render.

If you do not configure `OPENAI_API_KEY`, the website and all non-AI features still run, but the chatbot and AI quiz display a helpful setup message.

## API endpoints
- `GET /api/health` — health check.
- `GET|POST /api/tasks` — list/create tasks.
- `POST /api/tasks/toggle` — toggle task completion.
- `POST /api/tasks/delete` — delete a task.
- `GET|POST /api/exams` — list/create exams.
- `POST /api/exams/delete` — delete an exam.
- `GET|POST /api/notes` — read/save notes.
- `GET /api/ai/status` — reports whether an API key is configured (never returns the key).
- `POST /api/ai/chat` — AI study assistant.
- `POST /api/ai/quiz` — AI quiz generator.

## Important data note
The planner stores tasks, exams and notes in text files under `data/`. The streak and reward display is stored in the current browser's local storage. Render's free web service filesystem can be temporary, so data may be lost when the service restarts or is redeployed. This is a student/demo project, not a multi-user production system. For long-term public use, connect a managed database and configure persistent storage.

## Project structure
```
StudyBloom/
├── Dockerfile
├── render.yaml
├── README.md
├── RUN-WINDOWS.bat
├── .gitignore
├── src/
│   └── StudyPlanner.java
├── web/
│   ├── index.html
│   ├── style.css
│   └── app.js
└── data/                 # created automatically at runtime
```

## Verification performed
- Java source compiled successfully with the installed JDK 21 compiler using the JDK `jdk.httpserver` module.
- Frontend JavaScript passed `node --check` syntax validation.
- The archive includes the Docker and Render Blueprint configuration. A live deployment and live OpenAI response still require your own GitHub/Render/API accounts and credentials.


NO API KEY REQUIRED TO USE THE PLANNER
---------------------------------------
The application works without OPENAI_API_KEY. Tasks, exams, notes, timetable, resources, streaks and rewards work normally. The Study Assistant and Quiz Generator use built-in offline study guidance and a general practice quiz until a live AI API key is configured. Offline answers are not generated by an AI model and may not be specific to every syllabus. To enable live AI later, configure OPENAI_API_KEY as a server-side secret environment variable. Never paste API keys into chat or browser code.
