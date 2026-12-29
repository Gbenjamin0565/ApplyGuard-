# Database Schema, Validation Rules & Readiness Score — ApplyGuard

This document details the MySQL 8 schema, JPA entities, enums, deterministic category rules in `ValidationService`, and the exact scoring math in `ReadinessScoreService`.

---

## 1. Database Schema (Entity-Relationship Diagram)

Database name: `applyguard_db` (created via `deployment/mysql-init.sql`, schema managed by Hibernate `spring.jpa.hibernate.ddl-auto=update`).

```mermaid
erDiagram
    APPLICATIONS ||--o{ DOCUMENTS : "1-to-many (cascade ALL, orphanRemoval)"
    APPLICATIONS ||--o{ VERIFICATION_RESULTS : "1-to-many (cascade ALL, orphanRemoval)"

    APPLICATIONS {
        bigint id PK "AUTO_INCREMENT"
        varchar applicant_name "NOT NULL, len 150"
        varchar email "NOT NULL, len 150"
        varchar phone "len 30"
        varchar date_of_birth "len 30"
        varchar application_type "NOT NULL, len 30"
        datetime application_date "NOT NULL (@PrePersist)"
        int readiness_score "Default 0"
        varchar status "NOT NULL, len 30 (Default PENDING)"
        text details_json "Category-specific JSON"
    }

    DOCUMENTS {
        bigint id PK "AUTO_INCREMENT"
        bigint application_id FK "NOT NULL"
        varchar document_name "NOT NULL, len 100"
        varchar file_name "NOT NULL, len 255"
        varchar file_path "NOT NULL, len 500"
        varchar content_type "len 100"
        bigint file_size "Bytes"
        varchar verification_status "NOT NULL, len 30 (Default PENDING)"
        longtext extracted_text "PDFBox / OCR text"
        datetime uploaded_at "NOT NULL (@PrePersist)"
    }

    VERIFICATION_RESULTS {
        bigint id PK "AUTO_INCREMENT"
        bigint application_id FK "NOT NULL"
        varchar issue_type "NOT NULL, len 30"
        varchar field_name "len 120"
        varchar description "NOT NULL, len 1000"
        varchar correction_suggestion "len 1000"
        varchar severity "NOT NULL, len 20"
    }
```

### Domain Enums

| Enum | Values |
|---|---|
| `ApplicationType` | `VISA`, `BANK_LOAN`, `EXAM`, `JOB`, `SCHOLARSHIP` |
| `VerificationStatus` | `PENDING`, `VERIFIED`, `NEEDS_CORRECTION`, `HIGH_RISK`, `FAILED` |
| `IssueType` | `MISSING_DOCUMENT`, `DATA_MISMATCH`, `MISSING_FIELD`, `WARNING`, `ELIGIBILITY_RISK` |
| `Severity` | `LOW`, `MEDIUM`, `HIGH`, `CRITICAL` |

---

## 2. Category Rules Matrix (`ValidationService`)

`ValidationService` checks `details_json` and uploaded document names using normalized case-insensitive substring matching (`toLowerCase().replaceAll("[^a-z0-9]", "")`).

```mermaid
flowchart LR
    CAT["ApplicationType"] --> V["VISA"]
    CAT --> B["BANK_LOAN"]
    CAT --> E["EXAM"]
    CAT --> J["JOB"]
    CAT --> S["SCHOLARSHIP"]

    V --> V1["Fields: passportNumber, destinationCountry, visaType<br/>Docs: Passport, Bank Statement<br/>Optional (sponsorApplicable=true): +Sponsorship Letter"]
    B --> B1["Fields: loanAmount, annualIncome, employmentType<br/>Docs: Identity Proof, Income Proof, Bank Statement"]
    E --> E1["Fields: examName, highestQualification, rollOrIdNumber<br/>Docs: Educational Certificate, Photograph, Signature<br/>Optional (categoryCertificateApplicable=true): +Category Certificate"]
    J --> J1["Fields: targetRole, highestQualification, yearsOfExperience<br/>Docs: Resume, Educational Certificate<br/>Optional (experienceRequired=true): +Experience Letter"]
    S --> S1["Fields: schemeName, institutionName, bankAccountNumber<br/>Docs: Educational Marksheet, Bank Passbook<br/>Optional (incomeCertificateApplicable=true): +annualFamilyIncome, +Income Certificate<br/>Optional (casteCertificateApplicable=true): +Caste Certificate"]
```

---

## 3. Weight Distribution & Status Rules

### Check Weights

| Check | Weight | Failure IssueType | Failure Severity |
|---|---|---|---|
| Applicant Name & Email present | `15` | `MISSING_FIELD` | `CRITICAL` |
| Each category required field | `10` per field | `MISSING_FIELD` | `HIGH` |
| Each category required document | `15` per document | `MISSING_DOCUMENT` | `CRITICAL` |
| Document legibility (at least 1 doc with `>= 15` chars extracted) | `10` *(only if docs > 0)* | `WARNING` | `MEDIUM` |
| Gemini AI Cross-Document Check | `25` *(only if `aiSuccess == true`)* | `DATA_MISMATCH` (`-10` each)<br/>`MISSING_FIELD` (`-5` each) | `HIGH` (mismatch)<br/>`MEDIUM` (missing doc detail) |

### Score Formula & Status Decision Flow

```mermaid
flowchart TD
    SUM["Calculate totalWeight & passedWeight"] --> DIV{"totalWeight <= 0?"}
    DIV -->|Yes| Z["score = 0"]
    DIV -->|No| RATIO["score = clamp(round(100.0 * passedWeight / totalWeight), 0, 100)"]

    Z --> STAT
    RATIO --> STAT{"score < 50 OR hasCritical?"}
    STAT -->|Yes| CRIT{"hasCritical AND score < 50?"}
    CRIT -->|Yes| HR["HIGH_RISK"]
    CRIT -->|No| NC1["NEEDS_CORRECTION"]
    STAT -->|No| HIGH{"hasHigh OR score < 85?"}
    HIGH -->|Yes| NC2["NEEDS_CORRECTION"]
    HIGH -->|No| VER["VERIFIED"]
```

### How `ReportService` Maps `VerificationResult` to `AnalysisResponse`
- `MISSING_DOCUMENT` → `missingDocuments[]` (uses `fieldName`)
- `DATA_MISMATCH` → `mismatches[]` (`MismatchDTO(fieldName, description)`)
- `MISSING_FIELD` → `missingFields[]` (uses `fieldName`, or `description` when `fieldName == "Document Detail"` from AI)
- `WARNING` → `warnings[]` (uses `description`)
- `ELIGIBILITY_RISK` → `suggestions[]` (uses `correctionSuggestion`)
- Any non-blank `correctionSuggestion` from other issue types is also deduplicated into `suggestions[]`.
