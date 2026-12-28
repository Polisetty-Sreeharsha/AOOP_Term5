import { decisionBadgeClass } from "./ui";

const URGENCIES = ["LOW", "MEDIUM", "HIGH", "CRITICAL"];

function isFallbackProvider(metadata) {
  return (metadata || "").startsWith("rule-based-v1");
}

function ProviderBadge({ metadata }) {
  const fallback = isFallbackProvider(metadata);
  return (
    <span className={`pill mono ${fallback ? "pill-edited" : "pill-live-ai"}`}>
      {fallback ? `Fallback: ${metadata}` : `✦ Live AI: ${metadata}`}
    </span>
  );
}

export default function AiAssistantPanel({
  ticket,
  suggestions,
  aiDraft,
  setAiDraft,
  aiBusy,
  onGenerate,
  onDecision,
}) {
  const latest = suggestions[0] || null;
  const previous = suggestions.slice(1);
  const isClosed = ticket.state === "CLOSED";
  const isLive = latest && !isFallbackProvider(latest.providerMetadata);

  return (
    <div className={`ai-panel ${isLive ? "ai-panel-live" : ""} ${aiBusy ? "ai-panel-busy" : ""}`}>
      {aiBusy && <div className="ai-shimmer" aria-hidden="true" />}

      <div className="row between">
        <div>
          <h3 style={{ color: "#1e1b4b", display: "flex", alignItems: "center", gap: 7 }}>
            <span className={`ai-sparkle ${aiBusy ? "spinning" : ""}`} aria-hidden="true">✦</span>
            AI Triage Assistant
          </h3>
          <div className="xs muted" style={{ marginTop: 2 }}>
            {isClosed
              ? "Ticket is closed — AI triage is read-only"
              : "Generates a draft only — approve below to update the ticket or send the reply"}
          </div>
        </div>
        <button
          className="btn-primary"
          disabled={aiBusy || isClosed}
          title={isClosed ? "Cannot generate AI suggestions for a closed ticket" : undefined}
          onClick={onGenerate}
        >
          {aiBusy ? "Analyzing..." : "Generate Suggestion"}
        </button>
      </div>

      {!latest ? (
        <p className="small muted" style={{ marginTop: 12 }}>
          {isClosed ? (
            "No AI suggestions were recorded before this ticket was closed."
          ) : (
            <>
              Click <strong>Generate Suggestion</strong> to analyze this ticket and draft a category, urgency, and reply.
            </>
          )}
        </p>
      ) : (
        <div style={{ marginTop: 14 }}>
          <div className="row" style={{ marginBottom: 12 }}>
            <ProviderBadge metadata={latest.providerMetadata} />
            <span className={`pill ${latest.status === "FAILED" ? "pill-critical" : "pill-resolved"}`}>
              {latest.status}
            </span>
            <span className="xs muted mono">{new Date(latest.createdAt).toLocaleString()}</span>
            {isClosed && <span className="pill pill-closed">READ-ONLY</span>}
          </div>

          <div className="row" style={{ alignItems: "flex-start" }}>
            <div style={{ flex: 1, minWidth: 160 }}>
              <label>Category</label>
              <input
                disabled={isClosed}
                value={aiDraft.category}
                onChange={(e) => setAiDraft({ ...aiDraft, category: e.target.value })}
              />
            </div>
            <div style={{ flex: 1, minWidth: 140 }}>
              <label>Urgency</label>
              <select
                disabled={isClosed}
                value={aiDraft.urgency}
                onChange={(e) => setAiDraft({ ...aiDraft, urgency: e.target.value })}
              >
                {URGENCIES.map((u) => (
                  <option key={u} value={u}>{u}</option>
                ))}
              </select>
            </div>
          </div>

          <div style={{ marginTop: 10 }}>
            <label>Draft Reply</label>
            <textarea
              disabled={isClosed}
              value={aiDraft.reply}
              onChange={(e) => setAiDraft({ ...aiDraft, reply: e.target.value })}
            />
          </div>

          {!isClosed && (
            <>
              <label className="row" style={{ gap: 8, marginTop: 11, cursor: "pointer", fontWeight: 500 }}>
                <input
                  type="checkbox"
                  style={{ width: "auto" }}
                  checked={aiDraft.sendReply}
                  onChange={(e) => setAiDraft({ ...aiDraft, sendReply: e.target.checked })}
                />
                <span className="small">Also send approved reply to customer</span>
              </label>

              <div className="row" style={{ marginTop: 12 }}>
                <button className="btn-success" disabled={aiBusy} onClick={() => onDecision(latest, "ACCEPTED")}>
                  ✓ Accept As-Is
                </button>
                <button className="btn-secondary" disabled={aiBusy} onClick={() => onDecision(latest, "EDITED")}>
                  ✎ Approve Edited
                </button>
                <button className="btn-danger-soft" disabled={aiBusy} onClick={() => onDecision(latest, "REJECTED")}>
                  ✕ Reject
                </button>
              </div>
            </>
          )}

          {latest.decisions && latest.decisions.length > 0 && (
            <div style={{ marginTop: 14 }}>
              <div className="row between">
                <div className="xs muted" style={{ fontWeight: 700, textTransform: "uppercase", letterSpacing: "0.04em" }}>
                  Audit Decisions ({latest.decisions.length})
                </div>
                {!isClosed && (
                  <span className="xs muted">
                    Submitting again records a new audit entry
                  </span>
                )}
              </div>
              {latest.decisions.map((d) => (
                <div key={d.id} className="audit-item">
                  <div className="row" style={{ gap: 6 }}>
                    <span className={decisionBadgeClass(d.decisionType)}>{d.decisionType}</span>
                    {d.approvedCategory && <span style={{ fontWeight: 600 }}>{d.approvedCategory}</span>}
                    {d.approvedUrgency && <span className="muted">· {d.approvedUrgency}</span>}
                  </div>
                  <span className="xs muted mono">{new Date(d.decidedAt).toLocaleString()}</span>
                </div>
              ))}
            </div>
          )}

          {previous.length > 0 && (
            <details className="reply-details" style={{ marginTop: 14 }}>
              <summary>Previous suggestions on this ticket ({previous.length})</summary>
              <div style={{ display: "grid", gap: 8, marginTop: 8 }}>
                {previous.map((s) => (
                  <div key={s.id} className="audit-item" style={{ flexDirection: "column", alignItems: "flex-start" }}>
                    <div className="row between" style={{ width: "100%" }}>
                      <div className="row" style={{ gap: 6 }}>
                        <ProviderBadge metadata={s.providerMetadata} />
                        {s.suggestedCategory && <span className="pill pill-category">{s.suggestedCategory}</span>}
                        {s.suggestedUrgency && <span className="pill pill-closed">{s.suggestedUrgency}</span>}
                      </div>
                      <span className="xs muted mono">{new Date(s.createdAt).toLocaleString()}</span>
                    </div>
                    {s.draftReply && (
                      <div className="xs muted" style={{ whiteSpace: "pre-wrap", marginTop: 4, lineHeight: 1.5 }}>
                        {s.draftReply}
                      </div>
                    )}
                  </div>
                ))}
              </div>
            </details>
          )}
        </div>
      )}
    </div>
  );
}