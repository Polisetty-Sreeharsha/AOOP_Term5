import { useEffect, useMemo, useState } from "react";
import { api } from "./api";
import AuthView from "./components/AuthView";
import NewTicketModal from "./components/NewTicketModal";
import Sidebar from "./components/Sidebar";
import SupervisorPanel from "./components/SupervisorPanel";
import TicketDetail from "./components/TicketDetail";
import TicketList from "./components/TicketList";
import { Toast } from "./components/ui";
import "./styles.css";

export default function App() {
  const [token, setToken] = useState(() => localStorage.getItem("st_token") || "");
  const [user, setUser] = useState(null);
  const [error, setError] = useState("");
  const [toast, setToast] = useState(null);

  const [activeTab, setActiveTab] = useState("tickets");
  const [newModalOpen, setNewModalOpen] = useState(false);

  const [tickets, setTickets] = useState([]);
  const [search, setSearch] = useState("");
  const [stateFilter, setStateFilter] = useState("ALL");

  const [selectedId, setSelectedId] = useState(null);
  const [detail, setDetail] = useState(null);
  const [agents, setAgents] = useState([]);
  const [metrics, setMetrics] = useState(null);

  const [auditDecisions, setAuditDecisions] = useState([]);
  const [auditFilter, setAuditFilter] = useState("ALL");
  const [auditLoading, setAuditLoading] = useState(false);

  const [suggestions, setSuggestions] = useState([]);
  const [aiDraft, setAiDraft] = useState({ category: "", urgency: "MEDIUM", reply: "", sendReply: true });
  const [aiBusy, setAiBusy] = useState(false);
  const [assignAgentId, setAssignAgentId] = useState("");

  function notify(message, type = "success") {
    setToast({ message, type });
    setTimeout(() => setToast(null), 2600);
  }

  useEffect(() => {
    if (!token) {
      setUser(null);
      return;
    }
    api.me(token)
      .then((u) => {
        setUser(u);
        return refreshDashboard(u, token, auditFilter);
      })
      .catch(() => {
        localStorage.removeItem("st_token");
        setToken("");
        setUser(null);
      });
  }, [token]);

  async function loadAuditDecisions(filter = auditFilter, currentUser = user, activeToken = token) {
    if (!currentUser || currentUser.role !== "SUPERVISOR" || !activeToken) {
      setAuditDecisions([]);
      return;
    }
    setAuditLoading(true);
    try {
      const items = await api.listAuditDecisions(filter, activeToken);
      setAuditDecisions(items);
    } finally {
      setAuditLoading(false);
    }
  }

  async function loadSuggestions(ticketId, currentUser = user, activeToken = token) {
    if (!currentUser || currentUser.role === "CUSTOMER" || !ticketId) {
      setSuggestions([]);
      return;
    }
    const list = await api.listSuggestions(ticketId, activeToken);
    setSuggestions(list);
    if (list.length > 0) {
      setAiDraft({
        category: list[0].suggestedCategory || "",
        urgency: list[0].suggestedUrgency || "MEDIUM",
        reply: list[0].draftReply || "",
        sendReply: true,
      });
    }
  }

  async function refreshDashboard(currentUser = user, activeToken = token, activeAuditFilter = auditFilter) {
    if (!currentUser || !activeToken) return;
    setError("");
    try {
      const list = await api.listTickets(activeToken);
      setTickets(list);
      if (currentUser.role === "SUPERVISOR") {
        const activeAgents = await api.listAgents(activeToken);
        setAgents(activeAgents);
        if (activeAgents.length && !assignAgentId) setAssignAgentId(activeAgents[0].id);
        setMetrics(await api.getMetrics(activeToken));
        await loadAuditDecisions(activeAuditFilter, currentUser, activeToken);
      }
      if (selectedId) {
        if (list.some((t) => t.id === selectedId)) {
          setDetail(await api.getTicketDetail(selectedId, activeToken));
          await loadSuggestions(selectedId, currentUser, activeToken);
        } else {
          setSelectedId(null);
          setDetail(null);
          setSuggestions([]);
        }
      }
    } catch (e) {
      setError(e.message);
    }
  }

  async function handleAuditFilterChange(nextFilter) {
    setAuditFilter(nextFilter);
    setError("");
    try {
      await loadAuditDecisions(nextFilter);
    } catch (e) {
      setError(e.message);
    }
  }

  async function handleOpenTicketFromAudit(ticketId) {
    setActiveTab("tickets");
    await selectTicket(ticketId);
  }

  async function handleAuth(mode, form) {
    setError("");
    try {
      const res =
        mode === "register"
          ? await api.register(form)
          : await api.login({ email: form.email, password: form.password });
      localStorage.setItem("st_token", res.token);
      setToken(res.token);
      setUser(res.user);
      setActiveTab("tickets");
      notify(`Signed in as ${res.user.fullName}`);
    } catch (e) {
      setError(e.message);
    }
  }

  function logout() {
    localStorage.removeItem("st_token");
    setToken("");
    setUser(null);
    setTickets([]);
    setAgents([]);
    setAssignAgentId("");
    setSelectedId(null);
    setDetail(null);
    setMetrics(null);
    setAuditDecisions([]);
    setAuditFilter("ALL");
    setSuggestions([]);
    setActiveTab("tickets");
  }

  async function selectTicket(id) {
    setSelectedId(id);
    setError("");
    try {
      setDetail(await api.getTicketDetail(id, token));
      await loadSuggestions(id);
    } catch (e) {
      setError(e.message);
    }
  }

  async function handleCreateTicket(payload) {
    setError("");
    try {
      const created = await api.createTicket(payload, token);
      await refreshDashboard();
      await selectTicket(created.id);
      notify("Ticket submitted!");
    } catch (e) {
      setError(e.message);
      throw e;
    }
  }

  async function handleReply(text) {
    if (!selectedId) return;
    setError("");
    try {
      await api.sendMessage(selectedId, text, token);
      await refreshDashboard();
      notify("Reply sent");
    } catch (e) {
      setError(e.message);
    }
  }

  async function handleAssign() {
    if (!selectedId || !assignAgentId) return;
    setError("");
    try {
      await api.assignTicket(selectedId, assignAgentId, token);
      await refreshDashboard();
      notify("Agent assigned");
    } catch (e) {
      setError(e.message);
    }
  }

  async function handleTransition(nextState) {
    if (!selectedId) return;
    setError("");
    try {
      await api.updateStatus(selectedId, nextState, token);
      await refreshDashboard();
      notify(`Moved to ${nextState}`);
    } catch (e) {
      setError(e.message);
    }
  }

  async function handleGenerateAi() {
    if (!selectedId) return;
    setAiBusy(true);
    setError("");
    try {
      await api.generateSuggestion(selectedId, token);
      await loadSuggestions(selectedId);
      notify("AI suggestion generated");
    } catch (e) {
      setError(e.message);
    } finally {
      setAiBusy(false);
    }
  }

  async function handleDecision(suggestion, decisionType) {
    setAiBusy(true);
    setError("");
    try {
      const payload =
        decisionType === "REJECTED"
          ? { decisionType, sendReply: false }
          : decisionType === "ACCEPTED"
            ? {
                decisionType,
                approvedCategory: suggestion.suggestedCategory,
                approvedUrgency: suggestion.suggestedUrgency,
                approvedReply: suggestion.draftReply,
                sendReply: aiDraft.sendReply,
              }
            : {
                decisionType,
                approvedCategory: aiDraft.category,
                approvedUrgency: aiDraft.urgency,
                approvedReply: aiDraft.reply,
                sendReply: aiDraft.sendReply,
              };
      await api.submitDecision(suggestion.id, payload, token);
      await refreshDashboard();
      notify(`Suggestion ${decisionType.toLowerCase()}`);
    } catch (e) {
      setError(e.message);
    } finally {
      setAiBusy(false);
    }
  }

  const filteredTickets = useMemo(() => {
    const q = search.trim().toLowerCase();
    const idQuery = q.startsWith("#") ? q.slice(1) : q;
    return tickets.filter((t) => {
      const matchesState = stateFilter === "ALL" || t.state === stateFilter;
      const matchesQuery =
        !q ||
        t.subject?.toLowerCase().includes(q) ||
        t.description?.toLowerCase().includes(q) ||
        t.category?.toLowerCase().includes(q) ||
        (idQuery.length > 0 && t.id?.toLowerCase().includes(idQuery));
      return matchesState && matchesQuery;
    });
  }, [tickets, search, stateFilter]);

  if (!user) {
    return (
      <>
        <AuthView onAuth={handleAuth} error={error} setError={setError} />
        <Toast toast={toast} />
      </>
    );
  }

  return (
    <div className="layout">
      <Sidebar
        user={user}
        activeTab={activeTab}
        setActiveTab={setActiveTab}
        ticketCount={tickets.length}
        onOpenNewTicket={() => setNewModalOpen(true)}
        onLogout={logout}
      />

      <div className="main-area">
        <header className="topbar">
          <div>
            <h2 style={{ fontSize: "1.18rem" }}>
              {activeTab === "analytics"
                ? "Supervisor Analytics"
                : user.role === "AGENT"
                  ? "My Assigned Tickets"
                  : "Support Tickets"}
            </h2>
            <div className="topbar-subtitle">
              <span className="status-dot" />
              <span>{user.role} workspace · {tickets.length} {tickets.length === 1 ? "ticket" : "tickets"}</span>
            </div>
          </div>
          <div className="row">
            {user.role === "CUSTOMER" && (
              <button className="btn-primary" onClick={() => setNewModalOpen(true)}>
                + New Ticket
              </button>
            )}
            <button className="btn-secondary" onClick={() => refreshDashboard()}>
              ↻ Refresh
            </button>
          </div>
        </header>

        <main className="content">
          {error && <div className="alert-error">{error}</div>}

          <div key={activeTab} className="page-enter">
            {activeTab === "analytics" && user.role === "SUPERVISOR" ? (
              <SupervisorPanel
                metrics={metrics}
                auditDecisions={auditDecisions}
                auditFilter={auditFilter}
                onFilterChange={handleAuditFilterChange}
                auditLoading={auditLoading}
                onOpenTicket={handleOpenTicketFromAudit}
              />
            ) : (
              <div className="workspace">
                <TicketList
                  tickets={filteredTickets}
                  selectedId={selectedId}
                  onSelect={selectTicket}
                  search={search}
                  setSearch={setSearch}
                  stateFilter={stateFilter}
                  setStateFilter={setStateFilter}
                />
                <TicketDetail
                  user={user}
                  detail={detail}
                  agents={agents}
                  assignAgentId={assignAgentId}
                  setAssignAgentId={setAssignAgentId}
                  onAssign={handleAssign}
                  onTransition={handleTransition}
                  onReply={handleReply}
                  suggestions={suggestions}
                  aiDraft={aiDraft}
                  setAiDraft={setAiDraft}
                  aiBusy={aiBusy}
                  onGenerateAi={handleGenerateAi}
                  onDecision={handleDecision}
                />
              </div>
            )}
          </div>
        </main>
      </div>

      <NewTicketModal
        open={newModalOpen}
        onClose={() => setNewModalOpen(false)}
        onCreate={handleCreateTicket}
      />
      <Toast toast={toast} />
    </div>
  );
}