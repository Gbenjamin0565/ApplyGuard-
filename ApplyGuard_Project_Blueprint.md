# ApplyGuard — Complete Project Blueprint & Integration Specification

> **Project title:** ApplyGuard — AI-Powered Multi-Purpose Application Rejection Prevention System  
> **Tagline:** Detect Errors Before They Become Rejections.  
> **Purpose:** Help applicants identify incomplete information, document gaps, inconsistencies, and configurable eligibility issues before submitting an application.

---

## 1. Project understanding

ApplyGuard is one integrated full-stack web application developed by a team of three. It supports five application categories:

1. `VISA`
2. `BANK_LOAN`
3. `EXAM`
4. `JOB`
5. `SCHOLARSHIP`

A user selects an application category, enters the relevant details, uploads supporting documents, and requests verification. The backend extracts document text, calls the AI analysis component where useful, applies deterministic category-specific rules, stores the result, and returns a structured report to the frontend.

**Important product boundary:** ApplyGuard provides pre-submission checks and guidance. It does not guarantee approval, predict an official decision, or replace the rules and decisions of a government authority, bank, examination body, employer, or scholarship provider.

## 2. Team division

| Member | Module | Owns | Must deliver |
|---|---|---|---|
| 1 | Frontend | HTML, CSS, JavaScript, Bootstrap pages and browser-side API integration | Landing page, category selection, dynamic forms, upload UI, dashboard, report view |
| 2 | Backend | Spring Boot application, REST controllers, JPA, MySQL, file storage, integration | Entities, repositories, services, controllers, DTOs, configuration, exception handling |
| 3 | AI & document analysis | Java AI components integrated into the same Spring Boot application | PDF extraction, Gemini client, structured extraction, mismatch analysis, AI suggestions |

Member 2 owns the final integration branch. Member 3 must deliver Java classes/packages that are added to Member 2's Spring Boot application. **Do not create a second Spring Boot application or a separate AI microservice.**

## 3. Technology stack

### Required core stack

| Layer | Technology | Use |
|---|---|---|
| Frontend | HTML5, CSS3, JavaScript ES6 | Pages, forms, interactions |
| UI framework | Bootstrap 5 | Responsive layout and components |
| Backend | Java 17+ and Spring Boot 3.x | Main application |
| API | Spring Web / REST | Frontend-backend communication |
| Persistence | Spring Data JPA, Hibernate | Database access |
| Database | MySQL 8 | Applications, document metadata, results, rules |
| AI | Google Gemini API | Document understanding and explanation |
| PDF | Apache PDFBox 3.x | Text extraction from text-based PDFs |
| Build | Maven | Dependencies and build |
| Testing | JUnit 5, Mockito, Postman | Unit and API testing |
| Version control | Git and GitHub | Team collaboration |

### Optional / only if implemented

- Tesseract OCR for scanned PDFs or images.
- Docker and Docker Compose for reproducible deployment.
- PDF report generation library if downloadable PDF reports are required.
- Cloud object storage for production document files.

Do not claim optional technologies as implemented until they are actually integrated and tested.

## 4. Complete feature inventory

### 4.1 Shared platform features

- Landing page explaining the service and its limitations.
- Five application category cards.
- Category-specific application forms.
- Configurable document checklist for each application scheme, institution, authority, employer, or lender.
- Multi-file upload with file name, type, size, progress, and removal.
- Application creation and retrieval.
- Document metadata and upload status.
- Start verification and retrieve verification results.
- Readiness score based on applicable checks.
- Missing fields and missing-document lists.
- Cross-document mismatch detection.
- Warnings and correction suggestions.
- Re-verification after the user corrects information or replaces a document.
- Verification history for an application, if included in scope.
- Print-friendly report; PDF export only if implemented.
- Loading, empty, success, and error states.
- Responsive mobile and desktop UI.
- Clear notice that checks are guidance, not an approval guarantee.

### 4.2 Category-specific checks

All requirements must be configurable. The following are examples, not universal mandatory-document rules.

| Category | Possible fields/documents/checks |
|---|---|
| VISA | Passport identity and expiry information, application form, travel purpose, financial/supporting evidence, category-specific documents |
| BANK_LOAN | Applicant details, income/employment evidence, bank statements, requested loan details, lender-specific supporting documents |
| EXAM | Candidate details, eligibility/qualification, photo/signature requirements, category-specific certificates and application fields |
| JOB | Resume details, education, skills, experience, job description requirements, required certificates |
| SCHOLARSHIP | Student details, academic records, income evidence, bank details, category certificates where applicable, scheme-specific eligibility |

The system must not assume that every visa applicant needs the same documents, every loan provider has the same rules, or every scholarship requires a caste certificate. Rules must be selected/configured for the exact scheme or application context.

### 4.3 AI features

- Extract relevant fields from document text.
- Normalize extracted values for comparison (for example, whitespace and case handling).
- Compare applicant-provided values with extracted document values.
- Identify potential mismatches and explain which sources disagree.
- Summarize document contents.
- Suggest corrections in plain language.
- Return structured JSON matching the agreed DTO.
- Include uncertainty or low-confidence warnings where the model cannot reliably read a value.

AI must not invent missing facts, infer sensitive eligibility facts without evidence, or make authoritative legal/financial/immigration decisions. Deterministic Java rules should decide whether a configured required field/document is present. Gemini is an assistant for extraction, comparison, and explanation.

## 5. User journey

1. User opens the landing page.
2. User selects one of the five application types.
3. User selects or is assigned the relevant scheme/institution/authority and rule profile, where applicable.
4. Frontend displays the matching application form.
5. User enters details and submits the application.
6. Backend validates and stores the application, returning an `applicationId`.
7. User uploads supporting documents against that ID.
8. Backend validates file type/size, stores files securely, and records metadata.
9. User starts analysis.
10. Backend loads application, documents, and applicable rules.
11. PDFBox extracts text from supported text PDFs; OCR is used only if configured for scanned files.
12. AI component extracts and compares document information.
13. Java validation engine checks configured required fields/documents and rule conditions.
14. Readiness service calculates the score from applicable checks.
15. Backend stores the result and returns the agreed JSON.
16. Frontend renders issues, warnings, and suggestions.
17. User corrects details/replaces documents and requests re-analysis.

## 6. Architecture

```text
Browser
  |
  | HTML / CSS / JavaScript / Bootstrap
  v
Spring Boot REST API (single application)
  |
  +--> ApplicationController --> ApplicationService --> ApplicationRepository
  |
  +--> DocumentController ----> DocumentService -----> DocumentRepository
  |                                  |
  |                                  +--> Secure file storage
  |                                  +--> DocumentExtractionService (PDFBox / optional OCR)
  |
  +--> AnalysisController ----> AnalysisService
                                  |
                                  +--> Rule/ValidationService
                                  +--> GeminiService (AI component)
                                  +--> ReadinessScoreService
                                  +--> VerificationResultRepository
  |
  v
MySQL
```

The AI module is an internal Java component called through dependency injection. It is not another server.

## 7. Canonical project structure

Use this as the shared target. Keep the existing agreed top-level `ai-module/` only as a temporary handoff folder if needed; final runtime Java classes must live under the backend source tree.

```text
ApplyGuard/
├── frontend/
│   ├── index.html
│   ├── application.html
│   ├── upload.html
│   ├── dashboard.html
│   ├── report.html
│   ├── css/
│   │   └── style.css
│   ├── js/
│   │   ├── app.js
│   │   ├── application.js
│   │   ├── upload.js
│   │   ├── dashboard.js
│   │   └── report.js
│   └── assets/
├── backend/
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/applyguard/
│       │   │   ├── ApplyGuardApplication.java
│       │   │   ├── controller/
│       │   │   │   ├── ApplicationController.java
│       │   │   │   ├── DocumentController.java
│       │   │   │   └── AnalysisController.java
│       │   │   ├── service/
│       │   │   │   ├── ApplicationService.java
│       │   │   │   ├── DocumentService.java
│       │   │   │   ├── AnalysisService.java
│       │   │   │   └── ReadinessScoreService.java
│       │   │   ├── repository/
│       │   │   │   ├── ApplicationRepository.java
│       │   │   │   ├── DocumentRepository.java
│       │   │   │   └── VerificationResultRepository.java
│       │   │   ├── model/
│       │   │   │   ├── Application.java
│       │   │   │   ├── Document.java
│       │   │   │   └── VerificationResult.java
│       │   │   ├── dto/
│       │   │   │   ├── ApplicationRequest.java
│       │   │   │   ├── ApplicationResponse.java
│       │   │   │   ├── DocumentResponse.java
│       │   │   │   ├── AnalysisResponse.java
│       │   │   │   └── MismatchDTO.java
│       │   │   ├── enums/
│       │   │   │   ├── ApplicationType.java
│       │   │   │   ├── VerificationStatus.java
│       │   │   │   ├── Severity.java
│       │   │   │   └── IssueType.java
│       │   │   ├── validation/
│       │   │   │   ├── RequirementProvider.java
│       │   │   │   └── RuleValidationService.java
│       │   │   ├── ai/
│       │   │   │   ├── service/
│       │   │   │   │   ├── GeminiService.java
│       │   │   │   │   └── AIAnalysisService.java
│       │   │   │   ├── document/
│       │   │   │   │   └── DocumentExtractionService.java
│       │   │   │   └── dto/
│       │   │   │       └── ExtractedDocumentData.java
│       │   │   ├── config/
│       │   │   │   ├── CorsConfig.java
│       │   │   │   └── StorageProperties.java
│       │   │   └── exception/
│       │   │       ├── GlobalExceptionHandler.java
│       │   │       └── ResourceNotFoundException.java
│       │   └── resources/
│       │       ├── application.properties
│       │       └── application-prod.properties
│       └── test/java/com/applyguard/
├── uploads/                 # local development only; not public
├── deployment/
├── .env.example
├── .gitignore
├── Dockerfile
├── docker-compose.yml
└── README.md
```

Avoid creating duplicate `Application`, `Document`, DTO, or enum classes in multiple modules. Agree on one canonical class owner.

## 8. API contract — do not rename

Base URL for local backend: `http://localhost:8080`

| Method | Endpoint | Purpose |
|---|---|---|
| POST | `/api/applications` | Create application |
| GET | `/api/applications/{id}` | Retrieve application |
| POST | `/api/documents/upload/{applicationId}` | Upload one or more documents |
| GET | `/api/documents/{applicationId}` | List uploaded document metadata |
| POST | `/api/analysis/{applicationId}` | Start verification |
| GET | `/api/analysis/{applicationId}` | Retrieve latest verification result |

Recommended request details:

- `POST /api/applications`: JSON request with `applicantName`, `applicationType`, and category-specific `applicationData` plus optional `ruleProfileId`.
- `POST /api/documents/upload/{applicationId}`: `multipart/form-data`, with one or more files and document type/category metadata. Agree exact multipart field names before frontend and backend implementation.
- `POST /api/analysis/{applicationId}`: can accept an optional rule profile or analysis options, but must not require a new endpoint.

## 9. Canonical enums and response format

### ApplicationType

```java
public enum ApplicationType {
    VISA,
    BANK_LOAN,
    EXAM,
    JOB,
    SCHOLARSHIP
}
```

### VerificationStatus

Use a documented consistent set, for example:

- `READY`
- `NEEDS_CORRECTION`
- `INCOMPLETE`
- `ANALYSIS_FAILED`

### Canonical verification JSON

Every analysis response must preserve these property names:

```json
{
  "applicationId": 101,
  "applicationType": "SCHOLARSHIP",
  "readinessScore": 70,
  "status": "NEEDS_CORRECTION",
  "missingDocuments": [
    "Income Certificate"
  ],
  "mismatches": [
    {
      "field": "Applicant Name",
      "details": "Name differs between the application and identity document"
    }
  ],
  "missingFields": [
    "Bank Account Number"
  ],
  "warnings": [
    "Confirm the certificate is valid for the selected scheme"
  ],
  "suggestions": [
    "Upload the income certificate required by the selected scheme",
    "Check the applicant name against the identity document"
  ]
}
```

Do not add/remove/rename these fields without a team agreement. Additional properties should be agreed and documented before use.

## 10. Readiness score

Use a transparent rule-based score:

`readinessScore = round(100 * passedApplicableWeight / totalApplicableWeight)`

- Only applicable checks are included in the denominator.
- Requirements that do not apply to the applicant are excluded, not counted as failures.
- Use configurable weights.
- A critical missing requirement may prevent `READY` status even if the numeric score is high.
- Clearly label the score as a completeness/verification indicator, not a probability of approval.
- Return a safe result if no checks are configured; do not divide by zero.

## 11. Data model guidance

### Application

- `id`
- `applicantName`
- `applicationType`
- `applicationDate`
- `readinessScore`
- `status`
- `applicationData` (JSON or normalized related fields; decide once with the team)
- optional `ruleProfileId`

### Document

- `id`
- relationship to `Application`
- `documentName`
- `fileName`
- `filePath` or storage key
- `verificationStatus`
- `contentType`
- `fileSize`
- `uploadedAt`

### VerificationResult

- `id`
- relationship to `Application`
- `issueType`
- `description`
- `correctionSuggestion`
- `severity`
- optional `createdAt`

If verification history is needed, create a separate analysis-run entity or timestamped results rather than overwriting every past result without trace.

## 12. Integration rules for the three developers

1. All three use the same repository and this specification.
2. Use package root `com.applyguard`.
3. Member 1 must use the exact API paths and JSON field names.
4. Member 2 owns controllers, entities, repositories, database configuration, and final integration.
5. Member 3 supplies Spring components only; no second Spring Boot main class.
6. AI service input/output DTOs must be agreed before coding.
7. Member 2 initially returns a deterministic mock result so the UI can be integrated early.
8. Member 3 replaces the mock behind the same `AnalysisService` contract.
9. Do not commit generated uploads, `.env`, API keys, or database passwords.
10. Integrate continuously; do not wait until all modules are “finished”.
11. Every new file must have one owner and one agreed path.
12. Keep a shared README with run instructions and known limitations.

## 13. Security and privacy requirements

- Validate file extension, MIME type, and actual file signature where practical.
- Set upload size limits.
- Generate server-side storage names; never trust user-provided paths.
- Prevent path traversal.
- Store files outside the public static web root.
- Do not expose file-system paths in API responses.
- Do not log passport numbers, bank account numbers, identity numbers, or full document text.
- Keep Gemini API keys and database credentials in environment variables.
- Send only the minimum necessary document text to the AI provider.
- Explain to users when document content is processed by an external AI service.
- Use HTTPS in production.
- Add authentication/authorization before handling real users' private applications.
- Define file retention and deletion policies before production use.

## 14. Error handling

Use consistent HTTP status codes and a common error body, for example:

```json
{
  "timestamp": "2026-12-11T12:00:00Z",
  "status": 400,
  "error": "BAD_REQUEST",
  "message": "Unsupported file type",
  "path": "/api/documents/upload/101"
}
```

Handle at least:

- Application not found.
- Invalid application type.
- Invalid/missing form fields.
- Unsupported file type.
- File too large.
- Empty or unreadable PDF.
- Scanned PDF with no extractable text.
- Gemini timeout, rate limit, or invalid response.
- Database failure.
- No applicable validation rules.
- Analysis failure without losing the uploaded application.

## 15. Testing checklist

### Frontend
- All five category cards navigate correctly.
- Dynamic form fields match the selected category.
- Client-side validation works.
- Upload UI handles multiple files and errors.
- Dashboard renders the canonical JSON response.
- Loading and failure states are visible.
- No hardcoded mock data remains in production mode.

### Backend
- Application creation and retrieval.
- Document upload and listing.
- File validation and secure storage.
- Analysis start and result retrieval.
- Correct persistence and relationships.
- Consistent error responses.
- Environment configuration works.

### AI/document module
- Text-based PDF extraction.
- Empty/unreadable PDF handling.
- Structured Gemini response parsing.
- Missing-value and mismatch tests.
- Gemini outage/rate-limit fallback.
- No fabricated fields when the document does not contain the information.

### End-to-end
- Create application → upload documents → analyze → view report.
- Correct an issue → re-upload/update → analyze again.
- Test at least one realistic sample for each category.
- Confirm the same API contract is used by frontend, backend, and AI integration.

## 16. Local setup

1. Install JDK 17 or the agreed Java version, Maven, and MySQL 8.
2. Create a local MySQL database.
3. Copy `.env.example` to `.env` (never commit `.env`).
4. Set database URL, username, password, Gemini key, upload directory, and server port.
5. Start backend with `mvn spring-boot:run` from `backend/`.
6. Serve `frontend/` through a local development server such as port 5500, or configure Spring Boot static hosting.
7. Configure frontend API base URL to `http://localhost:8080`.
8. Test endpoints in Postman.
9. Run automated tests with `mvn test`.

## 17. Deployment checklist

- Deploy the Spring Boot backend to a Java-capable host or container platform.
- Provision managed MySQL and configure production connection variables.
- Deploy the frontend as static files or serve it from Spring Boot.
- Set the production frontend API base URL; do not hardcode localhost.
- Configure exact production CORS origins.
- Set `GEMINI_API_KEY` as a secret environment variable.
- Use persistent private object storage for uploaded documents. Do not rely on an ephemeral container filesystem.
- Enable HTTPS.
- Configure health checks, logs without sensitive data, database backups, and upload retention.
- Verify upload size limits and provider timeouts.
- Test the complete deployed workflow, not only the landing page.

Example environment variable names:

```dotenv
DB_URL=jdbc:mysql://HOST:3306/applyguard
DB_USERNAME=your_db_user
DB_PASSWORD=your_db_password
GEMINI_API_KEY=your_gemini_api_key
PORT=8080
UPLOAD_DIR=/var/applyguard/uploads
FRONTEND_ORIGIN=https://your-frontend.example
```

Never put real secrets in this file or source control.

## 18. Definition of done

The project is ready for demonstration only when:

- The five application categories are selectable.
- Each category uses configurable, relevant checks.
- Application data persists in MySQL.
- Documents upload and are stored privately.
- Text-based PDF extraction works.
- Gemini analysis works with structured output and graceful failure handling.
- Java rules detect configured missing fields/documents.
- Mismatches include useful field/source details.
- Readiness score is reproducible and explained.
- The agreed JSON response reaches the dashboard without renaming.
- Users can correct issues and run verification again.
- The project runs locally from documented instructions.
- The deployed URL completes the full end-to-end flow.
- No API keys, credentials, or private documents are exposed.

---

## 19. Current implementation audit status

No source-code archive, GitHub repository URL, or project files were attached when this blueprint was prepared. Therefore, this document defines the intended architecture and acceptance criteria; it does **not** claim that existing code has been inspected, repaired, or tested.

To perform an actual code audit and return exact file-by-file fixes, provide the project ZIP or the repository contents. The audit should then identify:
- existing files and missing files,
- duplicate or conflicting classes,
- compilation errors and dependency issues,
- endpoint and JSON contract mismatches,
- frontend/backend integration problems,
- AI and PDF extraction defects,
- database and deployment configuration gaps,
- exact replacement/new files and test results.
