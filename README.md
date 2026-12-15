# AUTOINTEL
### AI-Powered Production Disruption Prediction and Prevention for Automobile Manufacturing

**Predict. Prevent. Produce.**

AUTOINTEL is an intelligent industrial risk monitoring platform designed to predict potential production disruptions, identify machine-related risks, analyze business impact, and support preventive decision-making in automobile manufacturing.

---

## 🚀 Project Architecture

The project consists of two main folders and three deployed components.

| Component | Technology | Purpose |
|---|---|---|
| `frontend/` | React, Vite, Tailwind CSS | Website, authentication and application dashboard |
| `backend/` | Java 21, Spring Boot | REST APIs, CSV processing, ML-based risk detection and business logic |
| Database | TiDB Cloud (MySQL Compatible) | Persistent application data storage |

### Project Structure

```text
AUTOINTEL/
│
├── frontend/
│   └── React + Vite application
│
├── backend/
│   ├── src/
│   ├── data/
│   ├── uploads/
│   └── pom.xml
│
├── DATASET_NOTES.md
├── start-backend.bat
├── start-frontend.bat
└── README.md
```

---

## 🌐 Live Deployment

AUTOINTEL is deployed using Render and TiDB Cloud.

| Component | Hosting | Status |
|---|---|---|
| Frontend | Render Static Site | Deployed |
| Backend | Render Web Service | Deployed |
| Database | TiDB Cloud | Connected |

### Live Links

- **Frontend Website:** https://autointel-frontend.onrender.com
- **Backend Service:** https://autointel-backend-796s.onrender.com
- **Database Console:** https://tidbcloud.com/

The frontend sends API requests to the Spring Boot backend. The backend processes requests and communicates with the TiDB database.

**Important:** The backend URL is an API service, not the frontend website. Its root URL currently has no dedicated homepage or health-check endpoint.

---

## 🛠️ Technologies Used

### Frontend
- React
- Vite
- Tailwind CSS
- JavaScript
- Recharts
- Framer Motion

### Backend
- Java 21
- Spring Boot
- Spring Security
- Maven
- Apache Commons CSV
- Java-based ML and rule-based risk detection
- Ollama integration

### Database and Deployment
- MySQL 8 for local development
- TiDB Cloud for deployed database
- Render for frontend and backend hosting
- GitHub for source code management

---

## 1. Prerequisites (Windows)

Install the following:

1. **Java 21 (JDK 21)** and **Apache Maven 3.9+**.
2. **MySQL 8.0** for local development.
   - Default connection:
     `jdbc:mysql://localhost:3306/autointel?createDatabaseIfNotExist=true`
   - Override credentials using `DB_USERNAME` and `DB_PASSWORD`.
3. **Node.js 20 LTS or newer** from https://nodejs.org.
4. Optional: **Ollama** for AI assistant responses.
   - Download: https://ollama.com/download
   - Pull the model:

```powershell
ollama pull llama3.1:8b
```

Without Ollama, the assistant uses clearly labelled rule-based recommendations where supported.

Check installations:

```powershell
java -version
mvn -version
node -v
npm -v
```

---

## 2. Run the Backend Locally

Open terminal 1:

```powershell
cd backend
mvn spring-boot:run
```

The Spring Boot application starts at:

`http://localhost:8000`

The backend handles:
- CSV loading and validation.
- Dataset processing.
- ML model training and risk detection.
- Rule-based risk analysis.
- Business impact calculations.
- AI assistant integration.
- MySQL database operations.
- Alert and maintenance management.

Leave the backend terminal running.

---

## 3. Run the Frontend Locally

Open terminal 2:

```powershell
cd frontend
npm install
npm run dev
```

Open:

`http://localhost:5173`

The frontend communicates with the backend through API requests.

**Shortcut:** Double-click `start-backend.bat` and `start-frontend.bat` from the project folder.

---

## 4. First-Time Application Usage

1. Open the About Us page.
2. Click **Sign In**.
3. Select **Create an Account**.
4. The first account becomes the administrator.
5. Later registrations receive the operator role.
6. The administrator can manage roles through **Users & Roles**.

### Application Modules

| Module | Functionality |
|---|---|
| Dashboard | Production overview and key metrics |
| Factory Monitoring | Machine and production monitoring |
| AI Risk Detection | Identify and inspect production risks |
| Business Impact | Analyze financial and operational impact |
| AI Recommendations | Get recommendations and assistant support |
| Action Center | Acknowledge, assign, escalate and resolve alerts |
| Reports & History | View history and download CSV/PDF reports |
| Data Management | Upload and manage production datasets |
| Users & Roles | Manage users and permissions |

### User Roles

| Role | Permissions |
|---|---|
| Viewer | Read-only access |
| Operator | Acknowledge alerts, add notes and update status |
| Manager | Assign, escalate, resolve alerts, upload data and edit assumptions |
| Admin | Manage users and password resets |

---

## 5. Database Configuration

### Local Database

Local development uses:

- Database: MySQL 8
- Database name: `autointel`
- Host: `localhost`
- Port: `3306`

The backend creates or updates the required tables when configured to do so.

### Production Database

The deployed application uses **TiDB Cloud**, which is MySQL compatible.

| Setting | Value |
|---|---|
| Provider | TiDB Cloud |
| Project | AUTOINTEL |
| Cluster | autointel-db |
| Database | autointel |
| Compatibility | MySQL |
| Connection | Secure MySQL connection |

The backend connects to TiDB using environment variables configured in Render.

Database credentials and secret keys must never be committed to GitHub or published in this README.

### Database Tables

The production database contains **18 tables**.

Some confirmed table names:

| Table | Purpose |
|---|---|
| `alert_actions` | Actions performed on alerts |
| `alerts` | Risk alerts and warnings |
| `chat_messages` | Assistant chat messages |
| `conversations` | Conversation information |
| `dataset_meta` | Dataset metadata |
| `dataset_uploads` | Uploaded dataset information |
| `inventory` | Inventory records |
| `machine_status` | Machine status information |
| `maintenance_records` | Maintenance history |

The remaining table names can be documented after inspecting the complete database table list.

### How to View the Database

1. Visit https://tidbcloud.com/.
2. Sign in to your account.
3. Open the `AUTOINTEL` project.
4. Select the `autointel-db` cluster.
5. Open **SQL Editor**.
6. Select the `autointel` database.

Run these SQL queries:

**View all tables**

```sql
SHOW TABLES;
```

**View alert records**

```sql
SELECT * FROM alerts LIMIT 10;
```

**View machine status**

```sql
SELECT * FROM machine_status LIMIT 10;
```

**View uploaded datasets**

```sql
SELECT * FROM dataset_uploads LIMIT 10;
```

**View maintenance records**

```sql
SELECT * FROM maintenance_records LIMIT 10;
```

---

## 6. Dataset Information

The main production dataset is:

`backend/data/Factory_Synthetic_Data_FIXED.csv`

The other seven CSV datasets in `backend/data/` are synced into MySQL during startup and when **Refresh datasets** is used.

### Dataset Management

When a new CSV is uploaded through **Data Management**:

1. The uploaded file is validated.
2. The previous file is archived in `backend/uploads/archive/`.
3. The new file updates the corresponding dataset.
4. The database table is synchronized.
5. ML and risk detection processing runs again.

For more information, see:

`DATASET_NOTES.md`

---

## 7. Deployment Configuration

### Frontend Deployment — Render Static Site

| Setting | Value |
|---|---|
| Service name | autointel-frontend |
| Repository | Jahnavi050607/autointel-industrial-risk-monitoring |
| Branch | main |
| Root Directory | frontend/ |
| Build Command | `npm install && npm run build` |
| Publish Directory | `dist` |

### Backend Deployment — Render Web Service

| Setting | Value |
|---|---|
| Service name | autointel-backend |
| Runtime | Docker |
| Repository | Jahnavi050607/autointel-industrial-risk-monitoring |
| Branch | main |
| Root Directory | backend/ |
| Dockerfile | Dockerfile |
| Port | Render-assigned PORT |

The backend uses Java 21 and is packaged into a Docker image.

### Environment Variables

The backend uses environment variables for production configuration, including:

- `DB_URL`
- `DB_USERNAME`
- `DB_PASSWORD`
- `AUTOINTEL_SECRET_KEY`
- `AUTOINTEL_CORS_ORIGINS`
- Ollama configuration variables

Never put actual passwords, API keys or secret values in this file.

### Deployment Verification

The following successful messages were observed in Render application logs:

```text
HikariPool-1 - Added connection
HikariPool-1 - Start completed.
Tomcat started on port 10000
Started AutointelApplication
```

These confirm that the Spring Boot application started and successfully initialized its database connection pool.

---

## 8. Security

- Database credentials are stored in environment variables.
- JWT signing secrets are not committed to GitHub.
- The database is accessed through the backend, not directly from the frontend.
- Backend CORS settings control permitted frontend origins.
- User access is managed through application roles.

---

## 9. Important Notes

- Local development uses MySQL 8; production uses TiDB Cloud.
- Render may put free services to sleep when inactive, so the first request after inactivity may take longer.
- Ollama 8B inference requires a separately hosted model service or suitable computing resources. The Render Free backend instance is not intended to host that model.
- The backend root URL is an API endpoint and currently does not display a website homepage.
- Database tables and application records can be inspected using TiDB Cloud SQL Editor.

---

## 👩‍💻 Repository

**GitHub:** https://github.com/Jahnavi050607/autointel-industrial-risk-monitoring

**Project:** AUTOINTEL

**Tagline:** Predict. Prevent. Produce.

