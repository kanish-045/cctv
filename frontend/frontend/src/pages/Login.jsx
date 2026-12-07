import { useState } from "react";
import api from "../services/api";
import { useNavigate, Link } from "react-router-dom";
import { Shield, Mail, Lock, ShieldAlert, CheckCircle2 } from "lucide-react";

function Login() {
  const navigate = useNavigate();

  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [loading, setLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState("");
  const [successMsg, setSuccessMsg] = useState("");

  const handleLogin = async (e) => {
    e.preventDefault();
    setErrorMsg("");
    setSuccessMsg("");

    if (!email.trim() || !password.trim()) {
      setErrorMsg("Email and password are required.");
      return;
    }

    setLoading(true);

    try {
      const response = await api.post("/api/auth/login", {
        email,
        password,
      });

      if (response.data?.token) {
        localStorage.setItem("token", response.data.token);
        localStorage.setItem("user", JSON.stringify(response.data.user));
        setSuccessMsg("Access Granted. Initializing console...");
        setTimeout(() => {
          navigate("/dashboard");
        }, 800);
      } else {
        setErrorMsg("Invalid security credentials.");
      }
    } catch (err) {
      console.error(err);
      if (err.response?.status === 401) {
        setErrorMsg("Invalid security credentials.");
      } else {
        setErrorMsg("Authentication server unreachable.");
      }
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-wrapper">
      <div className="auth-card">
        {/* Logo and Header */}
        <div className="auth-header">
          <div className="auth-icon-box">
            <Shield size={18} strokeWidth={2} />
          </div>
          <h2 className="auth-title">Sentinel Console</h2>
          <p className="auth-subtitle">CCTV Automated Surveillance &amp; Threat Analysis</p>
        </div>

        {/* Form */}
        <form onSubmit={handleLogin}>
          <div className="auth-form-group">
            <label className="auth-label">Operator Email</label>
            <div className="input-with-icon-wrapper">
              <div className="input-icon-prefix">
                <Mail size={13} />
              </div>
              <input
                type="email"
                className="input-control input-control-with-icon"
                placeholder="operator@sentinel.local"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                disabled={loading || successMsg}
              />
            </div>
          </div>

          <div className="auth-form-group last">
            <label className="auth-label">Security Keycode</label>
            <div className="input-with-icon-wrapper">
              <div className="input-icon-prefix">
                <Lock size={13} />
              </div>
              <input
                type="password"
                className="input-control input-control-with-icon"
                placeholder="••••••••"
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                disabled={loading || successMsg}
              />
            </div>
          </div>

          {/* Feedback Messages */}
          {errorMsg && (
            <div className="auth-feedback error">
              <ShieldAlert size={14} />
              <span>{errorMsg}</span>
            </div>
          )}

          {successMsg && (
            <div className="auth-feedback success">
              <CheckCircle2 size={14} />
              <span>{successMsg}</span>
            </div>
          )}

          <button
            type="submit"
            className="btn-primary btn-full"
            disabled={loading || successMsg}
          >
            {loading ? "Authenticating..." : successMsg ? "Access Granted" : "Secure Log In"}
          </button>
        </form>

        {/* Footer */}
        <div className="auth-footer">
          <span>New Operator? </span>
          <Link to="/register">Establish Account</Link>
        </div>
      </div>
    </div>
  );
}

export default Login;
