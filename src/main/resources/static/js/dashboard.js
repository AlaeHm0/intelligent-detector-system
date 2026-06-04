/* Intelligent Detector System — dashboard client.
 * Loads an initial snapshot over REST, then live-updates via STOMP/WebSocket. */
(function () {
    "use strict";

    const API = "/api/v1";
    const MAX_ROWS = 20;
    const MAX_POINTS = 20;

    // Client-side state, keyed by room code.
    const state = {
        rooms: {},          // code -> latest room/analysis fields
        series: {},         // code -> [{label, current, predicted}]
        selectedRoom: null,
    };

    const grid = document.getElementById("rooms-grid");
    const tbody = document.getElementById("reports-body");
    const roomSelect = document.getElementById("room-select");
    const alertBanner = document.getElementById("alert-banner");
    const connDot = document.getElementById("conn-dot");
    const connText = document.getElementById("conn-text");

    // ── Rendering ────────────────────────────────────────────────────────────

    function fmtTemp(v) { return (v === null || v === undefined) ? "—" : v.toFixed(1) + "°C"; }
    function fmtPct(v) { return (v === null || v === undefined) ? "—" : Math.round(v * 100) + "%"; }
    function fmtTime(iso) { return iso ? new Date(iso).toLocaleTimeString() : "—"; }
    function esc(s) { return (s == null ? "" : String(s)).replace(/[<>&]/g, c => ({ "<": "&lt;", ">": "&gt;", "&": "&amp;" }[c])); }

    function renderTiles() {
        const codes = Object.keys(state.rooms).sort();
        grid.innerHTML = codes.map(code => {
            const r = state.rooms[code];
            const status = r.status || "NONE";
            return `
                <div class="room-card status-${status}" data-code="${esc(code)}">
                    <div class="room-top">
                        <span class="room-name">${esc(r.roomName || code)}</span>
                        <span class="badge badge-${status}">${status === "NONE" ? "NO DATA" : status}</span>
                    </div>
                    <div class="room-code">${esc(code)}${r.floor != null ? " · floor " + r.floor : ""}</div>
                    <div class="room-temp">${fmtTemp(r.currentTemp)}</div>
                    <div class="room-pred">next ≈ ${fmtTemp(r.predictedTemp)} · conf ${fmtPct(r.confidence)}</div>
                    <div class="room-cause">${esc(r.cause || "")}</div>
                </div>`;
        }).join("");
    }

    function renderTable(list) {
        tbody.innerHTML = list.map(rowHtml).join("");
    }

    function rowHtml(a) {
        const status = a.status || "NONE";
        return `
            <tr>
                <td>${esc(a.roomName || a.roomCode)}</td>
                <td>${fmtTemp(a.currentTemp)}</td>
                <td>${fmtTemp(a.predictedTemp)}</td>
                <td><span class="badge badge-${status}">${status}</span></td>
                <td>${esc(a.cause)}</td>
                <td>${fmtPct(a.confidence)}</td>
                <td>${fmtTime(a.createdAt)}</td>
            </tr>`;
    }

    function prependRow(a) {
        tbody.insertAdjacentHTML("afterbegin", rowHtml(a));
        while (tbody.rows.length > MAX_ROWS) tbody.deleteRow(tbody.rows.length - 1);
    }

    function flashTile(code) {
        const card = grid.querySelector(`.room-card[data-code="${CSS.escape(code)}"]`);
        if (card) { card.classList.remove("flash"); void card.offsetWidth; card.classList.add("flash"); }
    }

    function showAlert(a) {
        alertBanner.textContent = `🔥 DANGER — ${a.roomName || a.roomCode} at ${fmtTemp(a.currentTemp)} ` +
            `(predicted ${fmtTemp(a.predictedTemp)}). ${a.cause || ""}`;
        alertBanner.classList.remove("hidden");
    }

    // ── Trend chart ──────────────────────────────────────────────────────────

    let chart;
    function initChart() {
        const ctx = document.getElementById("trend-chart").getContext("2d");
        chart = new Chart(ctx, {
            type: "line",
            data: { labels: [], datasets: [
                { label: "Current °C", data: [], borderColor: "#6b6f8c", backgroundColor: "rgba(107,111,140,.1)", tension: 0.3 },
                { label: "Predicted °C", data: [], borderColor: "#d6453d", borderDash: [6, 4], tension: 0.3 },
            ] },
            options: { responsive: true, animation: false,
                scales: { y: { title: { display: true, text: "°C" } } },
                plugins: { legend: { position: "bottom" } } },
        });
    }

    function redrawChart() {
        const s = state.series[state.selectedRoom] || [];
        chart.data.labels = s.map(p => p.label);
        chart.data.datasets[0].data = s.map(p => p.current);
        chart.data.datasets[1].data = s.map(p => p.predicted);
        chart.update();
    }

    function pushSeries(a) {
        const code = a.roomCode;
        const arr = state.series[code] || (state.series[code] = []);
        arr.push({ label: fmtTime(a.createdAt), current: a.currentTemp, predicted: a.predictedTemp });
        while (arr.length > MAX_POINTS) arr.shift();
        if (code === state.selectedRoom) redrawChart();
    }

    function populateRoomSelect() {
        const codes = Object.keys(state.rooms).sort();
        roomSelect.innerHTML = codes.map(c => `<option value="${esc(c)}">${esc(state.rooms[c].roomName || c)}</option>`).join("");
        if (!state.selectedRoom && codes.length) state.selectedRoom = codes[0];
        if (state.selectedRoom) roomSelect.value = state.selectedRoom;
    }

    roomSelect.addEventListener("change", () => { state.selectedRoom = roomSelect.value; redrawChart(); });

    // ── Data loading ─────────────────────────────────────────────────────────

    async function loadSnapshot() {
        const rooms = await (await fetch(`${API}/dashboard/rooms`)).json();
        rooms.forEach(r => { state.rooms[r.roomCode] = r; });
        renderTiles();
        populateRoomSelect();

        const latest = await (await fetch(`${API}/analyses/latest?limit=${MAX_ROWS}`)).json();
        renderTable(latest);
    }

    function applyAnalysis(a) {
        const prev = state.rooms[a.roomCode] || {};
        state.rooms[a.roomCode] = {
            roomCode: a.roomCode,
            roomName: a.roomName || prev.roomName,
            floor: prev.floor,
            currentTemp: a.currentTemp,
            predictedTemp: a.predictedTemp,
            status: a.status,
            cause: a.cause,
            confidence: a.confidence,
            updatedAt: a.createdAt,
        };
        renderTiles();
        flashTile(a.roomCode);
        prependRow(a);
        pushSeries(a);
        if (!state.selectedRoom) { state.selectedRoom = a.roomCode; populateRoomSelect(); }
    }

    // ── WebSocket (STOMP over SockJS) ────────────────────────────────────────

    function connect() {
        const client = new StompJs.Client({
            webSocketFactory: () => new SockJS("/ws"),
            reconnectDelay: 3000,
            onConnect: () => {
                connDot.className = "dot dot-on";
                connText.textContent = "live";
                client.subscribe("/topic/rooms", msg => applyAnalysis(JSON.parse(msg.body)));
                client.subscribe("/topic/alerts", msg => showAlert(JSON.parse(msg.body)));
            },
            onWebSocketClose: () => {
                connDot.className = "dot dot-off";
                connText.textContent = "reconnecting…";
            },
        });
        client.activate();
    }

    // ── Boot ─────────────────────────────────────────────────────────────────

    initChart();
    loadSnapshot().catch(err => console.error("snapshot load failed", err));
    connect();
})();
