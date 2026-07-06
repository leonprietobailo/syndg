const state = {
    databases: [],
    selectedDb: "",
    metadata: [],
    selectedEntity: ""
};

const els = {
    serviceStatus: document.getElementById("serviceStatus"),
    demoMessage: document.getElementById("demoMessage"),
    databaseSelect: document.getElementById("databaseSelect"),
    databaseName: document.getElementById("databaseName"),
    totalViolations: document.getElementById("totalViolations"),
    blockingViolations: document.getElementById("blockingViolations"),
    fingerprint: document.getElementById("fingerprint"),
    summaryGeneratedAt: document.getElementById("summaryGeneratedAt"),
    entityBreakdown: document.getElementById("entityBreakdown"),
    kindBreakdown: document.getElementById("kindBreakdown"),
    severityBreakdown: document.getElementById("severityBreakdown"),
    operationLogBody: document.getElementById("operationLogBody"),
    logCount: document.getElementById("logCount"),
    errorsBody: document.getElementById("errorsBody"),
    errorCount: document.getElementById("errorCount"),
    datasetForm: document.getElementById("datasetForm"),
    entitySelect: document.getElementById("entitySelect"),
    queryInput: document.getElementById("queryInput"),
    limitInput: document.getElementById("limitInput"),
    recordsHead: document.getElementById("recordsHead"),
    recordsBody: document.getElementById("recordsBody"),
    recordCount: document.getElementById("recordCount")
};

document.addEventListener("DOMContentLoaded", init);

async function init() {
    els.databaseSelect.addEventListener("change", () => {
        state.selectedDb = els.databaseSelect.value;
        state.selectedEntity = "";
        updateDbUrl();
        loadDashboardData();
    });
    els.datasetForm.addEventListener("submit", event => {
        event.preventDefault();
        loadRecords();
    });
    els.entitySelect.addEventListener("change", () => {
        state.selectedEntity = els.entitySelect.value;
        loadRecords();
    });
    await loadDashboard();
}

async function loadDashboard() {
    setServiceStatus("Inicializando", "neutral");
    try {
        await loadDatabases();
        await loadDashboardData();
        setServiceStatus("Conectado", "ok");
    } catch (error) {
        setServiceStatus("Error", "error");
        setDemoMessage(error.message);
    }
}

async function loadDatabases() {
    state.databases = await apiFetch("/api/demo/databases");
    const requestedDb = new URLSearchParams(window.location.search).get("db");
    const defaultDb = state.databases.find(database => database.defaultDatabase) || state.databases[0];
    state.selectedDb = requestedDb || (defaultDb ? defaultDb.id : "");
    renderDatabaseOptions();
}

async function loadDashboardData() {
    setDemoMessage("Cargando dataset.");
    await Promise.all([loadMetadata(), refreshValidation(), loadRepairLog()]);
    await loadRecords(false);
    renderDatabaseName();
    renderDatabaseDescription();
    setServiceStatus("Conectado", "ok");
}

async function loadMetadata() {
    state.metadata = await apiFetch(apiPath("/api/demo/dataset/metadata"));
    if (!state.metadata.length) {
        els.entitySelect.innerHTML = "";
        state.selectedEntity = "";
        return;
    }
    if (!state.selectedEntity) {
        state.selectedEntity = state.metadata[0].entityType;
    }
    els.entitySelect.innerHTML = state.metadata
        .map(item => `<option value="${escapeHtml(item.entityType)}">${escapeHtml(item.entityType)}</option>`)
        .join("");
    els.entitySelect.value = state.selectedEntity;
}

async function refreshValidation() {
    const [summary, report] = await Promise.all([
        apiFetch(apiPath("/api/demo/validation/summary")),
        apiFetch(apiPath("/api/demo/validation/report"))
    ]);
    renderSummary(summary);
    renderErrors(report);
}

async function loadRepairLog() {
    const log = await apiFetch(apiPath("/api/demo/repairs/latest/log"));
    renderOperationLogs(log.operations || []);
}

async function loadRecords(showError = true) {
    if (!state.selectedEntity) {
        renderRecords([]);
        return;
    }
    const params = new URLSearchParams();
    params.set("db", state.selectedDb);
    const query = els.queryInput.value.trim();
    const limit = els.limitInput.value.trim();
    if (query) {
        params.set("query", query);
    }
    if (limit) {
        params.set("limit", limit);
    }
    try {
        const records = await apiFetch(
            `/api/demo/dataset/${encodeURIComponent(state.selectedEntity)}?${params}`);
        renderRecords(records);
    } catch (error) {
        if (showError) {
            setDemoMessage(error.message);
            setServiceStatus("Error", "error");
        }
    }
}

function renderDatabaseOptions() {
    els.databaseSelect.innerHTML = state.databases
        .map(database => `<option value="${escapeHtml(database.id)}" title="${escapeHtml(database.description || "")}">${escapeHtml(database.name)}</option>`)
        .join("");
    els.databaseSelect.value = state.selectedDb;
    renderDatabaseName();
    renderDatabaseDescription();
}

function renderDatabaseName() {
    const database = selectedDatabase();
    els.databaseName.textContent = database ? database.name : state.selectedDb || "-";
}

function renderDatabaseDescription() {
    const database = selectedDatabase();
    setDemoMessage(database && database.description
        ? database.description
        : "Sin descripcion configurada para esta base de datos.");
}

function selectedDatabase() {
    return state.databases.find(database => database.id === state.selectedDb);
}

function renderSummary(summary) {
    els.totalViolations.textContent = numberOrDash(summary.totalViolations);
    els.blockingViolations.textContent = numberOrDash(summary.blockingViolations);
    setFingerprint(summary.fingerprint);
    els.summaryGeneratedAt.textContent = summary.generatedAt ? `Actualizado ${formatDate(summary.generatedAt)}` : "";
    renderBreakdown(els.entityBreakdown, summary.totalsByEntityType);
    renderBreakdown(els.kindBreakdown, summary.totalsByValidationKind);
    renderBreakdown(els.severityBreakdown, summary.totalsBySeverity);
}

function setFingerprint(fingerprint) {
    const value = fingerprint || "";
    els.fingerprint.textContent = compactFingerprint(value);
    els.fingerprint.title = value || "-";
}

function renderBreakdown(target, values) {
    const entries = Object.entries(values || {});
    if (!entries.length) {
        target.innerHTML = `<span class="pill">Sin errores</span>`;
        return;
    }
    target.innerHTML = entries
        .sort(([left], [right]) => left.localeCompare(right))
        .map(([key, value]) => `<span class="pill">${escapeHtml(key)}: ${escapeHtml(value)}</span>`)
        .join("");
}

function renderErrors(report) {
    const violations = (report && report.violations) || [];
    els.errorCount.textContent = `${violations.length} errores`;
    if (!violations.length) {
        els.errorsBody.innerHTML = emptyRow(8, "Sin errores actuales");
        return;
    }
    els.errorsBody.innerHTML = violations.map(violation => `
        <tr>
            <td>${escapeHtml(violation.severity)}</td>
            <td>${escapeHtml(violation.entityType)}</td>
            <td>${escapeHtml(violation.entityId)}</td>
            <td>${escapeHtml(violation.ruleId)}</td>
            <td>${escapeHtml(violation.fieldPath)}</td>
            <td>${escapeHtml(violation.currentValue)}</td>
            <td>${escapeHtml(violation.message)}</td>
            <td>${escapeHtml(violation.repairHint)}</td>
        </tr>
    `).join("");
}

function renderOperationLogs(operations) {
    els.logCount.textContent = `${operations.length} operaciones`;
    if (!operations.length) {
        els.operationLogBody.innerHTML = emptyRow(8, "Sin operaciones registradas");
        return;
    }
    els.operationLogBody.innerHTML = operations.slice().reverse().map(operation => `
        <tr>
            <td>${escapeHtml(operation.iterationNumber)}</td>
            <td>${escapeHtml(operation.operationType)}</td>
            <td>${escapeHtml(operation.entityType)}</td>
            <td>${escapeHtml(operation.entityId)}</td>
            <td>${escapeHtml(operation.status)}</td>
            <td class="change-cell">${renderChangeDiff(operation)}</td>
            <td>${escapeHtml(operation.reason)}</td>
            <td>${escapeHtml(operation.errorMessage)}</td>
        </tr>
    `).join("");
}

function renderRecords(records) {
    els.recordCount.textContent = `${records.length} registros`;
    if (!records.length) {
        els.recordsHead.innerHTML = "";
        els.recordsBody.innerHTML = emptyRow(1, "Sin registros");
        return;
    }
    const columns = orderedColumns(records);
    els.recordsHead.innerHTML = `<tr>${columns.map(column => `<th>${escapeHtml(column)}</th>`).join("")}</tr>`;
    els.recordsBody.innerHTML = records.map(record => `
        <tr>${columns.map(column => `<td>${escapeHtml(valueText(record[column]))}</td>`).join("")}</tr>
    `).join("");
}

function orderedColumns(records) {
    const preferred = ["entityType", "id", "version"];
    const all = new Set();
    records.forEach(record => Object.keys(record).forEach(key => all.add(key)));
    const rest = [...all].filter(key => !preferred.includes(key)).sort();
    return preferred.filter(key => all.has(key)).concat(rest);
}

function renderChangeDiff(operation) {
    const before = parseSnapshot(operation.beforeSnapshot);
    const after = parseSnapshot(operation.afterSnapshot);
    if (!before && !after) {
        return `<span class="muted">Sin snapshot</span>`;
    }
    const fields = changedFields(before || {}, after || {});
    if (!fields.length) {
        return `<span class="muted">Sin cambio de campo</span>`;
    }
    return fields.map(field => `
        <div class="change-diff">
            <span class="change-field">${escapeHtml(field)}</span>
            <span class="change-value from-value">${escapeHtml(displayValue(before && before[field]))}</span>
            <span class="change-arrow">-&gt;</span>
            <span class="change-value to-value">${escapeHtml(displayValue(after && after[field]))}</span>
        </div>
    `).join("");
}

function changedFields(before, after) {
    const ignored = new Set(["entityType", "id", "version"]);
    const keys = new Set([...Object.keys(before), ...Object.keys(after)]);
    return [...keys]
        .filter(key => !ignored.has(key))
        .filter(key => JSON.stringify(before[key] ?? null) !== JSON.stringify(after[key] ?? null))
        .sort();
}

function parseSnapshot(snapshot) {
    if (!snapshot) {
        return null;
    }
    if (typeof snapshot === "object") {
        return snapshot;
    }
    try {
        return JSON.parse(snapshot);
    } catch (error) {
        return null;
    }
}

function updateDbUrl() {
    const params = new URLSearchParams(window.location.search);
    params.set("db", state.selectedDb);
    window.history.replaceState(null, "", `${window.location.pathname}?${params}`);
}

function apiPath(path) {
    const params = new URLSearchParams();
    params.set("db", state.selectedDb);
    return `${path}?${params}`;
}

async function apiFetch(path, options = {}) {
    const response = await fetch(path, options);
    const contentType = response.headers.get("content-type") || "";
    const body = contentType.includes("application/json") ? await response.json() : await response.text();
    if (!response.ok) {
        const message = typeof body === "object" && body.message ? body.message : response.statusText;
        throw new Error(message);
    }
    return body;
}

function setServiceStatus(text, kind) {
    els.serviceStatus.textContent = text;
    els.serviceStatus.className = `status-pill status-${kind}`;
}

function setDemoMessage(message) {
    els.demoMessage.textContent = message || "";
}

function numberOrDash(value) {
    return value === undefined || value === null ? "-" : String(value);
}

function compactFingerprint(value) {
    if (!value) {
        return "-";
    }
    return value.length <= 16 ? value : `${value.slice(0, 8)}...${value.slice(-6)}`;
}

function formatDate(value) {
    return new Intl.DateTimeFormat("es-ES", {
        hour: "2-digit",
        minute: "2-digit",
        second: "2-digit"
    }).format(new Date(value));
}

function valueText(value) {
    if (value === null || value === undefined) {
        return "";
    }
    if (typeof value === "object") {
        return JSON.stringify(value);
    }
    return String(value);
}

function displayValue(value) {
    const text = valueText(value);
    return text === "" ? "(vacio)" : text;
}

function escapeHtml(value) {
    return valueText(value)
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#039;");
}

function emptyRow(colspan, message) {
    return `<tr class="empty-row"><td colspan="${colspan}">${escapeHtml(message)}</td></tr>`;
}
