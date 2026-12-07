import { useState } from "react";
import api from "../services/api";
import { useNavigate, Link } from "react-router-dom";
import { User, Mail, Phone, Lock, ShieldAlert, CheckCircle2, UserPlus } from "lucide-react";

function Register() {
  const navigate = useNavigate();

  const [user, setUser] = useState({
    name: "",
    email: "",
    phone: "",
    password: "",
  });

  const [loading, setLoading] = useState(false);
  const [errorMsg, setErrorMsg] = useState("");
  const [successMsg, setSuccessMsg] = useState("");

  const handleRegister = async (e) => {
    e.preventDefault();
    setErrorMsg("");
    setSuccessMsg("");

    // Validation checks
    if (!user.name.trim() || !user.email.trim() || !user.phone.trim() || !user.password.trim()) {
      setErrorMsg("All fields are required to establish an operator identity.");
      return;
    }

    if (user.password.length < 6) {
      setErrorMsg("Security passcode must be at least 6 characters long.");
      return;
    }

    setLoading(true);

    try {
      await api.post("/api/auth/register", user);
      setSuccessMsg("Operator identity registered successfully! Redirecting...");
      setTimeout(() => {
        navigate("/");
      }, 1500);
    } catch (err) {
      console.error(err);
      setErrorMsg(err.response?.data?.message || "Registration failed. Please try again.");
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-wrapper">
      <div className="auth-card auth-card-register">
        {/* Header */}
        <div className="auth-header">
          <div className="auth-icon-box">
            <UserPlus size={18} strokeWidth={2} />
          </div>
          <h2 className="auth-title">Register Identity</h2>
          <p className="auth-subtitle">Add a new operator credential to the security system</p>
        </div>

        {/* Form */}
        <form onSubmit={handleRegister}>
          <div className="auth-form-group">
            <label className="auth-label">Full Name</label>
            <div className="input-with-icon-wrapper">
              <div className="input-icon-prefix">
                <User size={13} />
              </div>
              <input
                type="text"
                className="input-control input-control-with-icon"
                placeholder="operator name"
                value={user.name}
                onChange={(e) => setUser({ ...user, name: e.target.value })}
                disabled={loading || successMsg}
              />
            </div>
          </div>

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
                value={user.email}
                onChange={(e) => setUser({ ...user, email: e.target.value })}
                disabled={loading || successMsg}
              />
            </div>
          </div>

          <div className="auth-form-group">
            <label className="auth-label">Contact Phone</label>
            <div className="input-with-icon-wrapper">
              <div className="input-icon-prefix">
                <Phone size={13} />
              </div>
              <input
                type="text"
                className="input-control input-control-with-icon"
                placeholder="phone number"
                value={user.phone}
                onChange={(e) => setUser({ ...user, phone: e.target.value })}
                disabled={loading || successMsg}
              />
            </div>
          </div>

          <div className="auth-form-group last">
            <label className="auth-label">Security Keycode (Password)</label>
            <div className="input-with-icon-wrapper">
              <div className="input-icon-prefix">
                <Lock size={13} />
              </div>
              <input
                type="password"
                className="input-control input-control-with-icon"
                placeholder="Min. 6 characters"
                value={user.password}
                onChange={(e) => setUser({ ...user, password: e.target.value })}
                disabled={loading || successMsg}
              />
            </div>
          </div>

          {/* Messages */}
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
            {loading ? "Registering..." : successMsg ? "Identity Created" : "Create Operator Identity"}
          </button>
        </form>

        {/* Footer */}
        <div className="auth-footer">
          <span>Already registered? </span>
          <Link to="/">Sign In Console</Link>
        </div>
      </div>
    </div>
  );
}

export default Register;
