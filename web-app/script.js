
const API_URL = "http://localhost:8080/api/traffic";
const ANALYTICS_URL = `${API_URL}/analytics`;
const TOTAL_DATASET_RECORDS = 6519002;

// Store chart objects so they can be updated without recreating them.
let congestionChart = null;
let hotspotChart = null;
let trafficTrendChart = null;

// Update backend connection status
function updateStatus(connected) {
    const status = document.getElementById("connectionStatus");

    if (!status) return;

    if (connected) {
        status.textContent = "Connected to HBase";
        status.style.color = "green";
    } else {
        status.textContent = "Unable to connect to backend";
        status.style.color = "red";
    }
}

// Escape HTML before displaying backend values
function escapeHTML(value) {
    return String(value ?? "").replace(/[&<>"']/g, function (character) {
        return {
            "&": "&amp;",
            "<": "&lt;",
            ">": "&gt;",
            '"': "&quot;",
            "'": "&#39;"
        }[character];
    });
}

// Handle API responses that may contain an array directly
// or an array inside a "value" property
function extractArray(result) {
    if (Array.isArray(result)) {
        return result;
    }

    if (result && Array.isArray(result.value)) {
        return result.value;
    }

    return [];
}

// Create the visual charts
function initializeCharts() {
    if (typeof Chart === "undefined") {
        console.error("Chart.js could not be loaded.");
        return;
    }

    Chart.defaults.color = "#cbd5e1";
    Chart.defaults.font.family = "Arial";

    // 1. Congestion Distribution Doughnut Chart
    const congestionCanvas = document.getElementById("congestionChart");

    if (congestionCanvas && !congestionChart) {
        congestionChart = new Chart(congestionCanvas, {
            type: "doughnut",
            data: {
                labels: ["HIGH", "MODERATE", "LOW"],
                datasets: [{
                    data: [0, 0, 0],
                    backgroundColor: [
                        "#ef4444",
                        "#f59e0b",
                        "#2dd4bf"
                    ],
                    borderColor: "#1c2b43",
                    borderWidth: 3,
                    hoverOffset: 10
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: {
                    legend: {
                        position: "bottom",
                        labels: {
                            padding: 20,
                            usePointStyle: true
                        }
                    }
                }
            }
        });
    }

    // 2. Top 10 Traffic Hotspots Bar Chart
    const hotspotCanvas = document.getElementById("hotspotChart");

    if (hotspotCanvas && !hotspotChart) {
        hotspotChart = new Chart(hotspotCanvas, {
            type: "bar",
            data: {
                labels: [],
                datasets: [{
                    label: "HIGH Congestion (%)",
                    data: [],
                    backgroundColor: "#2dd4bf",
                    borderRadius: 6,
                    barThickness: 18
                }]
            },
            options: {
                indexAxis: "y",
                responsive: true,
                maintainAspectRatio: false,
                scales: {
                    x: {
                        beginAtZero: true,
                        max: 100,
                        title: {
                            display: true,
                            text: "HIGH Congestion (%)"
                        },
                        grid: {
                            color: "#334155"
                        }
                    },
                    y: {
                        grid: {
                            display: false
                        }
                    }
                },
                plugins: {
                    legend: {
                        display: false
                    }
                }
            }
        });
    }

    // 3. Traffic Condition Analysis Bar Chart
    const trendCanvas = document.getElementById("trafficTrendChart");

    if (trendCanvas && !trafficTrendChart) {
        trafficTrendChart = new Chart(trendCanvas, {
            type: "bar",
            data: {
                labels: [
                    "Improving",
                    "Worsening",
                    "Stable"
                ],
                datasets: [{
                    label: "Number of Sensors",
                    data: [0, 0, 0],
                    backgroundColor: [
                        "#2dd4bf",
                        "#ef4444",
                        "#64748b"
                    ],
                    borderRadius: 8,
                    barThickness: 55
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                scales: {
                    y: {
                        beginAtZero: true,
                        ticks: {
                            precision: 0
                        },
                        grid: {
                            color: "#334155"
                        }
                    },
                    x: {
                        grid: {
                            display: false
                        }
                    }
                },
                plugins: {
                    legend: {
                        display: false
                    }
                }
            }
        });
    }
}

// Update congestion distribution chart
function updateCongestionChart(data) {
    if (!congestionChart) return;

    congestionChart.data.datasets[0].data = [
        Number(data.highCongestionSensors ?? 0),
        Number(data.moderateCongestionSensors ?? 0),
        Number(data.lowCongestionSensors ?? 0)
    ];

    congestionChart.update("none");
}

// Update hotspot chart
function updateHotspotChart(data) {
    if (!hotspotChart) return;

    const sensors = extractArray(data);

    hotspotChart.data.labels = sensors.map(sensor =>
        String(sensor.sensorId)
    );

    hotspotChart.data.datasets[0].data = sensors.map(sensor =>
        Number(sensor.highCongestionPercentage ?? 0)
    );

    hotspotChart.update("none");
}

// Update traffic condition chart
function updateTrafficTrendChart(data) {
    if (!trafficTrendChart) return;

    trafficTrendChart.data.datasets[0].data = [
        Number(data.improvingSensors ?? 0),
        Number(data.worseningSensors ?? 0),
        Number(data.stableSensors ?? 0)
    ];

    trafficTrendChart.update("none");
}

// Display historical congestion records
function displayRecords(data) {
    const container = document.getElementById("records");

    if (!data || data.length === 0) {
        container.innerHTML = "<p>No records found.</p>";
        return;
    }

    let html = `
        <table>
            <thead>
                <tr>
                    <th>Sensor ID</th>
                    <th>Timestamp</th>
                    <th>Date and Time</th>
                    <th>Speed</th>
                    <th>Congestion Level</th>
                </tr>
            </thead>
            <tbody>
    `;

    data.forEach(record => {
        html += `
            <tr>
                <td>${escapeHTML(record.sensor_id)}</td>
                <td>${escapeHTML(record.timestamp)}</td>
                <td>${escapeHTML(record.datetime_utc)}</td>
                <td>${escapeHTML(record.speed)}</td>
                <td>${escapeHTML(record.congestion_level)}</td>
            </tr>
        `;
    });

    html += "</tbody></table>";
    container.innerHTML = html;
}

// Load live congestion overview
async function loadLiveOverview() {
    try {
        const response = await fetch(`${ANALYTICS_URL}/overview`, {
            cache: "no-store"
        });

        if (!response.ok) {
            throw new Error("Unable to retrieve overview");
        }

        const data = await response.json();

        const totalStreamed = Number(data.totalStreamedRecords ?? 0);
        const recordsLeft = Math.max(0, TOTAL_DATASET_RECORDS - totalStreamed);

        document.getElementById("totalStreamed").textContent =
            data.totalStreamedRecords ?? 0;

        const recordsLeftElement = document.getElementById("recordsLeftToStream");
        if (recordsLeftElement) {
            recordsLeftElement.textContent =
                recordsLeft.toLocaleString("en-US");
        }

        document.getElementById("uniqueSensors").textContent =
            data.uniqueSensors ?? 0;

        document.getElementById("highCount").textContent =
            data.highCongestionSensors ?? 0;

        document.getElementById("moderateCount").textContent =
            data.moderateCongestionSensors ?? 0;

        document.getElementById("lowCount").textContent =
            data.lowCongestionSensors ?? 0;

        const lastUpdated = document.getElementById("lastUpdated");

        if (lastUpdated) {
            lastUpdated.textContent = data.lastIngestionTime
                ? new Date(Number(data.lastIngestionTime)).toLocaleString()
                : "No updates yet";
        }

        // Update doughnut chart
        updateCongestionChart(data);

        updateStatus(true);

    } catch (error) {
        console.error("Overview error:", error);
        updateStatus(false);
    }
}

// Load latest sensor observations
async function loadLatestSensors() {
    const container = document.getElementById("latestSensors");

    try {
        const response = await fetch(`${ANALYTICS_URL}/latest`, {
            cache: "no-store"
        });

        if (!response.ok) {
            throw new Error("Unable to retrieve latest sensors");
        }

        const result = await response.json();
        const data = extractArray(result);

        if (data.length === 0) {
            container.innerHTML = `
                <tr>
                    <td colspan="4">No sensor updates available.</td>
                </tr>
            `;
            return;
        }

        let html = "";

        data.forEach(sensor => {
            html += `
                <tr>
                    <td>${escapeHTML(sensor.sensor_id)}</td>
                    <td>${escapeHTML(sensor.datetime_utc)}</td>
                    <td>${escapeHTML(sensor.speed)}</td>
                    <td>${escapeHTML(sensor.congestion_level)}</td>
                </tr>
            `;
        });

        container.innerHTML = html;

    } catch (error) {
        console.error("Latest sensors error:", error);

        container.innerHTML = `
            <tr>
                <td colspan="4">Unable to retrieve latest sensor updates.</td>
            </tr>
        `;
    }
}

// Load traffic hotspots
async function loadTrafficHotspots() {
    const container = document.getElementById("hotspotTable");

    try {
        const response = await fetch(`${ANALYTICS_URL}/hotspots`, {
            cache: "no-store"
        });

        if (!response.ok) {
            throw new Error("Unable to retrieve hotspot data");
        }

        const result = await response.json();
        const data = extractArray(result);

        // Update hotspot chart
        updateHotspotChart(data);

        if (data.length === 0) {
            container.innerHTML = `
                <tr>
                    <td colspan="5">No hotspot data available.</td>
                </tr>
            `;
            return;
        }

        let html = "";

        data.forEach(sensor => {
            html += `
                <tr>
                    <td>${escapeHTML(sensor.sensorId)}</td>
                    <td>${escapeHTML(sensor.totalReadings)}</td>
                    <td>${escapeHTML(sensor.highReadings)}</td>
                    <td>${escapeHTML(sensor.highCongestionPercentage)}%</td>
                    <td>${escapeHTML(
                        Number(sensor.averageSpeed).toFixed(2)
                    )}</td>
                </tr>
            `;
        });

        container.innerHTML = html;

    } catch (error) {
        console.error("Hotspot error:", error);

        container.innerHTML = `
            <tr>
                <td colspan="5">Unable to retrieve hotspot data.</td>
            </tr>
        `;
    }
}

// Load congestion trends and alerts
async function loadTrafficTrends() {
    const container = document.getElementById("trafficAlerts");

    try {
        const response = await fetch(`${ANALYTICS_URL}/trends`, {
            cache: "no-store"
        });

        if (!response.ok) {
            throw new Error("Unable to retrieve traffic trends");
        }

        const data = await response.json();

        // Update trend statistics
        document.getElementById("suddenDrops").textContent =
            data.suddenSpeedDropSensors ?? 0;

        document.getElementById("persistentCongestion").textContent =
            data.persistentCongestionSensors ?? 0;

        document.getElementById("improvingSensors").textContent =
            data.improvingSensors ?? 0;

        document.getElementById("worseningSensors").textContent =
            data.worseningSensors ?? 0;

        document.getElementById("stableSensors").textContent =
            data.stableSensors ?? 0;

        // Update traffic condition chart
        updateTrafficTrendChart(data);

        // Extract alerts safely
        const alerts = extractArray(data.alerts);

        if (alerts.length === 0) {
            container.innerHTML = `
                <tr>
                    <td colspan="6">No traffic alerts detected.</td>
                </tr>
            `;
            return;
        }

        let html = "";

        alerts.forEach(alert => {
            const speedChange = Number(alert.speedChange);
            const previousSpeed = Number(alert.previousSpeed);
            const currentSpeed = Number(alert.currentSpeed);

            html += `
                <tr>
                    <td>${escapeHTML(alert.sensorId)}</td>
                    <td>${escapeHTML(alert.alertType)}</td>
                    <td>${Number.isFinite(previousSpeed)
                        ? previousSpeed.toFixed(2) : "N/A"}</td>
                    <td>${Number.isFinite(currentSpeed)
                        ? currentSpeed.toFixed(2) : "N/A"}</td>
                    <td>${Number.isFinite(speedChange)
                        ? speedChange.toFixed(2) : "N/A"}</td>
                    <td>${escapeHTML(alert.message)}</td>
                </tr>
            `;
        });

        container.innerHTML = html;

    } catch (error) {
        console.error("Traffic trends error:", error);

        container.innerHTML = `
            <tr>
                <td colspan="6">
                    Unable to retrieve traffic trends and alerts.
                </td>
            </tr>
        `;
    }
}

// Load historical congestion records
async function loadCongestion() {
    const level = document.getElementById("congestionLevel").value;
    const container = document.getElementById("records");

    container.innerHTML = "<p>Loading records...</p>";

    try {
        const response = await fetch(
            `${API_URL}/congestion/${encodeURIComponent(level)}`
        );

        if (!response.ok) {
            throw new Error("Unable to retrieve congestion records");
        }

        const result = await response.json();
        displayRecords(extractArray(result));

    } catch (error) {
        console.error("Congestion error:", error);
        container.innerHTML = "<p>Unable to load congestion records.</p>";
    }
}

// Search a historical traffic record
async function searchRecord() {
    const sensorId = document.getElementById("sensorId").value.trim();
    const timestamp = document.getElementById("timestamp").value.trim();
    const container = document.getElementById("searchResult");

    if (!sensorId || !timestamp) {
        container.innerHTML =
            "<p>Please enter both Sensor ID and Timestamp.</p>";
        return;
    }

    container.innerHTML = "<p>Searching HBase...</p>";

    try {
        const response = await fetch(
            `${API_URL}/record/${encodeURIComponent(sensorId)}/${encodeURIComponent(timestamp)}`
        );

        if (!response.ok) {
            if (response.status === 404) {
                container.innerHTML = "<p>No matching record found.</p>";
                return;
            }

            throw new Error("Search request failed");
        }

        const data = await response.json();

        container.innerHTML = `
            <h3>Search Result</h3>
            <p><strong>Sensor ID:</strong> ${escapeHTML(data.sensor_id)}</p>
            <p><strong>Timestamp:</strong> ${escapeHTML(data.timestamp)}</p>
            <p><strong>Date and Time:</strong> ${escapeHTML(data.datetime_utc)}</p>
            <p><strong>Speed:</strong> ${escapeHTML(data.speed)}</p>
            <p><strong>Congestion:</strong> ${escapeHTML(data.congestion_level)}</p>
        `;

    } catch (error) {
        console.error("Search error:", error);
        container.innerHTML = "<p>Unable to search the record.</p>";
    }
}

// Refresh all live dashboard sections
function refreshLiveDashboard() {
    loadLiveOverview();
    loadLatestSensors();
    loadTrafficHotspots();
    loadTrafficTrends();
}

// Start a new replay session when the dashboard opens
async function startAutomaticReplay() {
    try {
        const response = await fetch(`${API_URL}/stream/start`, {
            method: "POST"
        });

        if (!response.ok) {
            throw new Error("Unable to start traffic replay");
        }

        const message = await response.text();
        console.log("Replay status:", message);

        refreshLiveDashboard();

    } catch (error) {
        console.error("Automatic replay error:", error);
    }
}

// Initialize charts and load dashboard
initializeCharts();
refreshLiveDashboard();
loadCongestion();

// Start replay automatically
startAutomaticReplay();

// Automatically refresh live data every 3 seconds
setInterval(refreshLiveDashboard, 3000);


// -------------------- TrafficIQ tabbed interface --------------------
const pageTitles = {
    overview: "Overview",
    live: "Live monitor",
    hotspots: "Congestion hotspots",
    analytics: "Traffic analytics",
    alerts: "Alerts & trends",
    hbase: "HBase capabilities"
};

function activateTab(tabName) {
    document.querySelectorAll(".tab-panel").forEach(panel => {
        panel.classList.toggle("active", panel.id === `tab-${tabName}`);
    });

    document.querySelectorAll(".nav-link").forEach(button => {
        button.classList.toggle("active", button.dataset.tab === tabName);
    });

    const title = document.getElementById("pageTitle");
    if (title) title.textContent = pageTitles[tabName] || "Traffic monitor";

    const sidebar = document.getElementById("sidebar");
    if (sidebar) sidebar.classList.remove("open");

    // Chart.js needs a resize after its previously hidden canvas becomes visible.
    [congestionChart, hotspotChart, trafficTrendChart].forEach(chart => {
        if (chart) chart.resize();
    });
}

document.querySelectorAll(".nav-link[data-tab]").forEach(button => {
    button.addEventListener("click", () => activateTab(button.dataset.tab));
});

const mobileMenuButton = document.getElementById("mobileMenu");
if (mobileMenuButton) {
    mobileMenuButton.addEventListener("click", () => {
        document.getElementById("sidebar").classList.toggle("open");
    });
}

const refreshButton = document.getElementById("refreshButton");
if (refreshButton) {
    refreshButton.addEventListener("click", () => {
        refreshLiveDashboard();
        refreshButton.classList.add("is-refreshing");
        setTimeout(() => refreshButton.classList.remove("is-refreshing"), 650);
    });
}

const todayLabel = document.getElementById("todayLabel");
if (todayLabel) {
    todayLabel.textContent = new Date().toLocaleDateString(undefined, {
        weekday: "short", day: "numeric", month: "short", year: "numeric"
    });
}

// Mirror overview statistics in the Live Monitor tab.
const originalLoadLiveOverview = loadLiveOverview;
loadLiveOverview = async function () {
    await originalLoadLiveOverview();
    const pairs = [
        ["totalStreamed", "liveTotal"],
        ["uniqueSensors", "liveSensors"],
        ["lastUpdated", "liveUpdated"]
    ];
    pairs.forEach(([sourceId, targetId]) => {
        const source = document.getElementById(sourceId);
        const target = document.getElementById(targetId);
        if (source && target) target.textContent = source.textContent;
    });
};

// Update connection indicator styling while retaining existing status behavior.
const originalUpdateStatus = updateStatus;
updateStatus = function (connected) {
    originalUpdateStatus(connected);
    const status = document.getElementById("connectionStatus");
    if (!status) return;
    status.classList.toggle("connected", connected);
    status.classList.toggle("disconnected", !connected);
};

// HBase server-side filter endpoint implemented in the Java backend.
async function loadHighCongestion() {
    const container = document.getElementById("highCongestionResults");
    if (!container) return;
    container.innerHTML = '<p class="muted-text">Running HBase server-side filter...</p>';

    try {
        const response = await fetch(`${ANALYTICS_URL}/high-congestion`, {
            cache: "no-store"
        });
        if (!response.ok) {
            throw new Error(`Filter request failed (${response.status})`);
        }

        const result = await response.json();
        const rows = extractArray(result);

        if (rows.length === 0) {
            container.innerHTML = '<p class="muted-text">No HIGH congestion records were returned.</p>';
            return;
        }

        const columns = ["sensor_id", "sensorId", "timestamp", "speed", "congestion_level", "ingestion_time"];
        const headings = ["Sensor ID", "Timestamp", "Speed", "Congestion", "Ingestion time"];
        let html = `<p class="filter-count">${rows.length.toLocaleString()} matching HIGH congestion records returned by HBase.</p>
            <div class="table-wrap"><table><thead><tr>${headings.map(h => `<th>${h}</th>`).join("")}</tr></thead><tbody>`;

        rows.slice(0, 100).forEach(row => {
            const sensor = row.sensor_id ?? row.sensorId ?? "—";
            const timestamp = row.timestamp ?? "—";
            const speed = row.speed ?? "—";
            const level = row.congestion_level ?? row.congestionLevel ?? "HIGH";
            const ingestion = row.ingestion_time ?? row.ingestionTime ?? "—";
            html += `<tr>
                <td>${escapeHTML(sensor)}</td>
                <td>${escapeHTML(timestamp)}</td>
                <td>${escapeHTML(speed)}</td>
                <td>${escapeHTML(level)}</td>
                <td>${escapeHTML(ingestion)}</td>
            </tr>`;
        });
        html += "</tbody></table></div>";
        if (rows.length > 100) {
            html += `<p class="muted-text">Showing first 100 of ${rows.length.toLocaleString()} matching records.</p>`;
        }
        container.innerHTML = html;
    } catch (error) {
        console.error("HBase HIGH filter error:", error);
        container.innerHTML = `<p class="muted-text">Unable to run the HBase filter. Check that the backend is running and the /analytics/high-congestion endpoint is available.</p>`;
    }
}

// Initialize the icon set after the page markup is available.
if (window.lucide) {
    window.lucide.createIcons();
}

