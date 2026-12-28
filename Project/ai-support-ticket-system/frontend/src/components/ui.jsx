export function stateBadgeClass(state) {
  if (!state) return "pill";
  return `pill pill-${state.toLowerCase()}`;
}

export function urgencyBadgeClass(urgency) {
  if (!urgency) return "pill";
  return `pill pill-${urgency.toLowerCase()}`;
}

export function decisionBadgeClass(type) {
  if (!type) return "pill";
  return `pill pill-${type.toLowerCase()}`;
}

export function getInitials(name = "U") {
  return name
    .split(" ")
    .filter(Boolean)
    .slice(0, 2)
    .map((p) => p[0].toUpperCase())
    .join("");
}

export function Toast({ toast }) {
  if (!toast) return null;
  return <div className={`toast ${toast.type || "success"}`}>{toast.message}</div>;
}