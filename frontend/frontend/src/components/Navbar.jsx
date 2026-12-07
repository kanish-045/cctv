import { useNavigate } from "react-router-dom";
import { Shield, LogOut, Video, Bell, LayoutDashboard } from "lucide-react";
import { logout } from "../services/api";

function Navbar({ cameraCount = 0, alertCount = 0 }) {
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate("/");
  };

  return (
    <header className="navbar-header">
      {/* Brand logo, active page indicator & status */}
      <div className="navbar-left">
        <div className="navbar-brand">
          <div className="navbar-logo-box">
            <Shield size={15} strokeWidth={2.2} />
          </div>
          <div className="navbar-title-wrap">
            <h2 className="navbar-title">
              SENTINEL <span className="navbar-title-accent">CCTV</span>
            </h2>
            <span className="navbar-live-status">
              <span className="square-dot-green"></span>
              <span>System Live</span>
            </span>
          </div>
        </div>

        <nav className="navbar-nav" aria-label="Primary Navigation">
          <span className="navbar-nav-item" aria-current="page">
            <LayoutDashboard size={13} />
            <span>Surveillance Console</span>
          </span>
        </nav>
      </div>

      {/* Metrics & Logout Actions */}
      <div className="navbar-right">
        <div className="navbar-metrics">
          <div className="navbar-metric-box">
            <Video size={13} />
            <span>Cameras:</span>
            <strong>{cameraCount}</strong>
          </div>

          <div className={`navbar-metric-box ${alertCount > 0 ? "has-alerts" : ""}`}>
            <Bell size={13} />
            <span>Alerts:</span>
            <strong>{alertCount}</strong>
          </div>
        </div>

        <div className="navbar-divider" />

        <button type="button" onClick={handleLogout} className="btn-nav-logout">
          <LogOut size={13} />
          <span>Logout</span>
        </button>
      </div>
    </header>
  );
}

export default Navbar;
