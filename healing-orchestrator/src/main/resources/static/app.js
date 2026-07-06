const POLL_MS = 2000;
const MAX_SAFE_SEED = Number.MAX_SAFE_INTEGER;

const state = {
    metadata: [],
    selectedEntity: "",
    activeRun: null,
    polling: null,
    clock: null,
    finalRefreshDone: false,
    initializing: false
};

const els = {
    serviceStatus: document.getElementById("serviceStatus"),
    runForm: document.getElementById("runForm"),
    sanitizeButton: document.getElementById("sanitizeButton"),
    initializeButton: document.getElementById("initializeButton"),
    initializerDialog: document.getElementById("initializerDialog"),
    initializerForm: document.getElementById("initializerForm"),
    initializerCancelButton: document.getElementById("initializerCancelButton"),
    initializerSubmitButton: document.getElementById("initializerSubmitButton"),
    initializerMessage: document.getElementById("initializerMessage"),
    customerCountInput: document.getElementById("customerCountInput"),
    productCountInput: document.getElementById("productCountInput"),
    orderCountInput: document.getElementById("orderCountInput"),
    orderLineCountInput: document.getElementById("orderLineCountInput"),
    seedInput: document.getElementById("seedInput"),
    referenceDateInput: document.getElementById("referenceDateInput"),
    runMessage: document.getElementById("runMessage"),
    runStatus: document.getElementById("runStatus"),
    elapsedTime: document.getElementById("elapsedTime"),
    iterationCount: document.getElementById("iterationCount"),
    sessionId: document.getElementById("sessionId"),
    totalViolations: document.getElementById("totalViolations"),
    blockingViolations: document.getElementById("blockingViolations"),
    fingerprint: document.getElementById("fingerprint"),
    currentWorkItem: document.getElementById("currentWorkItem"),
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

function init() {
    if (!els.referenceDateInput.value) {
        els.referenceDateInput.value = localDateInputValue(new Date());
    }
    els.runForm.addEventListener("submit", startRun);
    els.initializeButton.addEventListener("click", openInitializerDialog);
    els.initializerCancelButton.addEventListener("click", closeInitializerDialog);
    els.initializerDialog.addEventListener("cancel", event => {
        if (state.initializing) {
            event.preventDefault();
        }
    });
    els.initializerForm.addEventListener("submit", initializeRandomDataset);
    els.datasetForm.addEventListener("submit", event => {
        event.preventDefault();
        loadRecords();
    });
    els.entitySelect.addEventListener("change", () => {
        state.selectedEntity = els.entitySelect.value;
        loadRecords();
    });
    loadDashboard();
}

async function loadDashboard() {
    setServiceStatus("Inicializando", "neutral");
    try {
        await Promise.all([loadMetadata(), refreshCurrentRun(), refreshValidation()]);
        await Promise.all([loadRecords(), loadRepairLog()]);
        renderRun();
        setServiceStatus("Conectado", "ok");
        if (state.activeRun && state.activeRun.status === "RUNNING") {
            startPolling();
        }
    } catch (error) {
        setServiceStatus("Error", "error");
        setRunMessage(error.message);
    }
}

async function startRun(event) {
    event.preventDefault();
    els.sanitizeButton.disabled = true;
    els.initializeButton.disabled = true;
    state.finalRefreshDone = false;
    try {
        state.activeRun = await apiFetch("/api/healing/runs", {
            method: "POST",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify({})
        });
        setRunMessage("Run iniciado.");
        renderRun();
        startPolling();
        await refreshAll();
    } catch (error) {
        setRunMessage(error.message);
        els.sanitizeButton.disabled = false;
        els.initializeButton.disabled = false;
    }
}

function openInitializerDialog() {
    setInitializerMessage("", "neutral");
    if (typeof els.initializerDialog.showModal === "function") {
        els.initializerDialog.showModal();
    } else {
        els.initializerDialog.setAttribute("open", "");
    }
}

function closeInitializerDialog() {
    if (state.initializing) {
        return;
    }
    els.initializerDialog.close();
}

async function initializeRandomDataset(event) {
    event.preventDefault();
    setInitializerBusy(true);
    setInitializerMessage("Generando datos.", "neutral");
    try {
        const result = await apiFetch("/api/dashboard/dataset/initializations/random", {
            method: "POST",
            headers: {"Content-Type": "application/json"},
            body: JSON.stringify({
                customerCount: numericInput(els.customerCountInput),
                productCount: numericInput(els.productCountInput),
                orderCount: numericInput(els.orderCountInput),
                orderLineCount: numericInput(els.orderLineCountInput),
                seed: optionalSeedInput(els.seedInput),
                referenceDate: els.referenceDateInput.value || null
            })
        });
        state.activeRun = null;
        state.finalRefreshDone = true;
        renderRun();
        renderInitializationResult(result);
        setRunMessage(initializationSummaryText(result));
        await loadMetadata();
        await Promise.all([refreshValidation(), loadRecords(false), loadRepairLog()]);
    } catch (error) {
        setInitializerMessage(error.message, "error");
        setRunMessage(error.message);
    } finally {
        setInitializerBusy(false);
    }
}

function startPolling() {
    if (!state.polling) {
        state.polling = window.setInterval(refreshAll, POLL_MS);
    }
    if (!state.clock) {
        state.clock = window.setInterval(renderElapsed, 500);
    }
}

function stopPollingIfDone() {
    if (state.activeRun && state.activeRun.status === "RUNNING") {
        return;
    }
    window.clearInterval(state.polling);
    window.clearInterval(state.clock);
    state.polling = null;
    state.clock = null;
}

async function refreshAll() {
    try {
        await refreshCurrentRun();
        await Promise.all([refreshValidation(), loadRecords(false), loadRepairLog()]);
        renderRun();
        setServiceStatus("Conectado", "ok");
        if (state.activeRun && state.activeRun.status !== "RUNNING" && !state.finalRefreshDone) {
            state.finalRefreshDone = true;
            await Promise.all([refreshValidation(), loadRecords(false), loadRepairLog()]);
            renderRun();
        }
        stopPollingIfDone();
    } catch (error) {
        setServiceStatus("Error", "error");
        setRunMessage(error.message);
    }
}

async function refreshCurrentRun() {
    const run = await apiFetch("/api/healing/runs/current");
    state.activeRun = run || null;
}

async function refreshValidation() {
    const [summary, report] = await Promise.all([
        apiFetch("/api/dashboard/validation/summary"),
        apiFetch("/api/dashboard/validation/report")
    ]);
    renderSummary(summary);
    renderErrors(report);
}

async function loadMetadata() {
    state.metadata = await apiFetch("/api/dashboard/dataset/metadata");
    if (!state.metadata.length) {
        els.entitySelect.innerHTML = "";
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

async function loadRecords(showError = true) {
    if (!state.selectedEntity) {
        renderRecords([]);
        return;
    }
    const params = new URLSearchParams();
    const query = els.queryInput.value.trim();
    const limit = els.limitInput.value.trim();
    if (query) {
        params.set("query", query);
    }
    if (limit) {
        params.set("limit", limit);
    }
    try {
        const suffix = params.toString() ? `?${params}` : "";
        const records = await apiFetch(`/api/dashboard/dataset/${encodeURIComponent(state.selectedEntity)}${suffix}`);
        renderRecords(records);
    } catch (error) {
        if (showError) {
            setRunMessage(error.message);
        }
    }
}

async function loadRepairLog() {
    const sessionId = state.activeRun && state.activeRun.sessionId;
    if (!sessionId) {
        renderOperationLogs([]);
        return;
    }
    const log = await apiFetch(`/api/dashboard/repairs/sessions/${encodeURIComponent(sessionId)}/log`);
    renderOperationLogs(log.operations || []);
}

function renderRun() {
    const run = state.activeRun;
    const status = run ? run.status : "IDLE";
    const running = Boolean(run && run.status === "RUNNING");
    els.runStatus.textContent = status;
    els.iterationCount.textContent = run ? String(run.iterations || 0) : "0";
    els.sessionId.textContent = run && run.sessionId ? run.sessionId : "-";
    els.currentWorkItem.textContent = currentWorkItemLabel(run);
    els.sanitizeButton.disabled = running || state.initializing;
    els.initializeButton.disabled = running || state.initializing;
    if (!run) {
        els.elapsedTime.textContent = "00:00:00";
        return;
    }
    renderElapsed();
    if (run.status === "RUNNING") {
        setRunMessage(run.currentEntityType
            ? `${run.currentEntityType} / ${run.currentValidationKind || "-"}`
            : "Preparando sesion.");
    } else if (run.status === "HEALED") {
        setRunMessage("Saneamiento completado: todas las validaciones pasaron.");
    } else if (run.lastError) {
        setRunMessage("Saneamiento finalizado con error. Revisa los logs de operaciones.");
    } else if (run.stopReasons && run.stopReasons.length) {
        setRunMessage(`Saneamiento detenido con estado ${run.status}.`);
    } else {
        setRunMessage("Saneamiento finalizado.");
    }
}

function renderElapsed() {
    const run = state.activeRun;
    if (!run || !run.startedAt) {
        els.elapsedTime.textContent = "00:00:00";
        return;
    }
    const elapsed = run.status === "RUNNING"
        ? Date.now() - new Date(run.startedAt).getTime()
        : run.elapsedMillis;
    els.elapsedTime.textContent = formatDuration(elapsed);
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

function renderInitializationResult(result) {
    const created = result && result.createdCounts ? result.createdCounts : {};
    const warnings = result && result.warnings ? result.warnings : [];
    const summary = result && result.validationSummary ? result.validationSummary : {};
    const seed = result ? result.seed : null;
    const referenceDate = result ? result.referenceDate : null;
    if (seed !== undefined && seed !== null) {
        els.seedInput.value = String(seed);
    }
    if (referenceDate) {
        els.referenceDateInput.value = referenceDate;
    }
    const warningHtml = warnings.length
        ? `<ul class="warning-list">${warnings.map(warning => `<li>${escapeHtml(warning)}</li>`).join("")}</ul>`
        : `<div class="muted small">Sin warnings</div>`;
    els.initializerMessage.className = "initializer-message message-ok";
    els.initializerMessage.innerHTML = `
        <div class="init-result-line">
            <strong>${escapeHtml(countTotal(created))} registros generados</strong>
            <span>${escapeHtml(summary.totalViolations ?? "-")} errores actuales</span>
        </div>
        <div class="pill-list init-counts">
            <span class="pill">Customers: ${escapeHtml(created.customerCount ?? 0)}</span>
            <span class="pill">Products: ${escapeHtml(created.productCount ?? 0)}</span>
            <span class="pill">Orders: ${escapeHtml(created.orderCount ?? 0)}</span>
            <span class="pill">OrderLines: ${escapeHtml(created.orderLineCount ?? 0)}</span>
            <span class="pill">Semilla: ${escapeHtml(seed ?? "-")}</span>
            <span class="pill">Fecha base: ${escapeHtml(referenceDate ?? "-")}</span>
        </div>
        ${warningHtml}
    `;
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

async function apiFetch(path, options = {}) {
    const response = await fetch(path, options);
    if (response.status === 204) {
        return null;
    }
    const contentType = response.headers.get("content-type") || "";
    const body = contentType.includes("application/json") ? await response.json() : await response.text();
    if (!response.ok) {
        const message = typeof body === "object" && body.message ? body.message : response.statusText;
        throw new Error(message);
    }
    return body;
}

function currentWorkItemLabel(run) {
    if (!run || !run.currentWorkItemId) {
        return "-";
    }
    const entity = run.currentEntityType || "-";
    const kind = run.currentValidationKind || "-";
    return `${entity} / ${kind} / ${run.currentWorkItemId}`;
}

function setServiceStatus(text, kind) {
    els.serviceStatus.textContent = text;
    els.serviceStatus.className = `status-pill status-${kind}`;
}

function setRunMessage(message) {
    els.runMessage.textContent = message || "";
}

function setInitializerBusy(initializing) {
    state.initializing = initializing;
    els.initializerSubmitButton.disabled = initializing;
    els.initializerCancelButton.disabled = initializing;
    renderRun();
}

function setInitializerMessage(message, kind) {
    els.initializerMessage.className = `initializer-message message-${kind || "neutral"}`;
    els.initializerMessage.textContent = message || "";
}

function numericInput(input) {
    const value = Number.parseInt(input.value, 10);
    return Number.isFinite(value) ? value : 0;
}

function optionalSeedInput(input) {
    if (!input.value.trim()) {
        return null;
    }
    const value = Number(input.value);
    if (!Number.isSafeInteger(value) || value < 0 || value > MAX_SAFE_SEED) {
        throw new Error(`La semilla debe ser un entero entre 0 y ${MAX_SAFE_SEED}.`);
    }
    return value;
}

function localDateInputValue(date) {
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, "0");
    const day = String(date.getDate()).padStart(2, "0");
    return `${year}-${month}-${day}`;
}

function initializationSummaryText(result) {
    const created = result && result.createdCounts ? result.createdCounts : {};
    const warnings = result && result.warnings ? result.warnings : [];
    return `Inicializacion completada: ${countTotal(created)} registros, ${warnings.length} warnings, semilla ${result.seed}.`;
}

function countTotal(counts) {
    return Number(counts.customerCount || 0)
        + Number(counts.productCount || 0)
        + Number(counts.orderCount || 0)
        + Number(counts.orderLineCount || 0);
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

function formatDuration(milliseconds) {
    const totalSeconds = Math.max(0, Math.floor((milliseconds || 0) / 1000));
    const hours = Math.floor(totalSeconds / 3600);
    const minutes = Math.floor((totalSeconds % 3600) / 60);
    const seconds = totalSeconds % 60;
    return [hours, minutes, seconds].map(value => String(value).padStart(2, "0")).join(":");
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
