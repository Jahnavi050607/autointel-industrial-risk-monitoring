# AUTOINTEL
AI-powered production disruption prediction and prevention for automobile manufacturing.
**Predict. Prevent. Produce.**

One project, two folders:

| Folder | What it is |
|---|---|
| `frontend/` | React + Vite + Tailwind website: About Us page, sign in / sign up, and the 9 app pages |
| `backend/` | Java 21 Spring Boot + MySQL 8 API: CSV loading and validation, Java ML + rule-based risk detection, impact analysis, Ollama assistant, MySQL persistence |

## 1. Prerequisites (Windows)

1. **Java 21 (JDK 21)** and **Apache Maven 3.9+**.
2. **MySQL 8.0** running on `localhost:3306`.
   - Default connection in `backend/src/main/resources/application.properties`:
     - URL: `jdbc:mysql://localhost:3306/autointel?createDatabaseIfNotExist=true`
     - Override via `DB_USERNAME` / `DB_PASSWORD` environment variables if needed.
3. **Node.js 20 LTS or newer** from https://nodejs.org.
4. Optional, for real AI answers: **Ollama** from https://ollama.com/download, then in a terminal:
   ```powershell
   ollama pull llama3.1:8b
   ```
   Without Ollama everything still works; the assistant switches to clearly labelled rule-based recommendations.

Check in a terminal: `java -version`, `mvn -version`, `node -v`.

## 2. Start the backend (terminal 1)

```powershell
cd backend
mvn spring-boot:run
```
Spring Boot starts on `http://localhost:8000`, creates/updates the MySQL tables in `autointel`, loads the CSV datasets into MySQL, trains the ML models, and syncs alerts. Leave it running.

## 3. Start the frontend (terminal 2)

```powershell
cd frontend
npm install
npm run dev
```
The browser opens `http://localhost:5173`. Next time only `cd frontend` and `npm run dev`.

Shortcut: double-click `start-backend.bat` and `start-frontend.bat` in the project folder.

## 4. First use

1. On the About page click **Sign in**, then **Create an account**. **The first account becomes the admin.**
   Later sign-ups get the *operator* role; the admin can change roles on **Users & Roles**.
2. Explore: Dashboard, Factory Monitoring (filters), AI Risk Detection (click a risk), Business Impact
   (edit assumptions), AI Recommendations (pick a risk, chat), Action Center (acknowledge, assign, note,
   escalate, resolve), Reports & History (CSV and PDF downloads), Data Management (upload CSVs).

Roles: viewer (read only) < operator (acknowledge, notes, status) < manager (assign, escalate, resolve,
upload data, edit assumptions) < admin (users and password resets).

## About the data

- `backend/data/Factory_Synthetic_Data_FIXED.csv` is the production log, and the other 7 CSVs in `backend/data/` are synced into MySQL on startup and on **Refresh datasets**.
- Uploading a new CSV on **Data Management** validates it, archives the previous file in `backend/uploads/archive/`, updates `backend/data/`, syncs the MySQL table, and re-runs the ML + risk pipeline.
- Details: `DATASET_NOTES.md`.
