# System Architecture — ApplyGuard

This document explains the internal architecture of **ApplyGuard**, how the frontend, Spring Boot backend, AI/OCR pipeline, database, and deployment layers fit together, and the exact responsibility of every Java package and class.

---

## 1. Layered System Architecture

```mermaid
flowchart TB
    subgraph Client["Frontend Layer (HTML5 / Bootstrap 5 / ES6 JS)"]
        INDEX["index.html<br/>Category Selection"]
        APP["application.html + application.js<br/>Dynamic Form"]
        UPLOAD["upload.html + upload.js<br/>File Queue & Upload"]
        DASH["dashboard.html + dashboard.js<br/>Score & Issues"]
        REPORT["report.html + report.js<br/>Printable Report"]
        APPJS["app.js (API Base URL + sessionStorage)"]
    end

    subgraph WebLayer["Spring Boot Web & Cross-Cutting Layer"]
        CORS["CorsConfig<br/>/api/** allowed origins"]
        EX["GlobalExceptionHandler<br/>@RestControllerAdvice"]
        AC["ApplicationController"]
        DC["DocumentController"]
        ANC["AnalysisController"]
    end

    subgraph ServiceLayer["Business, Validation & Scoring Layer"]
        AS["ApplicationService"]
        DS["DocumentService"]
        ANS["AnalysisService"]
        VS["ValidationService"]
        RSS["ReadinessScoreService"]
        RS["ReportService"]
    end

    subgraph AILayer["AI & Document Processing Layer"]
        DES["DocumentExtractionService<br/>PDFBox 3.0.3 + Tess4J 5.13.0"]
        GS["GeminiService<br/>RestClient + Prompt Builder"]
        GC["GeminiConfig"]
        SC["StorageConfig"]
    end

    subgraph DataLayer["Persistence & External Systems"]
        AR["ApplicationRepository"]
        DR["DocumentRepository"]
        VRR["VerificationResultRepository"]
        MYSQL[("MySQL 8<br/>applyguard_db")]
        DISK[("Private Disk<br/>UPLOAD_DIR/app_{id}/")]
        GEMINI["Google Gemini API<br/>v1beta generateContent"]
    end

    Client -->|HTTP JSON & Multipart| CORS
    CORS --> AC
    CORS --> DC
    CORS --> ANC

    AC --> AS --> AR --> MYSQL
    DC --> DS
    DS --> SC --> DISK
    DS --> DES
    DS --> DR --> MYSQL

    ANC --> ANS
    ANS --> GS
    GS --> GC
    GS --> GEMINI
    ANS --> VS
    ANS --> RSS
    ANS --> RS
    ANS --> AR
    ANS --> DR
    ANS --> VRR --> MYSQL
```

---

## 2. Backend Package & Class Inventory (`com.applyguard`)

| Package | Class | Responsibility |
|---|---|---|
| `com.applyguard` | `ApplyGuardApplication` | Spring Boot entry point (`@SpringBootApplication`). |
| `config` | `CorsConfig` | Configures CORS for `/api/**` (`GET`, `POST`, `PUT`, `DELETE`, `OPTIONS`) using `applyguard.cors.allowed-origins`. |
| `config` | `GeminiConfig` | Configures the Spring `RestClient` (10s connect timeout, 45s default read timeout) and exposes `isConfigured()`. |
| `config` | `StorageConfig` | Initializes and normalizes the `UPLOAD_DIR` directory at startup via `@PostConstruct`. |
| `controller` | `ApplicationController` | Exposes `/api/applications/health`, `POST /api/applications`, and `GET /api/applications/{id}`. |
| `controller` | `DocumentController` | Exposes `POST /api/documents/upload/{applicationId}` and `GET /api/documents/{applicationId}`. |
| `controller` | `AnalysisController` | Exposes `POST /api/analysis/{applicationId}` and `GET /api/analysis/{applicationId}`. |
| `service` | `ApplicationService` | Creates applications, serializes/deserializes `detailsJson` via Jackson `ObjectMapper`, and retrieves entities. |
| `service` | `DocumentService` | Validates MIME/extension/size, blocks path traversal, stores files by UUID, triggers extraction, and saves `Document`. |
| `service` | `AnalysisService` | Orchestrates verification: clears prior results, calls `GeminiService`, `ValidationService`, `ReadinessScoreService`, and `ReportService`, and persists results. |
| `service` | `ReadinessScoreService` | Computes clamped `0–100` percentage score and maps score + issue severities to `VerificationStatus`. |
| `service` | `ReportService` | Transforms `Application` + `List<VerificationResult>` into the canonical `AnalysisResponse` JSON structure. |
| `validation` | `ValidationService` | Applies deterministic category-specific required fields, required documents, document legibility checks, and AI issue scoring. |
| `ai.document` | `DocumentExtractionService` | Extracts text from PDFs via Apache PDFBox `PDFTextStripper`, with Tess4J OCR fallback for scanned PDFs and images. |
| `ai.service` | `GeminiService` | Builds category-focused prompts, invokes Gemini `generateContent`, parses JSON, and provides graceful fallback. |
| `ai.dto` | `GeminiAnalysisResult` | Internal DTO carrying `aiSuccess`, `missingInformation`, `mismatches`, `warnings`, `suggestions`, and `verifiedDocuments`. |
| `model` | `Application`, `Document`, `VerificationResult` | JPA entities mapped to `applications`, `documents`, and `verification_results`. |
| `model` | `ApplicationType`, `VerificationStatus`, `IssueType`, `Severity` | Domain enums stored as strings (`EnumType.STRING`). |
| `repository` | `ApplicationRepository`, `DocumentRepository`, `VerificationResultRepository` | Spring Data JPA repositories. |
| `dto` | `ApplicationRequest`, `ApplicationResponse`, `DocumentResponse`, `AnalysisResponse`, `MismatchDTO`, `ErrorResponse` | Request/response contracts exposed by controllers and exception handler. |
| `exception` | `GlobalExceptionHandler`, `ResourceNotFoundException`, `InvalidFileException`, `FileStorageException` | Centralized HTTP exception mapping returning structured `ErrorResponse` objects. |

---

## 3. Security & Privacy Controls

```mermaid
flowchart LR
    UP["Uploaded MultipartFile"] --> C1{"Empty or > 10 MB?"}
    C1 -->|Yes| E1["400 / 413 Error"]
    C1 -->|No| C2{"MIME in {pdf, jpeg, png}<br/>& Ext in {.pdf,.jpg,.jpeg,.png}?"}
    C2 -->|No| E2["400 InvalidFileException"]
    C2 -->|Yes| C3["Sanitize original filename<br/>Generate UUID.ext"]
    C3 --> C4["Normalize target path & verify<br/>startsWith(appDir)"]
    C4 -->|Violation| E3["400 Path traversal blocked"]
    C4 -->|Safe| C5["Write outside web root<br/>UPLOAD_DIR/app_{id}/UUID.ext"]
```

- **No filesystem path leakage:** `DocumentResponse` omits `filePath` completely; only `fileName`, `documentName`, `contentType`, `fileSize`, `verificationStatus`, and `uploadedAt` are returned.
- **No stack-trace leakage:** `application.properties` sets `server.error.include-message=never` and `server.error.include-stacktrace=never`, and `GlobalExceptionHandler` returns sanitized `ErrorResponse` payloads.
- **Secret isolation:** `DB_PASSWORD` and `GEMINI_API_KEY` are injected via environment variables and excluded from Git via `.gitignore`.
- **Single-service design:** Both deterministic rules and the Gemini AI client live inside one Spring Boot modular monolith—no extra AI microservice is needed.

---

## 4. Deployment Architecture

```mermaid
flowchart LR
    USER["User Browser"] -->|HTTPS| STATIC["Static Frontend Host<br/>(Local :5500 / Static CDN)"]
    STATIC -->|CORS REST API| RENDER["Docker Container<br/>Spring Boot + JRE 17 + Tesseract OCR<br/>(Render / Docker Compose)"]
    RENDER -->|Persistent Volume| VOL[("/var/applyguard/uploads")]
    RENDER -->|JDBC| MYSQL[("MySQL 8.0")]
    RENDER -->|HTTPS REST| GEMINI["Google Gemini API"]
```

- **`Dockerfile`**: Multi-stage build (`maven:3.9.6-eclipse-temurin-17` → `eclipse-temurin:17-jre-jammy`) with `tesseract-ocr` and `tesseract-ocr-eng` pre-installed, running as non-root user `applyguard`.
- **`docker-compose.yml`**: Runs `mysql:8.0` (with healthcheck) and `applyguard-backend` connected via Docker network with persistent named volumes `mysql_data` and `upload_data`.
- **`deployment/render.yaml`**: Defines a Render Docker web service using `/api/applications/health` for health checks and a 5 GB persistent disk mounted at `/var/applyguard/uploads`.
