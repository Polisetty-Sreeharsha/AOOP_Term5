import { getInitials } from "./ui";

export default function Sidebar({ user, activeTab, setActiveTab, ticketCount, onOpenNewTicket, onLogout }) {
  return (
    <aside className="sidebar">
      <div>
        <div className="sidebar-brand">
          <span className="sidebar-logo">✦</span>
          <span>SupportFlow AI</span>
        </div>

        <nav className="nav-list">
          <button
            className={`nav-item ${activeTab === "tickets" ? "active" : ""}`}
            onClick={() => setActiveTab("tickets")}
          >
            🎫 Tickets ({ticketCount})
          </button>

          {user.role === "CUSTOMER" && (
            <button className="nav-item" onClick={onOpenNewTicket}>
              ➕ New Ticket
            </button>
          )}

          {user.role === "SUPERVISOR" && (
            <button
              className={`nav-item ${activeTab === "analytics" ? "active" : ""}`}
              onClick={() => setActiveTab("analytics")}
            >
              📊 Analytics
            </button>
          )}
        </nav>
      </div>

      <div className="user-card">
        <div className="row" style={{ flexWrap: "nowrap" }}>
          <div className="avatar" style={{ background: "rgba(255,255,255,0.22)" }}>
            {getInitials(user.fullName)}
          </div>
          <div style={{ minWidth: 0 }}>
            <div style={{ fontWeight: 700, fontSize: "0.9rem", whiteSpace: "nowrap", overflow: "hidden", textOverflow: "ellipsis" }}>
              {user.fullName}
            </div>
            <span className="pill pill-role" style={{ marginTop: 3 }}>{user.role}</span>
          </div>
        </div>
        <button
          className="btn-secondary"
          style={{ width: "100%", border: "none", background: "rgba(255,255,255,0.92)", color: "#312e81" }}
          onClick={onLogout}
        >
          Sign Out
        </button>
      </div>
    </aside>
  );
}