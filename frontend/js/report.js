const applicationId = getActiveApplicationId();

document.addEventListener('DOMContentLoaded', async () => {
    if (!applicationId) {
        showAlert('alertContainer', 'No application ID found for report generation.', 'warning');
        return;
    }

    document.getElementById('backToDashBtn').href = `dashboard.html?applicationId=${applicationId}`;
    document.getElementById('printReportBtn').addEventListener('click', () => window.print());

    try {
        const [appRes, analysisRes, docsRes] = await Promise.all([
            fetch(`${API_BASE_URL}/applications/${applicationId}`),
            fetch(`${API_BASE_URL}/analysis/${applicationId}`),
            fetch(`${API_BASE_URL}/documents/${applicationId}`)
        ]);

        if (!appRes.ok || !analysisRes.ok) {
            throw new Error('Unable to load verification report data.');
        }

        const app = await appRes.json();
        const analysis = await analysisRes.json();
        const docs = docsRes.ok ? await docsRes.json() : [];

        populateReport(app, analysis, docs);
    } catch (err) {
        showAlert('alertContainer', err.message, 'danger');
    }
});

function populateReport(app, analysis, docs) {
    document.getElementById('repAppId').textContent = `#${analysis.applicationId}`;
    document.getElementById('repCategory').textContent = analysis.applicationType;
    document.getElementById('repApplicant').textContent = `${app.applicantName} (${app.email})`;
    document.getElementById('repDate').textContent = new Date().toLocaleString();
    document.getElementById('repScore').textContent = `${analysis.readinessScore}%`;
    document.getElementById('repStatus').textContent = analysis.status;

    const issuesTbody = document.getElementById('repIssuesTable');
    const rows = [];

    (analysis.missingDocuments || []).forEach(doc => {
        rows.push(`<tr><td><span class="badge bg-danger">Missing Document</span></td><td>${doc}</td><td>Required document was not uploaded.</td></tr>`);
    });
    (analysis.mismatches || []).forEach(m => {
        rows.push(`<tr><td><span class="badge bg-danger">Data Mismatch</span></td><td>${m.field}</td><td>${m.details}</td></tr>`);
    });
    (analysis.missingFields || []).forEach(f => {
        rows.push(`<tr><td><span class="badge bg-warning text-dark">Missing Field</span></td><td>${f}</td><td>Required detail missing or incomplete.</td></tr>`);
    });
    (analysis.warnings || []).forEach(w => {
        rows.push(`<tr><td><span class="badge bg-info text-dark">Warning</span></td><td>General</td><td>${w}</td></tr>`);
    });

    issuesTbody.innerHTML = rows.length > 0
        ? rows.join('')
        : '<tr><td colspan="3" class="text-center text-success fw-semibold py-3">Zero critical issues or mismatches detected.</td></tr>';

    const sugList = document.getElementById('repSuggestionsList');
    sugList.innerHTML = (analysis.suggestions && analysis.suggestions.length > 0)
        ? analysis.suggestions.map(s => `<li class="mb-2">${s}</li>`).join('')
        : '<li>No corrective actions required. Proceed with official submission.</li>';

    const docSummary = document.getElementById('repDocsList');
    docSummary.innerHTML = docs.length > 0
        ? docs.map(d => `<li><strong>${d.documentName}</strong> — ${d.fileName} (${d.verificationStatus})</li>`).join('')
        : '<li>No supporting documents attached.</li>';
}
