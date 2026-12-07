import { useState } from "react";
import { Plus, Video, Info } from "lucide-react";

function AddCamera({ onAdd }) {
  const [cameraName, setCameraName] = useState("");
  const [streamUrl, setStreamUrl] = useState("");
  const [isOpen, setIsOpen] = useState(false);
  const [error, setError] = useState("");

  const handleSubmit = (e) => {
    e.preventDefault();
    setError("");

    if (!cameraName.trim()) {
      setError("Camera name is required.");
      return;
    }
    if (!streamUrl.trim()) {
      setError("Stream URL is required.");
      return;
    }

    // Basic URL format validation
    const v = streamUrl.trim().toLowerCase();
    const ok = /^(https?|rtsp):\/\//.test(v) || /^\d{1,2}$/.test(v) || /^sample:[\w.-]+$/.test(v);
    if (!ok) {
      setError("Use http(s)://..., rtsp://..., a webcam number like 0, or sample:video.mp4");
      return;
    }

    onAdd(cameraName.trim(), streamUrl.trim());
    setCameraName("");
    setStreamUrl("");
    setIsOpen(false);
  };

  return (
    <div className="collapsible-panel">
      {/* Header / Accordion trigger */}
      <button
        type="button"
        onClick={() => setIsOpen(!isOpen)}
        className="collapsible-trigger"
      >
        <div className="collapsible-trigger-left">
          <div className="collapsible-icon-box">
            <Video size={14} />
          </div>
          <div>
            <h3 className="collapsible-title">Connect New CCTV Stream</h3>
            <p className="collapsible-subtitle">
              Register an IP webcam, RTSP feed, or sample video stream.
            </p>
          </div>
        </div>
        <div className={`collapsible-toggle-indicator ${isOpen ? "open" : ""}`}>
          <Plus size={13} />
        </div>
      </button>

      {/* Form content (collapsible) */}
      {isOpen && (
        <form onSubmit={handleSubmit} className="collapsible-body">
          <div className="add-camera-form-grid">
            {/* Camera Name Input */}
            <div className="form-group-flex">
              <label className="form-label">Camera Label</label>
              <div className="input-with-icon-wrapper">
                <div className="input-icon-prefix">
                  <Video size={13} />
                </div>
                <input
                  className="input-control input-control-with-icon"
                  placeholder="e.g. Front Gate, Lobby West"
                  value={cameraName}
                  onChange={(e) => setCameraName(e.target.value)}
                />
              </div>
            </div>

            {/* Stream URL Input */}
            <div className="form-group-flex">
              <label className="form-label">
                <span>Stream URL</span>
                <span
                  title="http(s):// or rtsp:// stream, 0 = laptop webcam of the PC running the AI service, sample:file.mp4 = demo video from python/samples/"
                  style={{ cursor: "help", display: "inline-flex" }}
                >
                  <Info size={12} />
                </span>
              </label>
              <div className="input-with-icon-wrapper">
                <div className="input-icon-prefix">
                  <Info size={13} />
                </div>
                <input
                  className="input-control input-control-with-icon"
                  placeholder="http://192.168.1.100:8080/video | 0 | sample:demo.mp4"
                  value={streamUrl}
                  onChange={(e) => setStreamUrl(e.target.value)}
                />
              </div>
            </div>

            {/* Submit Button */}
            <div>
              <button type="submit" className="btn-primary">
                <Plus size={14} />
                <span>Connect</span>
              </button>
            </div>
          </div>

          {/* Error Message */}
          {error && (
            <div className="inline-feedback-error">
              <Info size={13} />
              <span>{error}</span>
            </div>
          )}
        </form>
      )}
    </div>
  );
}

export default AddCamera;
