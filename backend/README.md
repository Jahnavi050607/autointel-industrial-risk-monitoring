# AUTOINTEL backend (Spring Boot + MySQL)
Run: `mvn spring-boot:run` (listens on http://localhost:8000).

- `src/main/java/com/autointel/AutointelApplication.java` startup entry point.
- `src/main/resources/application.properties` MySQL 8 connection (`jdbc:mysql://localhost:3306/autointel`), JWT, Ollama, and upload settings.
- `model/` + `repository/`: MySQL JPA entities and Spring Data repositories for operational tables (`users`, `alerts`, `alert_actions`, `conversations`, `chat_messages`, `recommendations`, `dataset_uploads`, `processing_runs`, `settings`, `dataset_meta`) and factory dataset tables (`production_logs`, `machine_status`, `maintenance_records`, `material_supplier`, `inventory`, `quality_inspection`, `workforce_shifts`, `production_orders`).
- `ml/`: Pure Java ML pipeline (`IsolationForestModel`, `RandomForestModel`, `GradientBoostedModel`, `ModelEvaluation`).
- `service/`: CSV validation, data loader + MySQL sync, data processor, risk detection, business impact analysis, alert lifecycle, Ollama integration, recommendations, and CSV/PDF reporting.
- `controller/`: REST APIs (`/api/auth`, `/api/dashboard`, `/api/factory`, `/api/risks`, `/api/impact`, `/api/ai`, `/api/alerts`, `/api/reports`, `/api/datasets`, `/api/health`).
- `data/`: Initial CSV seed datasets synced into MySQL on startup and refresh.
