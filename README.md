[![CI](https://github.com/divishakushwaha/TaskFlow_Backend/actions/workflows/WORKFLOW_FILE.yml/badge.svg?branch=main)](https://github.com/divishakushwaha/TaskFlow_Backend/actions/workflows/WORKFLOW_FILE.yml)
 
# TaskFlow Backend
 
A backend for a to-do app. Users sign up, log in and manage their own tasks. They can also search tasks by meaning, not just by exact words.
 
**Live demo:** https://taskflow-backend-0d1e.onrender.com
This is an API, so there is no web page. It runs on a free server, so the first request can take about a minute.
 
**Built with:** Java 21, Spring Boot, PostgreSQL with pgvector, Google Gemini embeddings, JWT, Docker, GitHub Actions. The app is hosted on Render and the database on Neon.
 
## What it does
 
- Sign up and log in. Passwords are stored as BCrypt hashes, never as plain text.
- Create, view, edit, complete and delete tasks.
- Each user can only see and change their own tasks.
- Search tasks by meaning.
- Bad input gets a clear error message.
 
## Run it on your computer
 
You need Docker.
 
```bash
docker compose up --build
```
 
The API runs at `http://localhost:8080`. To get search by meaning, set `GEMINI_API_KEY` before running this. Without a key, search matches words only.
 
## API
 
Register and log in first. Every `/api/tasks` request needs the header `Authorization: Bearer <token>`.
 
| Method | Path | What it does |
|---|---|---|
| POST | `/api/auth/register` | Create an account |
| POST | `/api/auth/login` | Get a token (valid for 1 hour) |
| POST | `/api/tasks` | Add a task |
| GET | `/api/tasks` | List your tasks |
| GET | `/api/tasks/{id}` | View one task |
| PUT | `/api/tasks/{id}` | Edit a task |
| PATCH | `/api/tasks/{id}/complete` | Mark it done |
| DELETE | `/api/tasks/{id}` | Delete it |
| GET | `/api/tasks/search?q=exam+prep` | Search by meaning |
 
## How it is designed
 
A request passes through these steps:
 
**Security filter** (who are you?) → **Controller** (read and check the request) → **Service** (apply the rules) → **Repository** (talk to the database)
 
Keeping these separate means I can change one part without rewriting the others.
 
**The database**
 
- `users`: id, email, password hash
- `tasks`: id, title, description, completed, user_id (the owner)
- `task_embeddings`: task_id (linked to the task) and a list of 768 numbers that represents its meaning
 
**Choices I made**
 
- **A task is saved before its embedding is created.** Saving the task is the main job and search is an extra, so a problem with Gemini must not stop someone adding a task. The embedding is made in the background. If it fails, the app tries again every 10 minutes while it is running.
- **Search has a backup.** If the search text can't be embedded, the app matches words instead and the response says `"mode": "keyword"`.
- **Editing a task replaces its embedding**, so search does not use the old text.
- **Someone else's task returns 404, not 403**, so nobody can find out that it exists.
 
## Tests
 
There are 28 tests. They use a real PostgreSQL database that starts in Docker, and a fake embedding model so they don't call Gemini. GitHub Actions runs them on pushes to `main` and on pull requests.
 
```bash
mvn test   # needs Java 21, Maven and Docker
```
 
## Limitations
 
- Search can return results that are only loosely related.
- The daily limit on Gemini calls is shared by all users.
- There is no rate limiting or pagination.
- Task text and search text are sent to Google to create embeddings.
 
