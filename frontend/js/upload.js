const DOC_CATEGORIES_BY_TYPE = {
    VISA: ['Passport', 'Bank Statement', 'Sponsorship Letter', 'Travel Itinerary', 'Identity Proof'],
    BANK_LOAN: ['Identity Proof', 'Income Proof', 'Bank Statement', 'Address Proof', 'Property / Collateral Document'],
    EXAM: ['Educational Certificate', 'Photograph', 'Signature', 'Category Certificate', 'Identity Proof'],
    JOB: ['Resume', 'Educational Certificate', 'Experience Letter', 'Skill Certification', 'Identity Proof'],
    SCHOLARSHIP: ['Educational Marksheet', 'Bank Passbook', 'Income Certificate', 'Caste Certificate', 'Bonafide Certificate']
};

let queuedFiles = [];
const applicationId = getActiveApplicationId();

document.addEventListener('DOMContentLoaded', async () => {
    if (!applicationId) {
        showAlert('alertContainer', 'No active application found. Please start from Application Details.', 'warning');
        return;
    }

    document.getElementById('displayAppId').textContent = `#${applicationId}`;
    await loadApplicationInfo();
    await loadExistingDocuments();
    setupDropZone();

    document.getElementById('uploadAllBtn').addEventListener('click', uploadQueuedFiles);
    document.getElementById('runVerificationBtn').addEventListener('click', triggerVerification);
});

async function loadApplicationInfo() {
    try {
        const res = await fetch(`${API_BASE_URL}/applications/${applicationId}`);
        if (!res.ok) throw new Error('Could not load application metadata.');
        const app = await res.json();
        document.getElementById('displayAppMeta').textContent = `${app.applicantName} • ${app.applicationType}`;

        const select = document.getElementById('docCategorySelect');
        const options = DOC_CATEGORIES_BY_TYPE[app.applicationType] || ['Supporting Document'];
        select.innerHTML = options.map(opt => `<option value="${opt}">${opt}</option>`).join('');
    } catch (err) {
        showAlert('alertContainer', err.message, 'danger');
    }
}

async function loadExistingDocuments() {
    try {
        const res = await fetch(`${API_BASE_URL}/documents/${applicationId}`);
        if (!res.ok) return;
        const docs = await res.json();
        const list = document.getElementById('uploadedDocsList');

        if (docs.length === 0) {
            list.innerHTML = '<li class="list-group-item text-muted text-center py-3">No documents uploaded to server yet.</li>';
            return;
        }

        list.innerHTML = docs.map(d => `
            <li class="list-group-item d-flex justify-content-between align-items-center">
                <div>
                    <span class="badge bg-primary-subtle text-primary me-2">${d.documentName}</span>
                    <strong>${d.fileName}</strong>
                    <small class="text-muted ms-2">(${formatBytes(d.fileSize)})</small>
                </div>
                <span class="badge bg-success"><i class="bi bi-check-circle me-1"></i>Uploaded</span>
            </li>
        `).join('');
    } catch (err) {
        console.error(err);
    }
}

function setupDropZone() {
    const dropZone = document.getElementById('dropZone');
    const fileInput = document.getElementById('fileInput');

    dropZone.addEventListener('click', () => fileInput.click());
    dropZone.addEventListener('dragover', (e) => {
        e.preventDefault();
        dropZone.classList.add('dragover');
    });
    dropZone.addEventListener('dragleave', () => dropZone.classList.remove('dragover'));
    dropZone.addEventListener('drop', (e) => {
        e.preventDefault();
        dropZone.classList.remove('dragover');
        addFilesToQueue(e.dataTransfer.files);
    });

    fileInput.addEventListener('change', (e) => {
        addFilesToQueue(e.target.files);
        fileInput.value = '';
    });
}

function addFilesToQueue(fileList) {
    const category = document.getElementById('docCategorySelect').value;
    const allowedTypes = ['application/pdf', 'image/jpeg', 'image/png'];

    for (const file of fileList) {
        if (!allowedTypes.includes(file.type)) {
            showAlert('alertContainer', `Skipped "${file.name}": Only PDF, JPG, and PNG files are supported.`, 'warning');
            continue;
        }
        if (file.size > 10 * 1024 * 1024) {
            showAlert('alertContainer', `Skipped "${file.name}": File exceeds 10MB limit.`, 'warning');
            continue;
        }
        queuedFiles.push({ file, category });
    }
    renderQueue();
}

function renderQueue() {
    const tbody = document.getElementById('queueTableBody');
    const uploadBtn = document.getElementById('uploadAllBtn');

    if (queuedFiles.length === 0) {
        tbody.innerHTML = '<tr><td colspan="4" class="text-center text-muted py-3">Select a document category above and drop files to queue them.</td></tr>';
        uploadBtn.disabled = true;
        return;
    }

    uploadBtn.disabled = false;
    tbody.innerHTML = queuedFiles.map((item, idx) => `
        <tr>
            <td><span class="badge bg-info text-dark">${item.category}</span></td>
            <td>${item.file.name}</td>
            <td>${formatBytes(item.file.size)}</td>
            <td class="text-end">
                <button class="btn btn-sm btn-outline-danger" onclick="removeQueuedFile(${idx})">
                    <i class="bi bi-trash"></i> Remove
                </button>
            </td>
        </tr>
    `).join('');
}

function removeQueuedFile(index) {
    queuedFiles.splice(index, 1);
    renderQueue();
}

async function uploadQueuedFiles() {
    const btn = document.getElementById('uploadAllBtn');
    const progressWrap = document.getElementById('uploadProgressWrap');
    const progressBar = document.getElementById('uploadProgressBar');

    btn.disabled = true;
    progressWrap.classList.remove('d-none');

    let completed = 0;
    const total = queuedFiles.length;

    for (const item of queuedFiles) {
        const formData = new FormData();
        formData.append('documentName', item.category);
        formData.append('file', item.file);

        try {
            const res = await fetch(`${API_BASE_URL}/documents/upload/${applicationId}`, {
                method: 'POST',
                body: formData
            });
            if (!res.ok) {
                const errData = await res.json();
                throw new Error(errData.message || `Failed to upload ${item.file.name}`);
            }
            completed++;
            const pct = Math.round((completed / total) * 100);
            progressBar.style.width = `${pct}%`;
            progressBar.textContent = `${pct}%`;
        } catch (err) {
            showAlert('alertContainer', err.message, 'danger');
        }
    }

    queuedFiles = [];
    renderQueue();
    await loadExistingDocuments();
    showAlert('alertContainer', `Successfully uploaded ${completed} document(s).`, 'success');
    setTimeout(() => progressWrap.classList.add('d-none'), 1200);
}

async function triggerVerification() {
    const btn = document.getElementById('runVerificationBtn');
    btn.disabled = true;
    btn.innerHTML = '<span class="spinner-border spinner-border-sm me-2"></span>Analyzing with Gemini AI & Rule Engine...';

    try {
        const res = await fetch(`${API_BASE_URL}/analysis/${applicationId}`, {
            method: 'POST'
        });
        if (!res.ok) {
            const err = await res.json();
            throw new Error(err.message || 'Verification failed.');
        }
        window.location.href = `dashboard.html?applicationId=${applicationId}`;
    } catch (err) {
        showAlert('alertContainer', err.message, 'danger');
        btn.disabled = false;
        btn.innerHTML = '<i class="bi bi-shield-check me-2"></i>Run AI Verification Now';
    }
}
