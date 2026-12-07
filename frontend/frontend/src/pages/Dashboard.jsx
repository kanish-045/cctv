import { useEffect, useState } from "react";
import api, { AI_URL, getToken, aiApi } from "../services/api";
import Navbar from "../components/Navbar";
import AddCamera from "../components/AddCamera";
import AlertTable from "../components/AlertTable";
import FaceManager from "../components/FaceManager";
import { Video, ShieldCheck, AlertOctagon, RefreshCw, Trash2, Wifi, WifiOff, Volume2 } from "lucide-react";

function Dashboard() {
  const [cameras, setCameras] = useState([]);
  const [alerts, setAlerts] = useState([]);
  const [loading, setLoading] = useState(false);
  const [actionError, setActionError] = useState("");
  const [soundStatus, setSoundStatus] = useState("Monitoring (Normal)");

  const handleTriggerAudioTest = async () => {
    try {
      setSoundStatus("Testing Glass Break...");
      await aiApi.post("/audio/test-event?event=glass_breaking");
      setSoundStatus("Glass Break Triggered!");
      setTimeout(() => {
        setSoundStatus("Monitoring (Normal)");
        loadData();
      }, 2000);
    } catch (err) {
      console.error("Audio test trigger error:", err);
      setActionError("Could not trigger audio test: " + err.message);
      setSoundStatus("Monitoring (Normal)");
    }
  };

  const loadData = async () => {
    setLoading(true);
    setActionError("");
    try {
      const cameraRes = await api.get("/api/cameras");
      const alertRes = await api.get("/api/alerts");
      setCameras(cameraRes.data || []);
      setAlerts(alertRes.data || []);
    } catch (err) {
      console.error("Failed to fetch dashboard data:", err);
      setActionError("Unable to synchronize with security server.");
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
    // Auto-refresh alerts and cameras every 5 seconds for real-time monitoring
    const interval = setInterval(loadData, 5000);
    return () => clearInterval(interval);
  }, []);

  const handleAddCamera = async (cameraName, streamUrl) => {
    setActionError("");
    try {
      await api.post("/api/cameras", {
        cameraName,
        streamUrl,
      });
      loadData();
    } catch (err) {
      console.error("Failed to add camera:", err);
      setActionError(err.response?.data?.message || "Failed to register new camera stream.");
    }
  };

  const handleDeleteCamera = async (cameraId) => {
    if (!window.confirm("Are you sure you want to disconnect this camera stream?")) {
      return;
    }
    setActionError("");
    try {
      // Proactively support camera deletion endpoint if it exists in backend
      await api.delete(`/api/cameras/${cameraId}`);
      loadData();
    } catch (err) {
      console.error("Delete endpoint failed or not supported:", err);
      setActionError("Cannot delete camera: API endpoint not supported or server error.");
    }
  };

  // Derived stats
  const onlineCameras = cameras.filter(
    (cam) => cam.status?.toLowerCase() === "online" || cam.status?.toLowerCase() === "active"
  ).length;
  const criticalAlerts = alerts.filter(
    (alert) => alert.severity?.toLowerCase() === "critical"
  ).length;

  return (
    <div className="dashboard-shell">
      {/* Top Navigation */}
      <Navbar cameraCount={cameras.length} alertCount={criticalAlerts} />

      {/* Main Dashboard Panel */}
      <main className="dashboard-container">
        {/* Compact Metric Cards Row */}
        <section className="stats-grid">
          <div className="stat-card success">
            <div className="stat-card-info">
              <span className="stat-label">Active Feeds</span>
              <span className="stat-value">
                {onlineCameras} / {cameras.length}
              </span>
            </div>
            <div className="stat-icon-wrapper">
              <Video size={14} />
            </div>
          </div>

          <div className="stat-card success">
            <div className="stat-card-info">
              <span className="stat-label">Security Shield</span>
              <span className="stat-value">Operational</span>
            </div>
            <div className="stat-icon-wrapper">
              <ShieldCheck size={14} />
            </div>
          </div>

          <div className="stat-card danger">
            <div className="stat-card-info">
              <span className="stat-label">Critical Alerts</span>
              <span className="stat-value">{criticalAlerts}</span>
            </div>
            <div className="stat-icon-wrapper">
              <AlertOctagon size={14} />
            </div>
          </div>

          <div className="stat-card warning">
            <div className="stat-card-info">
              <span className="stat-label">Acoustic Shield</span>
              <div className="stat-acoustic-row">
                <span className="stat-value stat-value-compact">{soundStatus}</span>
                <button
                  type="button"
                  onClick={handleTriggerAudioTest}
                  className="btn-danger-compact"
                >
                  Test Glass Break
                </button>
              </div>
            </div>
            <div className="stat-icon-wrapper">
              <Volume2 size={14} />
            </div>
          </div>
        </section>

        {/* Global Action Error Message */}
        {actionError && (
          <div className="action-error-banner">
            <div className="action-error-msg">
              <AlertOctagon size={14} />
              <span>{actionError}</span>
            </div>
            <button
              type="button"
              onClick={() => setActionError("")}
              className="btn-dismiss"
            >
              Dismiss
            </button>
          </div>
        )}

        {/* Compact Camera & Authorised Face Management Strip */}
        <section className="management-grid">
          <AddCamera onAdd={handleAddCamera} />
          <FaceManager />
        </section>

        {/* Primary Surveillance Workspace: Large Live Feeds + Threat Log Table */}
        <div className="dashboard-layout">
          {/* Left / Centerpiece: Live Feeds Grid */}
          <section>
            <div className="section-header">
              <h2 className="section-title">
                <Video size={15} />
                <span>Live Surveillance Matrix</span>
              </h2>
              <div className="section-actions">
                <button
                  type="button"
                  className="btn-secondary"
                  onClick={loadData}
                  disabled={loading}
                >
                  <RefreshCw size={12} className={loading ? "spin" : ""} />
                  <span>Sync Feeds</span>
                </button>
              </div>
            </div>

            {cameras.length > 0 ? (
              <div className="camera-grid">
                {cameras.map((camera) => {
                  const isOnline =
                    camera.status?.toLowerCase() === "online" ||
                    camera.status?.toLowerCase() === "active";
                  return (
                    <article key={camera.id} className="camera-card">
                      {/* Video Viewport — Visually Dominant */}
                      <div className="video-viewport">
                        {isOnline ? (
                          <img
                            key={`${camera.id}-live`}
                            src={`${AI_URL}/stream/${camera.id}?token=${getToken()}`}
                            alt="Live surveillance feed"
                            className="video-live-stream"
                          />
                        ) : (
                          <img
                            src="/cctv-feed-placeholder.png"
                            alt="Camera offline"
                            className="video-placeholder-bg"
                            onError={(e) => {
                              e.target.style.display = "none";
                            }}
                          />
                        )}

                        {/* HUD overlays */}
                        <div className="camera-overlay-top">
                          <div className="camera-tag-live">
                            <span className={isOnline ? "square-dot-green" : "square-dot-red"}></span>
                            <span>{isOnline ? "Live" : "Offline"}</span>
                          </div>
                          <span className="camera-timestamp-rec">
                            {new Date().toISOString().slice(0, 19).replace("T", " ")}
                          </span>
                        </div>

                        {!isOnline && (
                          <div className="camera-overlay-center">
                            <span className="camera-static-signal">SIGNAL LOSS</span>
                          </div>
                        )}
                      </div>

                      {/* Card Information */}
                      <div className="camera-card-body">
                        <div className="camera-card-header-row">
                          <span className="camera-card-name">{camera.cameraName}</span>
                          <span className={`camera-status-badge ${isOnline ? "online" : "offline"}`}>
                            {isOnline ? <Wifi size={11} /> : <WifiOff size={11} />}
                            <span>{camera.status || "Unknown"}</span>
                          </span>
                        </div>
                        <span className="camera-card-url">{camera.streamUrl}</span>

                        <div className="camera-card-footer">
                          <span className="camera-id-tag">ID: #{camera.id}</span>
                          <button
                            type="button"
                            onClick={() => handleDeleteCamera(camera.id)}
                            className="btn-disconnect"
                          >
                            <Trash2 size={12} />
                            <span>Disconnect</span>
                          </button>
                        </div>
                      </div>
                    </article>
                  );
                })}
              </div>
            ) : (
              <div className="empty-state">
                <Video size={28} className="empty-state-icon" />
                <h3>No Cameras Connected</h3>
                <p className="empty-state-desc">
                  Expand Connect New CCTV Stream above to link your first IP Webcam or RTSP security feed.
                </p>
              </div>
            )}
          </section>

          {/* Right Side: Security Threat Log Table */}
          <section>
            <div className="section-header">
              <h2 className="section-title">
                <span>Threat Intelligence</span>
              </h2>
            </div>
            <AlertTable alerts={alerts} />
          </section>
        </div>
      </main>
    </div>
  );
}

export default Dashboard;
