const BASE_URL = "http://localhost:8080/api";

async function request(path, options = {}, token = null) {
  const headers = { "Content-Type": "application/json", ...(options.headers || {}) };
  if (token) headers.Authorization = `Bearer ${token}`;

  const res = await fetch(`${BASE_URL}${path}`, { ...options, headers });
  const text = await res.text();
  const data = text ? JSON.parse(text) : null;

  if (!res.ok) {
    throw new Error(data?.error || `Request failed (${res.status})`);
  }
  return data;
}

export const api = {
  register: (payload) =>
    request("/auth/register", { method: "POST", body: JSON.stringify(payload) }),
  login: (payload) =>
    request("/auth/login", { method: "POST", body: JSON.stringify(payload) }),
  me: (token) => request("/auth/me", {}, token),
  listTickets: (token) => request("/tickets", {}, token),
  createTicket: (payload, token) =>
    request("/tickets", { method: "POST", body: JSON.stringify(payload) }, token),
  getTicketDetail: (id, token) => request(`/tickets/${id}`, {}, token),
  sendMessage: (id, text, token) =>
    request(`/tickets/${id}/messages`, { method: "POST", body: JSON.stringify({ text }) }, token),
  assignTicket: (id, agentId, token) =>
    request(`/tickets/${id}/assign`, { method: "POST", body: JSON.stringify({ agentId }) }, token),
  updateStatus: (id, nextState, token) =>
    request(`/tickets/${id}/status`, { method: "PATCH", body: JSON.stringify({ nextState }) }, token),
  listAgents: (token) => request("/supervisor/agents", {}, token),
  getMetrics: (token) => request("/supervisor/metrics", {}, token),
  listAuditDecisions: (decisionType, token) => {
    const query =
      decisionType && decisionType !== "ALL"
        ? `?decisionType=${encodeURIComponent(decisionType)}`
        : "";
    return request(`/supervisor/audit-decisions${query}`, {}, token);
  },
  listSuggestions: (ticketId, token) =>
    request(`/tickets/${ticketId}/ai-suggestions`, {}, token),
  generateSuggestion: (ticketId, token) =>
    request(`/tickets/${ticketId}/ai-suggestions`, { method: "POST" }, token),
  submitDecision: (suggestionId, payload, token) =>
    request(`/ai-suggestions/${suggestionId}/decisions`, { method: "POST", body: JSON.stringify(payload) }, token),
};