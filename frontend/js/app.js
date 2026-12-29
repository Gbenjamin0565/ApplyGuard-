const DEFAULT_BACKEND_URL = window.location.hostname === 'localhost' || window.location.hostname === '127.0.0.1'
    ? 'http://localhost:8080/api'
    : 'https://your-deployed-backend.onrender.com/api';

const API_BASE_URL = window.APPLYGUARD_API_BASE_URL || DEFAULT_BACKEND_URL;

function showAlert(containerId, message, type = 'danger') {
    const el = document.getElementById(containerId);
    if (!el) return;
    el.innerHTML = `
        <div class="alert alert-${type} alert-dismissible fade show shadow-sm" role="alert">
            <i class="bi ${type === 'success' ? 'bi-check-circle-fill' : type === 'warning' ? 'bi-exclamation-triangle-fill' : 'bi-x-octagon-fill'} me-2"></i>
            ${message}
            <button type="button" class="btn-close" data-bs-dismiss="alert"></button>
        </div>
    `;
}

function getQueryParam(key) {
    return new URLSearchParams(window.location.search).get(key);
}

function getActiveApplicationId() {
    return getQueryParam('applicationId') || sessionStorage.getItem('applyguard_app_id');
}

function setActiveApplicationId(id) {
    sessionStorage.setItem('applyguard_app_id', id);
}

function formatBytes(bytes) {
    if (!bytes) return '0 B';
    const k = 1024;
    const sizes = ['B', 'KB', 'MB'];
    const i = Math.floor(Math.log(bytes) / Math.log(k));
    return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + ' ' + sizes[i];
}
