const CATEGORY_FIELDS = {
    VISA: [
        { name: 'passportNumber', label: 'Passport Number', type: 'text', required: true, placeholder: 'e.g., Z4829104' },
        { name: 'destinationCountry', label: 'Destination Country', type: 'text', required: true, placeholder: 'e.g., Germany' },
        { name: 'visaType', label: 'Visa Type', type: 'select', required: true, options: ['Student Visa', 'Work Visa', 'Tourist Visa', 'Business Visa'] },
        { name: 'sponsorApplicable', label: 'Sponsored Travel / Study?', type: 'checkbox', hint: 'Requires Sponsorship Letter upload' }
    ],
    BANK_LOAN: [
        { name: 'loanAmount', label: 'Requested Loan Amount (INR / USD)', type: 'number', required: true, placeholder: 'e.g., 500000' },
        { name: 'annualIncome', label: 'Annual Income', type: 'number', required: true, placeholder: 'e.g., 900000' },
        { name: 'employmentType', label: 'Employment Type', type: 'select', required: true, options: ['Salaried', 'Self-Employed', 'Business Owner'] }
    ],
    EXAM: [
        { name: 'examName', label: 'Examination Name', type: 'text', required: true, placeholder: 'e.g., GATE 2026 / UPSC' },
        { name: 'highestQualification', label: 'Highest Qualification', type: 'text', required: true, placeholder: 'e.g., B.Tech Computer Science' },
        { name: 'rollOrIdNumber', label: 'Registration / Roll Number', type: 'text', required: true, placeholder: 'e.g., REG-2026-8841' },
        { name: 'categoryCertificateApplicable', label: 'Applying under Reserved Category?', type: 'checkbox', hint: 'Requires Category Certificate upload' }
    ],
    JOB: [
        { name: 'targetRole', label: 'Target Job Role', type: 'text', required: true, placeholder: 'e.g., Backend Java Developer' },
        { name: 'highestQualification', label: 'Highest Degree', type: 'text', required: true, placeholder: 'e.g., B.Tech / MCA' },
        { name: 'yearsOfExperience', label: 'Years of Experience', type: 'number', required: true, placeholder: 'e.g., 2' },
        { name: 'skills', label: 'Key Technical Skills', type: 'text', required: false, placeholder: 'Java, Spring Boot, MySQL, AWS' },
        { name: 'experienceRequired', label: 'Prior Work Experience Mandatory for Role?', type: 'checkbox', hint: 'Requires Experience Letter upload' }
    ],
    SCHOLARSHIP: [
        { name: 'schemeName', label: 'Scholarship Scheme Name', type: 'text', required: true, placeholder: 'e.g., National Merit Scholarship' },
        { name: 'institutionName', label: 'Current Institution / University', type: 'text', required: true, placeholder: 'e.g., Pragati Engineering College' },
        { name: 'bankAccountNumber', label: 'Student Bank Account Number', type: 'text', required: true, placeholder: 'e.g., 30981234567' },
        { name: 'annualFamilyIncome', label: 'Annual Family Income', type: 'number', required: false, placeholder: 'e.g., 220000' },
        { name: 'incomeCertificateApplicable', label: 'Income Certificate Required by Scheme?', type: 'checkbox', hint: 'Enables Income Certificate check' },
        { name: 'casteCertificateApplicable', label: 'Caste / Community Certificate Required by Scheme?', type: 'checkbox', hint: 'Enables Caste Certificate check' }
    ]
};

let selectedCategory = getQueryParam('category') || 'SCHOLARSHIP';

document.addEventListener('DOMContentLoaded', () => {
    selectCategory(selectedCategory);

    document.querySelectorAll('.category-select-card').forEach(card => {
        card.addEventListener('click', () => {
            selectCategory(card.dataset.category);
        });
    });

    document.getElementById('applicationForm').addEventListener('submit', handleFormSubmit);
});

function selectCategory(category) {
    if (!CATEGORY_FIELDS[category]) category = 'SCHOLARSHIP';
    selectedCategory = category;

    document.querySelectorAll('.category-select-card').forEach(c => {
        c.classList.toggle('active', c.dataset.category === category);
    });

    const container = document.getElementById('dynamicFieldsContainer');
    const fields = CATEGORY_FIELDS[category];
    container.innerHTML = fields.map(field => {
        if (field.type === 'select') {
            const opts = field.options.map(o => `<option value="${o}">${o}</option>`).join('');
            return `
                <div class="col-md-6">
                    <label class="form-label fw-semibold">${field.label} ${field.required ? '<span class="text-danger">*</span>' : ''}</label>
                    <select class="form-select dynamic-input" name="${field.name}" ${field.required ? 'required' : ''}>
                        <option value="">Select...</option>
                        ${opts}
                    </select>
                </div>
            `;
        }
        if (field.type === 'checkbox') {
            return `
                <div class="col-md-6 d-flex align-items-center pt-3">
                    <div class="form-check form-switch">
                        <input class="form-check-input dynamic-input" type="checkbox" id="chk_${field.name}" name="${field.name}">
                        <label class="form-check-label fw-semibold" for="chk_${field.name}">${field.label}</label>
                        <div class="form-text">${field.hint || ''}</div>
                    </div>
                </div>
            `;
        }
        return `
            <div class="col-md-6">
                <label class="form-label fw-semibold">${field.label} ${field.required ? '<span class="text-danger">*</span>' : ''}</label>
                <input type="${field.type}" class="form-control dynamic-input" name="${field.name}"
                       placeholder="${field.placeholder || ''}" ${field.required ? 'required' : ''}>
            </div>
        `;
    }).join('');
}

async function handleFormSubmit(e) {
    e.preventDefault();
    const btn = document.getElementById('submitAppBtn');
    btn.disabled = true;
    btn.innerHTML = '<span class="spinner-border spinner-border-sm me-2"></span>Saving Application...';

    const details = {};
    document.querySelectorAll('.dynamic-input').forEach(input => {
        if (input.type === 'checkbox') {
            details[input.name] = input.checked;
        } else if (input.value.trim() !== '') {
            details[input.name] = input.value.trim();
        }
    });

    const payload = {
        applicantName: document.getElementById('applicantName').value.trim(),
        email: document.getElementById('email').value.trim(),
        phone: document.getElementById('phone').value.trim(),
        dateOfBirth: document.getElementById('dateOfBirth').value,
        applicationType: selectedCategory,
        details: details
    };

    try {
        const res = await fetch(`${API_BASE_URL}/applications`, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(payload)
        });

        const data = await res.json();
        if (!res.ok) {
            throw new Error(data.validationErrors ? data.validationErrors.join(', ') : (data.message || 'Failed to save application'));
        }

        setActiveApplicationId(data.id);
        window.location.href = `upload.html?applicationId=${data.id}`;
    } catch (err) {
        showAlert('alertContainer', err.message, 'danger');
        btn.disabled = false;
        btn.innerHTML = 'Save & Proceed to Document Upload <i class="bi bi-arrow-right ms-2"></i>';
    }
}
