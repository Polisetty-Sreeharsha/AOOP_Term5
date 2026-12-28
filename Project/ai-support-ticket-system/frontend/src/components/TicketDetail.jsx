import { useEffect, useState } from "react";
import AiAssistantPanel from "./AiAssistantPanel";
import { stateBadgeClass, urgencyBadgeClass } from "./ui";

const TRANSITIONS = {
  OPEN: ["IN_PROGRESS", "CLOSED"],
  ASSIGNED: ["IN_PROGRESS", "WAITING_FOR_CUSTOMER", "RESOLVED", "CLOSED"],
  IN_PROGRESS: ["WAITING_FOR_CUSTOMER", "RESOLVED", "CLOSED"],
  WAITING_FOR_CUSTOMER: ["IN_PROGRESS", "RESOLVED", "CLOSED"],
  RESOLVED: ["CLOSED", "IN_PROGRESS"],
  CLOSED: [],
};

const LIFECYCLE_STEPS = [
  { key: "OPEN", label: "Open" },
  { key: "ASSIGNED", label: "Assigned" },
  { key: "IN_PROGRESS", label: "In Progress" },
  { key: "RESOLVED", label: "Resolved" },
  { key: "CLOSED", label: "Closed" },
];

const STATE_STEP_INDEX = {
  OPEN: 0,
  ASSIGNED: 1,
  IN_PROGRESS: 2,
  WAITING_FOR_CUSTOMER: 2,
  RESOLVED: 3,
  CLOSED: 4,
};

function shortRefOf(value) {
  return value ? `#${String(value).slice(0, 8)}` : "—";
}

export default function TicketDetail({
  user,
  detail,
  agents,
  assignAgentId,
  setAssignAgentId,
  onAssign,
  onTransition,
  onReply,
  suggestions,
  aiDraft,
  setAiDraft,
  aiBusy,
  onGenerateAi,
  onDecision,
}) {
  const [replyText, setReplyText] = useState("");
  const [copiedKey, setCopiedKey] = useState("");
  const ticket = detail?.ticket;

  useEffect(() => {
    setCopiedKey("");
    setReplyText("");
  }, [ticket?.id]);

  if (!ticket) {
    return (
      <div className="card empty-state">
        <div style={{ fontSize: "2.4rem", marginBottom: 10 }}>{"\u{1F4AC}"}</div>
        <h3>Select a ticket</h3>
        <p className="small muted" style={{ marginTop: 6 }}>
          Choose a ticket from the queue to view details, conversation history, and AI triage actions.
        </p>
      </div>
    );
  }

  const nextStates = TRANSITIONS[ticket.state] || [];
  const currentStep = STATE_STEP_INDEX[ticket.state] ?? 0;
  const isWaiting = ticket.state === "WAITING_FOR_CUSTOMER";
  const fullId = ticket.id ? String(ticket.id) : "";
  const shortRef = shortRefOf(ticket.id);

  const matchedAgent = ticket.assignedAgentId
    ? agents.find((a) => a.id === ticket.assignedAgentId)
    : null;
  const assignedLabel = !ticket.assignedAgentId
    ? "Unassigned"
    : matchedAgent
      ? matchedAgent.fullName
      : user.role === "AGENT" && ticket.assignedAgentId === user.id
        ? `${user.fullName} (You)`
        : `Assigned (${shortRefOf(ticket.assignedAgentId)})`;

  const customerLabel =
    user.role === "CUSTOMER" && ticket.customerId === user.id
      ? `${user.fullName} (You)`
      : shortRefOf(ticket.customerId);

  async function copyValue(key, value) {
    if (!value) return;
    try {
      await navigator.clipboard.writeText(value);
    } catch {
      const textarea = document.createElement("textarea");
      textarea.value = value;
      document.body.appendChild(textarea);
      textarea.select();
      document.execCommand("copy");
      document.body.removeChild(textarea);
    }
    setCopiedKey(key);
    setTimeout(() => setCopiedKey((prev) => (prev === key ? "" : prev)), 1600);
  }

  async function handleSend(e) {
    e.preventDefault();
    if (!replyText.trim()) return;
    await onReply(replyText);
    setReplyText("");
  }

  return (
    <div key={ticket.id} className="card">
      <div className="detail-header">
        <div className="row between">
          <div className="row" style={{ gap: 10 }}>
            <h2 style={{ fontSize: "1.35rem" }}>{ticket.subject}</h2>
            {fullId && (
              <button
                type="button"
                className={`ticket-ref copy-id-btn ${copiedKey === "header" ? "copied" : ""}`}
                title={`Click to copy full Ticket ID: ${fullId}`}
                onClick={() => copyValue("header", fullId)}
              >
                {copiedKey === "header" ? "✓ Copied" : shortRef}
              </button>
            )}
          </div>
          <div className="row" style={{ gap: 6 }}>
            {ticket.category && <span className="pill pill-category">{ticket.category}</span>}
            {ticket.urgency && <span className={urgencyBadgeClass(ticket.urgency)}>{ticket.urgency}</span>}
            <span className={stateBadgeClass(ticket.state)}>{ticket.state.replaceAll("_", " ")}</span>
          </div>
        </div>
        <div className="xs muted mono" style={{ marginTop: 7 }}>
          Created {new Date(ticket.createdAt).toLocaleString()}
          {ticket.updatedAt && ` · Updated ${new Date(ticket.updatedAt).toLocaleString()}`}
        </div>

        <div className="lifecycle-track" aria-label="Ticket lifecycle">
          {LIFECYCLE_STEPS.map((step, idx) => {
            const done = idx < currentStep || (ticket.state === "CLOSED" && idx === currentStep);
            const active = idx === currentStep && ticket.state !== "CLOSED";
            const cls = done
              ? "done"
              : active
                ? isWaiting
                  ? "waiting"
                  : "active"
                : "";
            const label = active && isWaiting ? "Waiting" : step.label;
            return (
              <div
                key={step.key}
                style={{
                  display: "flex",
                  alignItems: "center",
                  flex: idx < LIFECYCLE_STEPS.length - 1 ? 1 : "none",
                }}
              >
                <div className={`lifecycle-step ${cls}`}>
                  <span className="lifecycle-node">{done ? "✓" : idx + 1}</span>
                  <span>{label}</span>
                </div>
                {idx < LIFECYCLE_STEPS.length - 1 && (
                  <div className={`lifecycle-line ${idx < currentStep ? "done" : ""}`} />
                )}
              </div>
            );
          })}
        </div>

        <div className="meta-grid" aria-label="Ticket attributes">
          <div className="meta-item meta-item-wide">
            <div className="meta-label">Ticket ID (UUID)</div>
            <div className="row between" style={{ gap: 8, flexWrap: "nowrap" }}>
              <span className="meta-value mono" style={{ wordBreak: "break-all" }}>{fullId || "—"}</span>
              {fullId && (
                <button
                  type="button"
                  className={`copy-id-btn ${copiedKey === "full" ? "copied" : ""}`}
                  onClick={() => copyValue("full", fullId)}
                >
                  {copiedKey === "full" ? "✓ Copied" : "Copy"}
                </button>
              )}
            </div>
          </div>
          <div className="meta-item">
            <div className="meta-label">Assigned Agent</div>
            <div className="meta-value" title={matchedAgent?.email || ticket.assignedAgentId || undefined}>
              {assignedLabel}
            </div>
          </div>
          <div className="meta-item">
            <div className="meta-label">Customer</div>
            <div className="row" style={{ gap: 6, flexWrap: "nowrap" }}>
              <span className="meta-value mono" title={ticket.customerId || undefined}>
                {customerLabel}
              </span>
              {ticket.customerId && (
                <button
                  type="button"
                  className={`copy-id-btn ${copiedKey === "customer" ? "copied" : ""}`}
                  title={`Copy full Customer ID: ${ticket.customerId}`}
                  onClick={() => copyValue("customer", String(ticket.customerId))}
                >
                  {copiedKey === "customer" ? "✓" : "Copy"}
                </button>
              )}
            </div>
          </div>
          <div className="meta-item">
            <div className="meta-label">Assigned At</div>
            <div className="meta-value mono">
              {ticket.assignedAt ? new Date(ticket.assignedAt).toLocaleString() : "Not assigned yet"}
            </div>
          </div>
          <div className="meta-item">
            <div className="meta-label">Last Updated</div>
            <div className="meta-value mono">
              {ticket.updatedAt ? new Date(ticket.updatedAt).toLocaleString() : "—"}
              {ticket.version != null && (
                <span className="ticket-ref" style={{ marginLeft: 8 }}>v{ticket.version}</span>
              )}
            </div>
          </div>
        </div>

        <p style={{ marginTop: 14, lineHeight: 1.6, color: "#1e293b", fontSize: "0.94rem" }}>
          {ticket.description}
        </p>
      </div>

      {user.role !== "CUSTOMER" && (
        <>
          {ticket.state !== "CLOSED" && (user.role === "SUPERVISOR" || nextStates.length > 0) && (
            <div className="controls-box">
              {user.role === "SUPERVISOR" && (
                <div className="row">
                  <select
                    style={{ flex: 1, minWidth: 190 }}
                    value={assignAgentId}
                    onChange={(e) => setAssignAgentId(e.target.value)}
                  >
                    {agents.map((a) => (
                      <option key={a.id} value={a.id}>{a.fullName} ({a.email})</option>
                    ))}
                  </select>
                  <button className="btn-secondary" disabled={!assignAgentId} onClick={onAssign}>
                    Assign Agent
                  </button>
                </div>
              )}
              {nextStates.length > 0 && (
                <div className="row" style={{ marginTop: user.role === "SUPERVISOR" ? 10 : 0 }}>
                  <span className="xs muted" style={{ fontWeight: 700, letterSpacing: "0.04em" }}>MOVE TO:</span>
                  {nextStates.map((s) => (
                    <button
                      key={s}
                      className="btn-secondary"
                      style={{ padding: "5px 11px", fontSize: "0.76rem" }}
                      onClick={() => onTransition(s)}
                    >
                      → {s.replaceAll("_", " ")}
                    </button>
                  ))}
                </div>
              )}
            </div>
          )}

          <AiAssistantPanel
            ticket={ticket}
            suggestions={suggestions}
            aiDraft={aiDraft}
            setAiDraft={setAiDraft}
            aiBusy={aiBusy}
            onGenerate={onGenerateAi}
            onDecision={onDecision}
          />
        </>
      )}

      <div style={{ marginTop: 20 }}>
        <h3>Conversation ({detail.messages.length})</h3>
        <div className="chat-box">
          {detail.messages.length === 0 ? (
            <div className="small muted" style={{ textAlign: "center", padding: "20px 0" }}>
              No messages yet. Start the conversation below.
            </div>
          ) : (
            detail.messages.map((m) => {
              const isAgent = m.senderType === "AGENT";
              return (
                <div key={m.id} className={`bubble-row ${isAgent ? "agent" : "customer"}`}>
                  <div className={`avatar ${isAgent ? "avatar-primary" : "avatar-teal"}`}>
                    {isAgent ? "AG" : "CU"}
                  </div>
                  <div>
                    <div className="bubble">{m.text}</div>
                    <div className="xs muted mono" style={{ marginTop: 4, textAlign: isAgent ? "right" : "left" }}>
                      {m.senderType} · {new Date(m.createdAt).toLocaleString()}
                    </div>
                  </div>
                </div>
              );
            })
          )}
        </div>

        {ticket.state !== "CLOSED" ? (
          <form onSubmit={handleSend} style={{ display: "grid", gap: 10 }}>
            <textarea
              placeholder="Write a reply..."
              value={replyText}
              onChange={(e) => setReplyText(e.target.value)}
            />
            <div className="row" style={{ justifyContent: "flex-end" }}>
              <button className="btn-primary" type="submit">Send Reply</button>
            </div>
          </form>
        ) : (
          <div
            className="small muted"
            style={{
              textAlign: "center",
              padding: 12,
              background: "var(--slate-soft)",
              borderRadius: 11,
              fontWeight: 600,
            }}
          >
            This ticket is closed. No further replies or triage actions are allowed.
          </div>
        )}
      </div>
    </div>
  );
}