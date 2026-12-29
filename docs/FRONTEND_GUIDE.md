# Frontend Architecture & UI Guide — ApplyGuard

The ApplyGuard frontend is a responsive, multi-page **HTML5 + Bootstrap 5.3.3 + Vanilla ES6 JavaScript** web application with zero build tooling required.

---

## 1. Pages & Script Mapping

| Page | Script | Purpose |
|---|---|---|
| `frontend/index.html` | — | Landing page with hero CTA, 5 clickable category cards (`?category=...`), 4-step workflow overview, and disclaimer. |
| `frontend/application.html` | `js/app.js`, `js/application.js` | Interactive category selector + dynamic form renderer + `POST /api/applications`. |
| `frontend/upload.html` | `js/app.js`, `js/upload.js` | Document category dropdown, drag-and-drop file queue, progress bar upload (`POST /api/documents/upload/{id}`), and verification trigger (`POST /api/analysis/{id}`). |
| `frontend/dashboard.html` | `js/app.js`, `js/dashboard.js` | Circular readiness score indicator, status badge, uploaded doc checklist, missing docs/fields, mismatches, warnings, AI suggestions, and Re-Verify action. |
| `frontend/report.html` | `js/app.js`, `js/report.js` | Clean audit report table with `@media print` CSS and `window.print()` **Print / Save as PDF** button. |

---

## 2. User Journey & State Management

```mermaid
flowchart LR
    IDX["index.html"] -->|"category=VISA|BANK_LOAN|EXAM|JOB|SCHOLARSHIP"| APP["application.html"]
    APP -->|"POST /api/applications -> id<br/>sessionStorage.setItem('applyguard_app_id', id)"| UPL["upload.html?applicationId=id"]
    UPL -->|"Queue files (PDF/JPG/PNG <= 10MB)<br/>POST /api/documents/upload/id"| UPL
    UPL -->|"POST /api/analysis/id"| DASH["dashboard.html?applicationId=id"]
    DASH -->|"Upload / Fix Documents"| UPL
    DASH -->|"POST /api/analysis/id (Re-Verify)"| DASH
    DASH -->|"Full Report"| REP["report.html?applicationId=id"]
    REP -->|"Back to Dashboard"| DASH
```

### Shared Utilities (`frontend/js/app.js`)
- **`API_BASE_URL` resolution:**
  - Uses `window.APPLYGUARD_API_BASE_URL` if defined.
  - Automatically uses `http://localhost:8080/api` when served on `localhost` or `127.0.0.1`.
  - Defaults to `https://your-deployed-backend.onrender.com/api` for remote deployments (update this URL before deploying static frontend files to production).
- **`getActiveApplicationId()`:** Checks `?applicationId=` query param first, falling back to `sessionStorage.getItem('applyguard_app_id')`.
- **`showAlert(containerId, message, type)`:** Renders dismissible Bootstrap alerts for errors, warnings, and success states.
- **`formatBytes(bytes)`:** Formats uploaded file sizes into `B`, `KB`, or `MB`.

---

## 3. UI Styling & Visual Indicators (`frontend/css/style.css`)

- **Score Circle (`dashboard.js` + `style.css`):**
  - `score >= 85` → `.score-high` (Green `#198754`)
  - `50 <= score < 85` → `.score-medium` (Amber `#ffc107` / `#b45309`)
  - `score < 50` → `.score-low` (Red `#dc3545`)
- **Status Badge (`dashboard.js`):**
  - `VERIFIED` → `bg-success`
  - `HIGH_RISK` → `bg-danger`
  - `NEEDS_CORRECTION` / `PENDING` / `FAILED` → `bg-warning text-dark`
- **Print Styles (`@media print`):**
  - Elements with `.no-print` (such as the top navbar and alert banners on `report.html`) are automatically hidden when printing or saving as PDF.
