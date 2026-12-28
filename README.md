# SupportFlow AI — Advanced Object-Oriented Programming (AOOP)

Course repository for **Advanced Object-Oriented Programming (B.Tech CSE — 2nd Year, 2nd Term / Term 5)** containing lab practicals and the full-stack capstone project, **SupportFlow AI**.

- **`Practical/`** — Course lab practicals and exercises
- **`Project/ai-support-ticket-system/`** — Full-stack **AI-Assisted Support Ticket System (`SupportFlow AI`)**

---

## About the Project

**SupportFlow AI** is a role-based customer support helpdesk designed to streamline ticket intake, routing, triage, and resolution while keeping humans firmly in control of every AI-generated action.

### Why It Matters / Use Cases
- **Structured Ticket Lifecycle:** Replaces ad-hoc emails and spreadsheets with a clear, enforceable workflow (`OPEN → ASSIGNED → IN_PROGRESS / WAITING_FOR_CUSTOMER → RESOLVED → CLOSED`).
- **Faster Triage with Human Oversight:** Automatically drafts a ticket **category**, **urgency level**, and **customer reply** using **Gemini (`gemini-3.5-flash-lite`)**—and lets agents **accept**, **edit**, or **reject** suggestions before anything updates the ticket or reaches the customer.
- **Built-in Reliability:** If the Gemini API is unavailable, times out, or has no key configured, the system gracefully retries transient errors (`429`/`5xx`) and falls back to a deterministic **`rule-based-v1`** engine so support operations never stall.
- **Accountability & Visibility:** Supervisors get real-time queue metrics, ageing buckets, active agent workload, and a filterable AI decision audit log.

---

## Key Features

- **Role-Based Access Control (JWT):**
  - `CUSTOMER` — Create tickets, view their own tickets, and exchange messages.
  - `AGENT` — View and work strictly on assigned tickets, run AI triage, and record decisions.
  - `SUPERVISOR` — View the full queue, assign active agents, track analytics, and inspect the AI audit log.
- **Explicit State Machine (`TicketState`):** Enforced via `EnumSet` transition rules, blocking manual transitions to `ASSIGNED` and locking `CLOSED` tickets against further edits, replies, or AI actions.
- **Live AI Triage + Deterministic Fallback:** Ports-and-adapters (`AiTriageProvider`) design wrapping Gemini's REST API via `x-goog-api-key` with structured JSON parsing and automatic fallback to `rule-based-v1`.
- **Human-in-the-Loop Audit Trail:** Every `ACCEPTED`, `EDITED`, and `REJECTED` decision is persisted alongside the original AI suggestion and reviewer details.
- **Supervisor Analytics:** Ticket distribution by state, unresolved ageing buckets (`<24h`, `1–3 days`, `>3 days`), active agent workload, and filterable audit history.
- **Modern Responsive UI:** Glass-morphism React interface with 3D-tilt KPI cards, animated ticket lifecycle stepper, AI scanning shimmer, and copyable UUID metadata.

---

## Tech Stack

| Layer | Technologies |
| :--- | :--- |
| **Backend** | Java 21, Spring Boot 4.2.1, Spring Data JPA, Hibernate ORM 7.4.18, JWT Auth, SLF4J |
| **Database** | MySQL 8.0 (`BINARY(16)` UUID keys, explicit indexes, `@Version` optimistic locking) |
| **AI Integration** | Google Gemini API (`gemini-3.5-flash-lite`) + deterministic `rule-based-v1` fallback |
| **Frontend** | React, Vite, Vanilla CSS (custom 3D tilt & glass-morphism styling) |
| **Testing** | JUnit Jupiter, Mockito, JDK `HttpServer` mock server (**39 passing unit tests**) |

---

## Repository Structure

```text
AOOP_Term5/
├── Practical/
└── Project/
    └── ai-support-ticket-system/
        ├── backend/    # Spring Boot 4.2.1, Java 21, JPA/Hibernate, MySQL
        ├── frontend/   # React + Vite web client
        └── docs/       # Architecture notes and supporting documentation
