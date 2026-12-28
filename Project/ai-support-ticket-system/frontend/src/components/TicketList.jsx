import { stateBadgeClass, urgencyBadgeClass } from "./ui";

const STATES = ["ALL", "OPEN", "ASSIGNED", "IN_PROGRESS", "WAITING_FOR_CUSTOMER", "RESOLVED", "CLOSED"];

function shortId(id) {
  return id ? `#${String(id).slice(0, 8)}` : "";
}

export default function TicketList({ tickets, selectedId, onSelect, search, setSearch, stateFilter, setStateFilter }) {
  return (
    <div className="card">
      <div className="row between" style={{ marginBottom: 12 }}>
        <h3>Queue ({tickets.length})</h3>
      </div>

      <div className="filter-bar">
        <input
          placeholder="Search by subject, category, or #ID..."
          value={search}
          onChange={(e) => setSearch(e.target.value)}
        />
        <div className="chip-row">
          {STATES.map((s) => (
            <button
              key={s}
              type="button"
              className={`chip ${stateFilter === s ? "active" : ""}`}
              onClick={() => setStateFilter(s)}
            >
              {s.replaceAll("_", " ")}
            </button>
          ))}
        </div>
      </div>

      <div className="ticket-list">
        {tickets.length === 0 ? (
          <div className="empty-state" style={{ padding: "28px 12px" }}>
            <div style={{ fontSize: "1.6rem", marginBottom: 6 }}>{"\u{1F4ED}"}</div>
            <div className="small">No matching tickets</div>
          </div>
        ) : (
          tickets.map((t) => (
            <div
              key={t.id}
              className={`ticket-card ${t.id === selectedId ? "active" : ""}`}
              onClick={() => onSelect(t.id)}
            >
              <div className="row between" style={{ alignItems: "flex-start", gap: 8, marginBottom: 6 }}>
                <div className="ticket-card-title" style={{ marginBottom: 0 }}>{t.subject}</div>
                {t.id && <span className="ticket-ref">{shortId(t.id)}</span>}
              </div>
              <div className="row" style={{ gap: 6, marginBottom: 6 }}>
                <span className={stateBadgeClass(t.state)}>{t.state.replaceAll("_", " ")}</span>
                {t.urgency && <span className={urgencyBadgeClass(t.urgency)}>{t.urgency}</span>}
                {t.category && <span className="pill pill-category">{t.category}</span>}
              </div>
              <div className="xs muted mono">{new Date(t.createdAt).toLocaleString()}</div>
            </div>
          ))
        )}
      </div>
    </div>
  );
}