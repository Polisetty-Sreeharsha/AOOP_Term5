import TiltCard from "./TiltCard";
import { decisionBadgeClass, getInitials, urgencyBadgeClass } from "./ui";

const STATE_COLORS = {
  OPEN: "#0284c7",
  ASSIGNED: "#4f46e5",
  IN_PROGRESS: "#d97706",
  WAITING_FOR_CUSTOMER: "#7c3aed",
  RESOLVED: "#059669",
  CLOSED: "#64748b",
};

const AGEING_ROWS = [
  { key: "under_24h", label: "Under 24 Hours", color: "#0d9488" },
  { key: "1_to_3_days", label: "1–3 Days", color: "#d97706" },
  { key: "over_3_days", label: "Over 3 Days", color: "#e11d48" },
];

const AUDIT_FILTERS = ["ALL", "ACCEPTED", "EDITED", "REJECTED"];

export default function SupervisorPanel({
  metrics,
  auditDecisions,
  auditFilter,
  onFilterChange,
  auditLoading,
  onOpenTicket,
}) {
  if (!metrics) {
    return <div className="card muted">Loading analytics...</div>;
  }

  const totalRaw = metrics.totalTickets || 0;
  const openCount = metrics.countByState?.OPEN || 0;
  const inProgressCount = metrics.countByState?.IN_PROGRESS || 0;
  const resolvedCount = metrics.countByState?.RESOLVED || 0;
  const closedCount = metrics.countByState?.CLOSED || 0;
  const overdueCount = metrics.ageingBuckets?.over_3_days || 0;

  const stateEntries = Object.entries(STATE_COLORS);
  const workload = metrics.agentWorkload || [];
  const maxWorkload = Math.max(...workload.map((a) => a.openAssignedCount || 0), 0);
  const unresolvedCount = AGEING_ROWS.reduce(
    (sum, r) => sum + (metrics.ageingBuckets?.[r.key] || 0),
    0
  );
  const completedCount = resolvedCount + closedCount;
  const completionRate = totalRaw > 0 ? Math.round((completedCount / totalRaw) * 100) : 0;
  const activeAgentLabel = `${workload.length} Active ${workload.length === 1 ? "Agent" : "Agents"}`;

  const kpis = [
    {
      label: "Total Tickets",
      value: totalRaw,
      icon: "◈",
      tone: "kpi-indigo",
      meta: `${completedCount} resolved or closed`,
    },
    {
      label: "Open",
      value: openCount,
      icon: "◎",
      tone: "kpi-sky",
      meta: openCount === 1 ? "Awaiting assignment" : "Awaiting assignment",
    },
    {
      label: "In Progress",
      value: inProgressCount,
      icon: "◐",
      tone: "kpi-amber",
      meta: "Actively worked",
    },
    {
      label: "Resolved",
      value: resolvedCount,
      icon: "✓",
      tone: "kpi-emerald",
      meta: `${completionRate}% completion rate`,
    },
    {
      label: "Unresolved > 3 Days",
      value: overdueCount,
      icon: "!",
      tone: "kpi-rose",
      meta: overdueCount > 0 ? "Needs attention" : "All tickets on track",
    },
  ];

  return (
    <div style={{ display: "grid", gap: 18 }}>
      <div className="health-strip">
        <div className="row" style={{ gap: 10 }}>
          <span className="status-dot" />
          <span className="small" style={{ fontWeight: 700 }}>Operations Overview</span>
          <span className="xs muted">Live metrics computed from ticket state &amp; assignment history</span>
        </div>
        <div className="row" style={{ gap: 8 }}>
          <span className="health-pill">
            <span className="muted">Backlog</span>
            <span className="mono">{unresolvedCount}</span>
          </span>
          <span className="health-pill">
            <span className="muted">Completion</span>
            <span className="mono">{completionRate}%</span>
          </span>
          <span className="health-pill">
            <span className="muted">Audit Decisions</span>
            <span className="mono">{auditDecisions.length}</span>
          </span>
        </div>
      </div>

      <div className="kpi-grid">
        {kpis.map((k) => (
          <TiltCard key={k.label} className={`kpi-card ${k.tone}`} maxTilt={7}>
            <div className="kpi-top">
              <div className="small" style={{ opacity: 0.9, fontWeight: 600 }}>{k.label}</div>
              <span className="kpi-icon" aria-hidden="true">{k.icon}</span>
            </div>
            <div className="kpi-value">{k.value}</div>
            <div className="kpi-meta">{k.meta}</div>
          </TiltCard>
        ))}
      </div>

      <div className="analytics-grid">
        <div className="card">
          <h3>Ticket Breakdown by State</h3>
          <p className="small muted" style={{ marginTop: 4, marginBottom: 14 }}>
            Distribution across the support lifecycle.
          </p>
          {stateEntries.map(([state, color]) => {
            const count = metrics.countByState?.[state] || 0;
            const pct = totalRaw > 0 ? Math.round((count / totalRaw) * 100) : 0;
            return (
              <div key={state} className="bar-row">
                <div className="small" style={{ fontWeight: 600 }}>{state.replaceAll("_", " ")}</div>
                <div className="bar-track">
                  <div className="bar-fill" style={{ width: `${pct}%`, background: color }} />
                </div>
                <div className="pct-tag">{count} · {pct}%</div>
              </div>
            );
          })}
        </div>

        <div className="card">
          <h3>Unresolved Ticket Ageing</h3>
          <p className="small muted" style={{ marginTop: 4, marginBottom: 14 }}>
            Age buckets for tickets not yet resolved or closed.
          </p>
          {AGEING_ROWS.map((row) => {
            const count = metrics.ageingBuckets?.[row.key] || 0;
            const pct = unresolvedCount > 0 ? Math.round((count / unresolvedCount) * 100) : 0;
            return (
              <div key={row.key} className="bar-row" style={{ gridTemplateColumns: "118px 1fr 68px" }}>
                <div className="small" style={{ fontWeight: 600 }}>{row.label}</div>
                <div className="bar-track">
                  <div className="bar-fill" style={{ width: `${pct}%`, background: row.color }} />
                </div>
                <div className="pct-tag">{count} · {pct}%</div>
              </div>
            );
          })}
        </div>
      </div>

      <div className="card">
        <div className="row between">
          <div>
            <h3>Agent Workload</h3>
            <p className="small muted" style={{ marginTop: 4 }}>
              Active unresolved tickets currently assigned per agent.
            </p>
          </div>
          <span className="pill pill-category">{activeAgentLabel}</span>
        </div>

        {workload.length === 0 ? (
          <p className="small muted" style={{ marginTop: 14 }}>No active agents found.</p>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Agent</th>
                  <th>Open Assigned</th>
                  <th style={{ width: "48%" }}>Relative Load</th>
                </tr>
              </thead>
              <tbody>
                {workload.map((agent) => {
                  const count = agent.openAssignedCount || 0;
                  const pct = maxWorkload > 0 ? Math.round((count / maxWorkload) * 100) : 0;
                  return (
                    <tr key={agent.agentId}>
                      <td>
                        <div className="row" style={{ gap: 10, flexWrap: "nowrap" }}>
                          <div className="avatar avatar-primary" style={{ width: 32, height: 32, fontSize: "0.72rem" }}>
                            {getInitials(agent.fullName)}
                          </div>
                          <strong>{agent.fullName}</strong>
                        </div>
                      </td>
                      <td>
                        <span className="pill pill-assigned mono">{count}</span>
                      </td>
                      <td>
                        <div className="workload-cell">
                          <div className="bar-track" style={{ flex: 1 }}>
                            <div
                              className="bar-fill"
                              style={{
                                width: `${pct}%`,
                                background: "linear-gradient(90deg, #4338ca, #7c3aed, #0d9488)",
                              }}
                            />
                          </div>
                          <span className="pct-tag" style={{ width: 38 }}>{pct}%</span>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <div className="card">
        <div className="row between">
          <div>
            <h3>AI Decision Audit Log</h3>
            <p className="small muted" style={{ marginTop: 4 }}>
              Human-in-the-loop decisions recorded across all tickets ({auditDecisions.length}).
            </p>
          </div>
          <div className="chip-row">
            {AUDIT_FILTERS.map((f) => (
              <button
                key={f}
                type="button"
                className={`chip ${auditFilter === f ? "active" : ""}`}
                onClick={() => onFilterChange(f)}
              >
                {f}
              </button>
            ))}
          </div>
        </div>

        {auditLoading ? (
          <p className="small muted" style={{ marginTop: 14 }}>Loading audit decisions...</p>
        ) : auditDecisions.length === 0 ? (
          <div className="empty-state" style={{ padding: "34px 16px" }}>
            <div style={{ fontSize: "1.6rem", marginBottom: 6 }}>🧾</div>
            <div className="small">No AI decisions match this filter yet.</div>
          </div>
        ) : (
          <div className="table-wrap">
            <table className="data-table">
              <thead>
                <tr>
                  <th>Decided At</th>
                  <th>Ticket</th>
                  <th>Reviewed By</th>
                  <th>Decision</th>
                  <th>AI Suggested</th>
                  <th>Approved Output</th>
                  <th>Reply</th>
                </tr>
              </thead>
              <tbody>
                {auditDecisions.map((d) => (
                  <tr key={d.decisionId}>
                    <td className="xs muted mono" style={{ whiteSpace: "nowrap" }}>
                      {new Date(d.decidedAt).toLocaleString()}
                    </td>
                    <td>
                      {d.ticketId ? (
                        <button
                          type="button"
                          className="ticket-link"
                          onClick={() => onOpenTicket(d.ticketId)}
                        >
                          {d.ticketSubject}
                        </button>
                      ) : (
                        <span>{d.ticketSubject}</span>
                      )}
                      {d.providerMetadata && (
                        <div className="xs muted mono" style={{ marginTop: 4 }}>{d.providerMetadata}</div>
                      )}
                    </td>
                    <td>
                      <div style={{ fontWeight: 600 }}>{d.agentName}</div>
                      {d.agentEmail && <div className="xs muted">{d.agentEmail}</div>}
                    </td>
                    <td>
                      <span className={decisionBadgeClass(d.decisionType)}>{d.decisionType}</span>
                    </td>
                    <td>
                      <div className="row" style={{ gap: 5 }}>
                        {d.suggestedCategory && <span className="pill pill-category">{d.suggestedCategory}</span>}
                        {d.suggestedUrgency && (
                          <span className={urgencyBadgeClass(d.suggestedUrgency)}>{d.suggestedUrgency}</span>
                        )}
                      </div>
                    </td>
                    <td>
                      {d.decisionType === "REJECTED" ? (
                        <span className="xs muted">Not applied</span>
                      ) : (
                        <div className="row" style={{ gap: 5 }}>
                          {d.approvedCategory && <span className="pill pill-category">{d.approvedCategory}</span>}
                          {d.approvedUrgency && (
                            <span className={urgencyBadgeClass(d.approvedUrgency)}>{d.approvedUrgency}</span>
                          )}
                        </div>
                      )}
                    </td>
                    <td>
                      {d.approvedReply ? (
                        <details className="reply-details">
                          <summary>View reply</summary>
                          <div className="reply-details-body">{d.approvedReply}</div>
                        </details>
                      ) : (
                        <span className="xs muted">—</span>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}