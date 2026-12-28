import { useState } from "react";

export default function AuthView({ onAuth, error, setError }) {
  const [mode, setMode] = useState("login");
  const [form, setForm] = useState({ fullName: "", email: "", password: "" });
  const [busy, setBusy] = useState(false);

  async function handleSubmit(e) {
    e.preventDefault();
    setBusy(true);
    try {
      await onAuth(mode, form);
      setForm({ fullName: "", email: "", password: "" });
    } finally {
      setBusy(false);
    }
  }

  function fillDemo(email, password) {
    setError("");
    setMode("login");
    setForm({ fullName: "", email, password });
  }

  return (
    <div className="auth-page">
      <div className="auth-hero">
        <div className="auth-brand">
          <span className="brand-mark">✦</span>
          <span>SupportFlow AI</span>
        </div>

        <div>
          <h1>Smart support tickets with human-in-the-loop AI.</h1>
          <p>
            Manage customer issues, collaborate across agents and supervisors, and
            approve AI-drafted triage decisions with a full audit trail.
          </p>
          <div className="hero-points">
            <div className="hero-point"><span>⚡</span> Instant AI category, urgency & draft replies</div>
            <div className="hero-point"><span>🛡️</span> Agents review, edit, accept, or reject every draft</div>
            <div className="hero-point"><span>📊</span> Live supervisor metrics & ticket ageing view</div>
          </div>
        </div>

        <div className="small" style={{ opacity: 0.78 }}>
          Spring Boot · MySQL · React + Vite
        </div>
      </div>

      <div className="auth-form-side">
        <div className="auth-card">
          <h2 style={{ fontSize: "1.45rem" }}>
            {mode === "login" ? "Welcome back" : "Create your account"}
          </h2>
          <p className="muted small" style={{ marginTop: 4, marginBottom: 18 }}>
            {mode === "login"
              ? "Sign in to access your support workspace."
              : "Register as a customer to submit and track tickets."}
          </p>

          {error && <div className="alert-error">{error}</div>}

          <form onSubmit={handleSubmit} style={{ display: "grid", gap: 12 }}>
            {mode === "register" && (
              <div>
                <label>Full Name</label>
                <input
                  required
                  placeholder="Alex Sharma"
                  value={form.fullName}
                  onChange={(e) => setForm({ ...form, fullName: e.target.value })}
                />
              </div>
            )}
            <div>
              <label>Email</label>
              <input
                type="email"
                required
                placeholder="you@example.com"
                value={form.email}
                onChange={(e) => setForm({ ...form, email: e.target.value })}
              />
            </div>
            <div>
              <label>Password</label>
              <input
                type="password"
                required
                minLength={mode === "register" ? 6 : 1}
                placeholder="••••••••"
                value={form.password}
                onChange={(e) => setForm({ ...form, password: e.target.value })}
              />
            </div>

            <button className="btn-primary" type="submit" disabled={busy} style={{ marginTop: 4 }}>
              {busy ? "Please wait..." : mode === "login" ? "Sign In" : "Create Account"}
            </button>

            <button
              type="button"
              className="btn-ghost"
              onClick={() => {
                setError("");
                setMode(mode === "login" ? "register" : "login");
              }}
            >
              {mode === "login" ? "Need a customer account? Register" : "Already have an account? Sign In"}
            </button>
          </form>

          <div className="demo-box">
            <div className="xs muted" style={{ fontWeight: 700, textTransform: "uppercase" }}>
              Quick Demo Fill
            </div>
            <div className="demo-grid">
              <button
                type="button"
                className="demo-btn"
                onClick={() => fillDemo("agent@support.local", "Agent@123")}
              >
                <span style={{ color: "var(--primary)", fontWeight: 700 }}>Agent</span>
                <span className="xs muted">agent@support.local</span>
              </button>
              <button
                type="button"
                className="demo-btn"
                onClick={() => fillDemo("supervisor@support.local", "Super@123")}
              >
                <span style={{ color: "var(--teal)", fontWeight: 700 }}>Supervisor</span>
                <span className="xs muted">supervisor@support.local</span>
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}