const applicationId = getActiveApplicationId();

document.addEventListener('DOMContentLoaded', async () => {
    if (!applicationId) {
        showAlert('alertContainer', 'No application ID selected.', 'warning');
        return;
    }

    document.getElementById('viewReportLink').href = `report.html?applicationId=${applicationId}`;
    document.getElementById('fixDocsLink').href = `upload.html?applicationId=${applicationId}`;
    document.getElementById('reverifyBtn').addEventListener('click', reverifyApplication);

    await loadDashboardData();
});

async function loadDashboardData() {
    try {
        const [appRes, analysisRes, docsRes] = await Promise.all([
            fetch(`${API_BASE_URL}/applications/${applicationId}`),
            fetch(`${API_BASE_URL}/analysis/${applicationId}`),
            fetch(`${API_BASE_URL}/documents/${applicationId}`)
        ]);

        if (!appRes.ok || !analysisRes.ok) {
            throw new Error('Unable to load verification results. Run analysis first.');
        }

        const app = await appRes.json();
        const analysis = await analysisRes.json();
        const docs = docsRes.ok ? await docsRes.json() : [];

        renderDashboard(app, analysis, docs);
    } catch (err) {
        showAlert('alertContainer', err.message, 'danger');
    }
}

function renderDashboard(app, analysis, docs) {
    document.getElementById('dashAppId').textContent = `#${analysis.applicationId}`;
    document.getElementById('dashApplicantName').textContent = app.applicantName;
    document.getElementById('dashCategory').textContent = analysis.applicationType;

    const score = analysis.readinessScore ?? 0;
    const scoreEl = document.getElementById('readinessScoreCircle');
    scoreEl.textContent = `${score}%`;
    scoreEl.className = 'score-circle ' + (score >= 85 ? 'score-high' : score >= 50 ? 'score-medium' : 'score-low');

    const statusBadge = document.getElementById('statusBadge');
    statusBadge.textContent = analysis.status.replace('_', ' ');
    statusBadge.className = 'badge fs-6 px-3 py-2 ' +
        (analysis.status === 'VERIFIED' ? 'bg-success' : analysis.status === 'HIGH_RISK' ? 'bg-danger' : 'bg-warning text-dark');

    renderList('missingDocsList', analysis.missingDocuments, 'All required documents are present.', 'bi-file-earmark-x text-danger');
    renderList('missingFieldsList', analysis.missingFields, 'No missing application fields detected.', 'bi-input-cursor-text text-danger');
    renderList('warningsList', analysis.warnings, 'No warnings flagged.', 'bi-exclamation-triangle-fill text-warning');
    renderList('suggestionsList', analysis.suggestions, 'Application looks complete!', 'bi-lightbulb-fill text-primary');

    const mismatchList = document.getElementById('mismatchesList');
    if (!analysis.mismatches || analysis.mismatches.length === 0) {
        mismatchList.innerHTML = '<li class="list-group-item text-success"><i class="bi bi-check-circle-fill me-2"></i>No cross-document mismatches detected.</li>';
    } else {
        mismatchList.innerHTML = analysis.mismatches.map(m => `
            <li class="list-group-item">
                <strong class="text-danger"><i class="bi bi-x-circle-fill me-2"></i>${m.field}:</strong>
                <span>${m.details}</span>
            </li>
        `).join('');
    }

    const docList = document.getElementById('verifiedDocsList');
    if (docs.length === 0) {
        docList.innerHTML = '<li class="list-group-item text-muted">No documents uploaded.</li>';
    } else {
        docList.innerHTML = docs.map(d => `
            <li class="list-group-item d-flex justify-content-between align-items-center">
                <span><i class="bi bi-file-earmark-check text-success me-2"></i><strong>${d.documentName}</strong> (${d.fileName})</span>
                <span class="badge ${d.verificationStatus === 'VERIFIED' ? 'bg-success' : 'bg-warning text-dark'}">${d.verificationStatus}</span>
            </li>
        `).join('');
    }
}

function renderList(elementId, items, emptyMessage, iconClass) {
    const el = document.getElementById(elementId);
    if (!items || items.length === 0) {
        el.innerHTML = `<li class="list-group-item text-success"><i class="bi bi-check-circle-fill me-2"></i>${emptyMessage}</li>`;
        return;
    }
    el.innerHTML = items.map(item => `
        <li class="list-group-item"><i class="bi ${iconClass} me-2"></i>${item}</li>
    `).join('');
}

async function reverifyApplication() {
    const btn = document.getElementById('reverifyBtn');
    btn.disabled = true;
    btn.innerHTML = '<span class="spinner-border spinner-border-sm me-2"></span>Re-Verifying...';

    try {
        const res = await fetch(`${API_BASE_URL}/analysis/${applicationId}`, { method: 'POST' });
        if (!res.ok) throw new Error('Re-verification failed.');
        await loadDashboardData();
        showAlert('alertContainer', 'Verification re-run completed with updated results.', 'success');
    } catch (err) {
        showAlert('alertContainer', err.message, 'danger');
    } finally {
        btn.disabled = false;
        btn.innerHTML = '<i class="bi bi-arrow-clockwise me-1"></i>Re-Verify Application';
    }
}
