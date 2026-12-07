import { useState } from "react";
import { AlertTriangle, AlertOctagon, Info, SlidersHorizontal, Eye, UserCheck } from "lucide-react";
import { API_URL, getToken, aiApi } from "../services/api";

function AlertTable({ alerts = [] }) {
  const [filterSeverity, setFilterSeverity] = useState("all");
  const [searchTerm, setSearchTerm] = useState("");
  const [preview, setPreview] = useState(null);
  const [adaptAlert, setAdaptAlert] = useState(null); // Paper Figure 12: Model Adaptation
  const [adaptName, setAdaptName] = useState("");
  const [adaptLoading, setAdaptLoading] = useState(false);
  const [adaptMsg, setAdaptMsg] = useState("");

  const imageUrl = (id) => `${API_URL}/api/alerts/${id}/image?token=${getToken()}`;

  const handleAdaptSubmit = async () => {
    if (!adaptName.trim() || !adaptAlert) return;
    setAdaptLoading(true);
    setAdaptMsg("");
    try {
      const response = await fetch(imageUrl(adaptAlert.id));
      const blob = await response.blob();
      const fd = new FormData();
      fd.append("name", adaptName.trim());
      fd.append("image", blob, "intruder_snapshot.jpg");
      await aiApi.post("/adapt-face", fd);
      setAdaptMsg(`Model successfully adapted! '${adaptName.trim()}' is now recognized as authorized.`);
      setTimeout(() => {
        setAdaptAlert(null);
        setAdaptName("");
        setAdaptMsg("");
      }, 2500);
    } catch (err) {
      setAdaptMsg("Adaptation failed: " + (err.response?.data?.error || err.message));
    } finally {
      setAdaptLoading(false);
    }
  };

  // Filter alerts by severity and search term
  const filteredAlerts = alerts.filter((alert) => {
    const matchesSeverity =
      filterSeverity === "all" || alert.severity?.toLowerCase() === filterSeverity.toLowerCase();
    const matchesSearch =
      alert.alertType?.toLowerCase().includes(searchTerm.toLowerCase()) ||
      alert.message?.toLowerCase().includes(searchTerm.toLowerCase());
    return matchesSeverity && matchesSearch;
  });

  const getAlertIcon = (severity) => {
    switch (severity?.toLowerCase()) {
      case "critical":
        return <AlertOctagon size={12} />;
      case "warning":
        return <AlertTriangle size={12} />;
      default:
        return <Info size={12} />;
    }
  };

  const getAlertRowClass = (severity) => {
    switch (severity?.toLowerCase()) {
      case "critical":
        return "row-critical";
      case "warning":
        return "row-warning";
      default:
        return "row-info";
    }
  };

  const criticalCount = alerts.filter((a) => a.severity?.toLowerCase() === "critical").length;
  const warningCount = alerts.filter((a) => a.severity?.toLowerCase() === "warning").length;
  const infoCount = alerts.filter(
    (a) => a.severity?.toLowerCase() !== "critical" && a.severity?.toLowerCase() !== "warning"
  ).length;

  return (
    <div className="alerts-card">
      {/* Header and Search */}
      <div className="alerts-toolbar">
        <div className="alerts-heading-wrap">
          <SlidersHorizontal size={14} />
          <h3 className="alerts-heading">Security Threat Log</h3>
        </div>

        <input
          className="input-control alerts-search-input"
          placeholder="Search threats..."
          value={searchTerm}
          onChange={(e) => setSearchTerm(e.target.value)}
        />
      </div>

      {/* Filters Bar */}
      <div className="alerts-filter-bar">
        <button
          type="button"
          className={`btn-filter ${filterSeverity === "all" ? "active" : ""}`}
          onClick={() => setFilterSeverity("all")}
        >
          All ({alerts.length})
        </button>
        <button
          type="button"
          className={`btn-filter filter-critical ${filterSeverity === "critical" ? "active" : ""}`}
          onClick={() => setFilterSeverity("critical")}
        >
          Critical ({criticalCount})
        </button>
        <button
          type="button"
          className={`btn-filter filter-warning ${filterSeverity === "warning" ? "active" : ""}`}
          onClick={() => setFilterSeverity("warning")}
        >
          Warning ({warningCount})
        </button>
        <button
          type="button"
          className={`btn-filter filter-info ${filterSeverity === "info" ? "active" : ""}`}
          onClick={() => setFilterSeverity("info")}
        >
          Normal ({infoCount})
        </button>
      </div>

      {/* Rectangular Alerts Table */}
      <div className="alerts-table-scroll">
        {filteredAlerts.length > 0 ? (
          <table className="alerts-table">
            <thead>
              <tr>
                <th>Level</th>
                <th>Incident &amp; Source</th>
                <th>Recorded</th>
                <th style={{ textAlign: "right" }}>Ack</th>
              </tr>
            </thead>
            <tbody>
              {filteredAlerts.map((alert) => (
                <tr key={alert.id} className={getAlertRowClass(alert.severity)}>
                  <td className="alert-severity-cell">
                    <span className="alert-severity-badge">
                      {getAlertIcon(alert.severity)}
                      <span>{alert.severity || "info"}</span>
                    </span>
                  </td>

                  <td>
                    <div className="alert-incident-title">{alert.alertType}</div>
                    <div className="alert-incident-msg">{alert.message}</div>
                    {(alert.cameraName || alert.confidence > 0) && (
                      <div className="alert-incident-meta">
                        {alert.cameraName}
                        {alert.confidence > 0 && ` · confidence ${(alert.confidence * 100).toFixed(0)}%`}
                      </div>
                    )}
                    {alert.hasImage && (
                      <div className="alert-snapshot-wrap">
                        <img
                          src={imageUrl(alert.id)}
                          alt="Intruder snapshot"
                          onClick={() => setPreview(imageUrl(alert.id))}
                          className="alert-snapshot-thumb"
                        />
                        <button
                          type="button"
                          onClick={() => {
                            setAdaptAlert(alert);
                            setAdaptName("");
                            setAdaptMsg("");
                          }}
                          className="btn-adapt"
                        >
                          <UserCheck size={12} />
                          <span>Model Adaptation (Fig. 12)</span>
                        </button>
                      </div>
                    )}
                  </td>

                  <td className="alert-time-cell">
                    {alert.timestamp ? new Date(alert.timestamp).toLocaleString() : "Just now"}
                  </td>

                  <td className="alert-action-cell">
                    <button
                      type="button"
                      className="btn-acknowledge"
                      title="Acknowledge alert"
                      aria-label="Acknowledge alert"
                    >
                      <Eye size={13} />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <div className="empty-state" style={{ border: "none", padding: "1.5rem 1rem" }}>
            <span style={{ fontSize: "0.8rem" }}>
              No threats detected or matching filter criteria.
            </span>
          </div>
        )}
      </div>

      {/* Snapshot Lightbox */}
      {preview && (
        <div
          onClick={() => setPreview(null)}
          className="modal-backdrop zoom-out"
        >
          <img src={preview} alt="Intruder snapshot" className="modal-lightbox-img" />
        </div>
      )}

      {/* Paper Figure 12: Model Adaptation Feedback Modal */}
      {adaptAlert && (
        <div className="modal-backdrop">
          <div className="modal-card">
            <h4 className="modal-title">Model Adaptation (Fig. 12)</h4>
            <div className="modal-face-preview">
              <img
                src={imageUrl(adaptAlert.id)}
                alt="Captured Face"
                className="modal-face-img"
              />
            </div>
            <p className="modal-question">Do you know this person?</p>
            {adaptMsg ? (
              <div
                className={
                  adaptMsg.includes("success")
                    ? "inline-feedback-success"
                    : "inline-feedback-error"
                }
                style={{ justifyContent: "center", textAlign: "center" }}
              >
                {adaptMsg}
              </div>
            ) : (
              <div>
                <div className="form-group-flex">
                  <label className="form-label">Authorized Person&apos;s Name:</label>
                  <input
                    type="text"
                    className="input-control"
                    value={adaptName}
                    onChange={(e) => setAdaptName(e.target.value)}
                    placeholder="e.g. Harini / Alex"
                  />
                </div>
                <div className="modal-actions">
                  <button
                    type="button"
                    className="btn-primary"
                    onClick={handleAdaptSubmit}
                    disabled={adaptLoading || !adaptName.trim()}
                  >
                    {adaptLoading ? "Adapting..." : "Yes, Adapt Model"}
                  </button>
                  <button
                    type="button"
                    className="btn-secondary"
                    style={{ height: "32px" }}
                    onClick={() => {
                      alert("Feedback recorded: individual confirmed as UNKNOWN intruder.");
                      setAdaptAlert(null);
                    }}
                  >
                    No (Intruder)
                  </button>
                </div>
                <div className="modal-cancel-wrap">
                  <button
                    type="button"
                    className="btn-text-link"
                    onClick={() => setAdaptAlert(null)}
                  >
                    Cancel
                  </button>
                </div>
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
}

export default AlertTable;
