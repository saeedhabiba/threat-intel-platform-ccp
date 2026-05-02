/**
 * ThreatIntel Platform - Frontend Application
 * Communicates ONLY with backend REST APIs via fetch()
 * No business logic, no direct DB access
 */

// ── Configuration ─────────────────────────────────────────────────────────────
const API = {
    BASE:        'http://localhost:8086/api/iocs',
    INGEST:      'http://localhost:8081/api/ingest/start',
    ALL_IOCS:    'http://localhost:8086/api/iocs',
    HIGH_RISK:   'http://localhost:8086/api/iocs/high-risk',
    ANALYTICS:   'http://localhost:8086/api/iocs/analytics',
    RECENT:      'http://localhost:8086/api/iocs/recent?limit=10',
};

// ── State ─────────────────────────────────────────────────────────────────────
let allIOCs = [];
let currentFilter = 'ALL';
let searchDebounceTimer = null;

// ── Init ──────────────────────────────────────────────────────────────────────
document.addEventListener('DOMContentLoaded', () => {
    initNav();
    initFilters();
    initSearch();
    initIngestButton();
    checkAPIStatus();
    loadDashboard();
});

// ── Navigation ────────────────────────────────────────────────────────────────
function initNav() {
    document.querySelectorAll('.nav-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            const view = btn.dataset.view;
            switchView(view);
            document.querySelectorAll('.nav-btn').forEach(b => b.classList.remove('active'));
            btn.classList.add('active');
        });
    });
}

function switchView(viewName) {
    document.querySelectorAll('.view').forEach(v => v.classList.remove('active'));
    const target = document.getElementById('view-' + viewName);
    if (target) target.classList.add('active');

    if (viewName === 'dashboard') loadDashboard();
    if (viewName === 'iocs')      loadAllIOCs();
    if (viewName === 'analytics') loadAnalyticsView();
}

// ── API Status Check ──────────────────────────────────────────────────────────
async function checkAPIStatus() {
    const dot = document.getElementById('apiStatus');
    try {
        const res = await fetch(API.ANALYTICS, { signal: AbortSignal.timeout(3000) });
        dot.classList.toggle('offline', !res.ok);
    } catch {
        dot.classList.add('offline');
    }
}

// ── Dashboard ─────────────────────────────────────────────────────────────────
async function loadDashboard() {
    await Promise.allSettled([loadAnalytics(), loadRecentIOCs()]);
    document.getElementById('lastUpdated').textContent =
        'Updated: ' + new Date().toLocaleTimeString();
}

async function loadAnalytics() {
    try {
        const data = await apiFetch(API.ANALYTICS);
        if (!data) return;

        setText('stat-total',    data.totalIOCs    ?? '—');
        setText('stat-critical', data.criticalCount ?? '—');
        setText('stat-high',     data.highCount     ?? '—');
        setText('stat-medium',   data.mediumCount   ?? '—');
        setText('stat-low',      data.lowCount      ?? '—');
        setText('stat-avg',      data.averageSeverityScore ?? '—');
        setText('stat-abuseipdb', data.abuseipdbCount ?? '—');
        setText('stat-alienvault', data.alienvaultCount ?? '—');

        // Source bars
        const total = data.totalIOCs || 1;
        const abusePct = Math.round((data.abuseipdbCount / total) * 100);
        const alienPct = Math.round((data.alienvaultCount / total) * 100);
        setBar('bar-abuseipdb', abusePct);
        setBar('bar-alienvault', alienPct);

    } catch (e) {
        console.error('Analytics load error:', e);
    }
}

async function loadRecentIOCs() {
    const tbody = document.getElementById('recentIOCsBody');
    tbody.innerHTML = '<tr><td colspan="6" class="loading-cell">Loading...</td></tr>';
    try {
        const data = await apiFetch(API.RECENT);
        if (!data || !data.length) {
            tbody.innerHTML = '<tr><td colspan="6" class="loading-cell">No IOCs found. Run ingestion to populate data.</td></tr>';
            return;
        }
        tbody.innerHTML = data.map(ioc => `
            <tr>
                <td><span class="ioc-value">${escHtml(ioc.value)}</span></td>
                <td>${typeBadge(ioc.type)}</td>
                <td>${sourceBadge(ioc.source)}</td>
                <td>${scoreCell(ioc.severityScore)}</td>
                <td>${severityBadge(ioc.severity)}</td>
                <td class="desc-cell" title="${escHtml(ioc.description || '')}">${escHtml(ioc.description || '—')}</td>
            </tr>`).join('');
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="6" class="loading-cell">Error: ${escHtml(e.message)}</td></tr>`;
    }
}

// ── IOC List View ─────────────────────────────────────────────────────────────
async function loadAllIOCs() {
    const tbody = document.getElementById('iocListBody');
    const countEl = document.getElementById('iocCount');
    tbody.innerHTML = '<tr><td colspan="8" class="loading-cell">Loading...</td></tr>';

    try {
        // Build URL with severity filter
        let url = API.ALL_IOCS;
        if (currentFilter !== 'ALL') url += `?severity=${currentFilter}`;

        allIOCs = await apiFetch(url) || [];
        renderIOCList(allIOCs);
    } catch (e) {
        tbody.innerHTML = `<tr><td colspan="8" class="loading-cell">Error: ${escHtml(e.message)}</td></tr>`;
        countEl.textContent = '0 results';
    }
}

function renderIOCList(iocs) {
    const tbody = document.getElementById('iocListBody');
    const countEl = document.getElementById('iocCount');
    countEl.textContent = `${iocs.length} result${iocs.length !== 1 ? 's' : ''}`;

    if (!iocs.length) {
        tbody.innerHTML = '<tr><td colspan="8" class="loading-cell">No IOCs match the current filter.</td></tr>';
        return;
    }

    tbody.innerHTML = iocs.map((ioc, i) => `
        <tr>
            <td class="date-cell">${i + 1}</td>
            <td><span class="ioc-value">${escHtml(ioc.value)}</span></td>
            <td>${typeBadge(ioc.type)}</td>
            <td>${sourceBadge(ioc.source)}</td>
            <td>${scoreCell(ioc.severityScore)}</td>
            <td>${severityBadge(ioc.severity)}</td>
            <td class="desc-cell" title="${escHtml(ioc.description || '')}">${escHtml(ioc.description || '—')}</td>
            <td class="date-cell">${formatDate(ioc.createdAt)}</td>
        </tr>`).join('');
}

// ── Search ─────────────────────────────────────────────────────────────────────
function initSearch() {
    const input = document.getElementById('searchInput');
    if (!input) return;

    input.addEventListener('input', () => {
        clearTimeout(searchDebounceTimer);
        searchDebounceTimer = setTimeout(async () => {
            const q = input.value.trim();
            if (q.length === 0) {
                loadAllIOCs();
                return;
            }
            if (q.length < 2) return;

            const tbody = document.getElementById('iocListBody');
            tbody.innerHTML = '<tr><td colspan="8" class="loading-cell">Searching...</td></tr>';
            try {
                const results = await apiFetch(`${API.ALL_IOCS}?search=${encodeURIComponent(q)}`);
                renderIOCList(results || []);
            } catch (e) {
                tbody.innerHTML = `<tr><td colspan="8" class="loading-cell">Search error: ${escHtml(e.message)}</td></tr>`;
            }
        }, 350);
    });
}

// ── Filters ────────────────────────────────────────────────────────────────────
function initFilters() {
    document.querySelectorAll('.chip').forEach(chip => {
        chip.addEventListener('click', () => {
            document.querySelectorAll('.chip').forEach(c => c.classList.remove('active'));
            chip.classList.add('active');
            currentFilter = chip.dataset.filter;
            document.getElementById('searchInput').value = '';
            loadAllIOCs();
        });
    });
}

// ── Analytics View ────────────────────────────────────────────────────────────
async function loadAnalyticsView() {
    try {
        const [analytics, highRisk] = await Promise.all([
            apiFetch(API.ANALYTICS),
            apiFetch(API.HIGH_RISK)
        ]);

        if (analytics) renderSeverityChart(analytics);
        if (analytics) renderSourceChart(analytics);
        if (highRisk)  renderHighRiskTable(highRisk);

    } catch (e) {
        console.error('Analytics view error:', e);
        showToast('Error loading analytics: ' + e.message, 'error');
    }
}

function renderSeverityChart(data) {
    const container = document.getElementById('severityChart');
    const total = data.totalIOCs || 1;

    const levels = [
        { label: 'Critical', key: 'criticalCount', color: 'var(--critical)' },
        { label: 'High',     key: 'highCount',     color: 'var(--high)' },
        { label: 'Medium',   key: 'mediumCount',   color: 'var(--medium)' },
        { label: 'Low',      key: 'lowCount',      color: 'var(--low)' },
    ];

    container.innerHTML = levels.map(l => {
        const count = data[l.key] || 0;
        const pct = Math.round((count / total) * 100);
        return `
        <div class="bar-row">
            <span class="bar-label" style="color:${l.color}">${l.label}</span>
            <div class="bar-outer">
                <div class="bar-fill" style="width:${pct}%;background:${l.color}"></div>
            </div>
            <span class="bar-count" style="color:${l.color}">${count}</span>
        </div>`;
    }).join('');
}

function renderSourceChart(data) {
    const container = document.getElementById('sourceChart');
    const total = data.totalIOCs || 1;
    const abuse  = data.abuseipdbCount || 0;
    const alien  = data.alienvaultCount || 0;
    const abusePct = abuse / total;
    const alienPct = alien / total;

    // Simple SVG donut chart
    const r = 50, cx = 60, cy = 60, circumference = 2 * Math.PI * r;
    const abuseDash = abusePct * circumference;
    const alienDash = alienPct * circumference;
    const alienOffset = -(abusePct * circumference);

    container.innerHTML = `
    <svg class="pie-svg" viewBox="0 0 120 120" width="120" height="120">
        <circle cx="${cx}" cy="${cy}" r="${r}" fill="none" stroke="var(--bg3)" stroke-width="16"/>
        <circle cx="${cx}" cy="${cy}" r="${r}" fill="none"
            stroke="var(--critical)"
            stroke-width="16"
            stroke-dasharray="${abuseDash} ${circumference - abuseDash}"
            stroke-dashoffset="${circumference / 4}"
            transform="rotate(-90 ${cx} ${cy})"/>
        <circle cx="${cx}" cy="${cy}" r="${r}" fill="none"
            stroke="var(--accent)"
            stroke-width="16"
            stroke-dasharray="${alienDash} ${circumference - alienDash}"
            stroke-dashoffset="${circumference / 4 + alienOffset}"
            transform="rotate(-90 ${cx} ${cy})"/>
        <text x="${cx}" y="${cy - 6}" text-anchor="middle" font-size="14"
              fill="var(--text)" font-family="Share Tech Mono, monospace">${total}</text>
        <text x="${cx}" y="${cy + 10}" text-anchor="middle" font-size="8"
              fill="var(--text2)" font-family="Inter, sans-serif">total</text>
    </svg>
    <div class="pie-legend">
        <div class="pie-legend-item">
            <div class="pie-dot" style="background:var(--critical)"></div>
            <div>
                <div style="font-weight:600;font-size:0.8rem">AbuseIPDB</div>
                <div style="color:var(--text2);font-size:0.72rem">${abuse} IOCs (${Math.round(abusePct*100)}%)</div>
            </div>
        </div>
        <div class="pie-legend-item">
            <div class="pie-dot" style="background:var(--accent)"></div>
            <div>
                <div style="font-weight:600;font-size:0.8rem">AlienVault</div>
                <div style="color:var(--text2);font-size:0.72rem">${alien} IOCs (${Math.round(alienPct*100)}%)</div>
            </div>
        </div>
    </div>`;
}

function renderHighRiskTable(iocs) {
    const tbody = document.getElementById('highRiskBody');
    const countEl = document.getElementById('highRiskCount');
    countEl.textContent = iocs.length;

    if (!iocs.length) {
        tbody.innerHTML = '<tr><td colspan="6" class="loading-cell">No high risk IOCs found.</td></tr>';
        return;
    }

    tbody.innerHTML = iocs.map(ioc => `
        <tr>
            <td><span class="ioc-value">${escHtml(ioc.value)}</span></td>
            <td>${typeBadge(ioc.type)}</td>
            <td>${sourceBadge(ioc.source)}</td>
            <td>${scoreCell(ioc.severityScore)}</td>
            <td>${severityBadge(ioc.severity)}</td>
            <td class="desc-cell" title="${escHtml(ioc.rankingReason || '')}">${escHtml(ioc.rankingReason || '—')}</td>
        </tr>`).join('');
}

// ── Ingestion Trigger ─────────────────────────────────────────────────────────
function initIngestButton() {
    const btn = document.getElementById('triggerIngest');
    const modal = document.getElementById('ingestModal');
    const closeBtn = document.getElementById('closeModal');
    const resultDiv = document.getElementById('ingestResult');

    btn.addEventListener('click', async () => {
        modal.classList.add('open');
        resultDiv.innerHTML = `<div class="spinner"></div><p style="text-align:center;color:var(--text2)">Running ingestion pipeline…</p>`;
        btn.disabled = true;

        try {
            const result = await apiFetch(API.INGEST, { method: 'POST' });
            resultDiv.innerHTML = `
                <p style="color:var(--low);font-weight:600;margin-bottom:12px">✓ Ingestion Complete</p>
                <p><strong>Sources processed:</strong> ${result.sourcesProcessed}</p>
                <p><strong>Successful:</strong> ${result.successfulSources}</p>
                <p><strong>Total entries fetched:</strong> ${result.totalEntriesFetched}</p>
                <pre>${JSON.stringify(result.results?.map(r => ({
                    source: r.source,
                    entries: r.totalEntries,
                    status: r.status
                })), null, 2)}</pre>`;
            showToast(`Ingestion complete — ${result.totalEntriesFetched} entries fetched`, 'success');
            // Refresh dashboard after ingestion
            setTimeout(() => loadDashboard(), 1500);
        } catch (e) {
            resultDiv.innerHTML = `
                <p style="color:var(--critical);font-weight:600;margin-bottom:12px">✗ Ingestion Failed</p>
                <p style="color:var(--text2)">Make sure all backend services are running.</p>
                <pre>${escHtml(e.message)}</pre>`;
            showToast('Ingestion failed — check services', 'error');
        } finally {
            btn.disabled = false;
        }
    });

    closeBtn.addEventListener('click', () => modal.classList.remove('open'));
    modal.addEventListener('click', e => { if (e.target === modal) modal.classList.remove('open'); });
}

// ── API Helper ────────────────────────────────────────────────────────────────
async function apiFetch(url, options = {}) {
    const res = await fetch(url, {
        headers: { 'Content-Type': 'application/json', 'Accept': 'application/json' },
        ...options
    });
    if (!res.ok) throw new Error(`HTTP ${res.status}: ${res.statusText}`);
    return res.json();
}

// ── UI Helpers ────────────────────────────────────────────────────────────────
function setText(id, val) {
    const el = document.getElementById(id);
    if (el) el.textContent = val;
}

function setBar(id, pct) {
    const el = document.getElementById(id);
    if (el) el.style.width = pct + '%';
}

function escHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}

function formatDate(dateStr) {
    if (!dateStr) return '—';
    try {
        const d = new Date(dateStr);
        return d.toLocaleDateString() + ' ' + d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    } catch { return dateStr; }
}

function severityBadge(severity) {
    const s = (severity || 'LOW').toUpperCase();
    return `<span class="severity-badge ${s}">${s}</span>`;
}

function typeBadge(type) {
    const t = (type || 'UNKNOWN').toUpperCase();
    const cls = t === 'IP_ADDRESS' ? 'ip' : t === 'DOMAIN' ? 'domain' : 'hostname';
    const label = t === 'IP_ADDRESS' ? 'IP' : t;
    return `<span class="type-badge ${cls}">${label}</span>`;
}

function sourceBadge(source) {
    const s = (source || '').toUpperCase();
    return `<span class="src-badge ${s}">${s}</span>`;
}

function scoreCell(score) {
    const s = score || 0;
    let color = 'var(--low)';
    if (s >= 76) color = 'var(--critical)';
    else if (s >= 51) color = 'var(--high)';
    else if (s >= 26) color = 'var(--medium)';
    return `
    <div class="score-bar-wrap">
        <span class="score-num">${s}</span>
        <div class="score-mini-bar">
            <div class="score-mini-fill" style="width:${s}%;background:${color}"></div>
        </div>
    </div>`;
}

function showToast(msg, type = 'info') {
    const toast = document.getElementById('toast');
    toast.textContent = msg;
    toast.className = `toast show ${type}`;
    clearTimeout(toast._timer);
    toast._timer = setTimeout(() => toast.classList.remove('show'), 3500);
}
