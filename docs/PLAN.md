# Welcome Aboard: Project Plan

Status: **decisions taken 2026-12-03** (see Decision log); still open: the server's address and access (Q4). Progress is in the tracker (section 8). **Revised 2026-12-04** after a plan review: permission model (2.4), save and cancel hooks (2.10), inbound locate (2.10, 3.5), outbox claims and re-linking (2.10, 3.5), private-chat linking (E37), WA-2 failure branch (3.3), approver-only buttons (3.5), walking skeleton task T38.

How to read this document:

- **[Fork Fn]** sections keep the options and the reasoning. The outcome of every fork and question is recorded once, in the **Decision log** below; tracker task T01 links to it.
- **(verify)** marks an assumption about ERPNext, Activepieces or Telegram that must be confirmed before code depends on it. **(v15 source)** marks Frappe/ERPNext behaviour read in the `version-15` source, still to be confirmed on the pinned version. The full list is in Appendix A.
- Product name in all user-facing places: **Welcome Aboard**. Technical identifiers: `welcome_aboard` (Frappe app), `WA` (prefixes).

### Decision log

| # | Decision | Date | Decided by |
|---|---|---|---|
| F1 | C. Hybrid: configure in the ERPNext UI, export as fixtures into the `welcome_aboard` app; code only for the decision API, outbox, linking, expiry | 2026-12-03 | Owner |
| F3 | B. Outbox DocType + background job + scheduler retries | 2026-12-03 | Owner |
| F4 | A. Synchronous Activepieces webhook returns `message_id` | 2026-12-03 | Technical default, owner may override |
| F5 | A. Line manager via `Employee.reports_to`, fallback approver in Settings | 2026-12-03 | Owner |
| F6a | A. "Connect Telegram" button + one-time deep-link token | 2026-12-03 | Owner |
| F11 | A. Connect Telegram button + two demo sets (A, B) | 2026-12-03 | Owner |
| Q6 | One decision per whole request | 2026-12-03 | Owner |
| F7 | B. Java E2E test harness, as a **stretch** task: only after the core process and edge cases are done | 2026-12-03 | Owner |
| Q7 | Optional reject reason: status changes on the button press; the approver may reply to the bot message with a reason | 2026-12-03 | Owner |
| Q8 | Expire at `min(end of needed_by, submitted_at + 72 h)`, reminder at 24 h, both configurable (short timeout for the demo) | 2026-12-03 | Owner |
| Q8b | Approver absence: "Resubmit" transition from Expired **and** approver delegation (Approver Delegation DocType, see 2.5). Delegation moved to stretch (T36) by the scope cut | 2026-12-03 | Owner |
| F2 | A. ERPNext renders text and keyboard from a template in git; Activepieces only delivers | 2026-12-03 | Owner |
| Q14 | Requester is notified by a standard ERPNext Notification (System Notification, the bell); no email, no Telegram | 2026-12-03 | Owner |
| Q15 | An Employee record is required before a request can be filed | 2026-12-03 | Owner |
| Q11 | Everything in English: bot, ERPNext UI, tracker | 2026-12-03 | Owner |
| Q3 | Submission deadline **2026-12-08**. The full plan is about 118 h by the sizes in section 8, so scope is cut: delegation (T36), analytics report and health job (T37) move to stretch. After the plan cleanup the core is about 98 h | 2026-12-03 | Owner |
| F8 | B. **Everything in Docker Compose**: `frappe_docker` with a custom ERPNext image that contains `welcome_aboard`; bench used inside the container; bind mount of the app source for fast iteration (verify) | 2026-12-03 | Owner |
| F8a | ERPNext/Frappe v15 pinned (ERPNext v15.128.0, Frappe v15.130.0, frappe_docker v.4.4.0+f15) instead of the latest major v16: the brief, the app and the verified assumptions target v15; stability over novelty before the deadline | 2026-12-04 | Owner |
| F9 | A. Owner's existing domain: `erp.<domain>`, `flows.<domain>` | 2026-12-03 | Owner |
| Host | The owner's own server (Google Cloud was the alternative). The brief promises a clean VM, but no access to it came with the brief; the brief allows extra access such as a VM if it is attached to the submission, so the submission gives the server and says why. The server runs rootless Docker and the owner has no sudo (2026-12-07): every root step (privileged ports 80/443, linger, firewall) goes to the server admin, asked for explicitly. For the move the Host thread works on the server over SSH with its own key and no sudo; the owner keeps the secrets file, secrets, decisions and the Telegram presses (owner, 2026-12-07). The domain's DNS and the Caddy on 80/443 also belong to the server admin, so the two A records and the two forwarding sites are one request to the admin (Decision log: Proxy; owner, 2026-12-07) | 2026-12-06 | Owner |
| Deploy | The owner sets up the host and deploys by hand (server baseline, backups, uptime check: T02, T08, T30); DNS is the server admin's (T03, Decision log: Host). Claude prepares the server compose files in `deploy/` (Caddy and host overrides, T06) and checks them locally; for the move the Host thread runs server steps over SSH (Decision log: Host). Host: Ubuntu 26.04; ports 80/443 belong to the admin's Caddy (Decision log: Proxy) | 2026-12-06 | Owner |
| Local | No host for now: the whole stack runs in Docker Compose locally in WSL and is verified there, ports on `127.0.0.1` only. Host-only work (7.0, 7.3, Caddy, ufw, uptime, cron backups; T02, T03, T06, T08, T30) waits for the host, which is still needed before submission | 2026-12-04 | Owner |
| F8b | Locally too, ERPNext runs from the custom image built from `apps.json` (F8), not from the `frappe_docker` dev container; so `welcome_aboard` is published on GitHub now | 2026-12-04 | Owner |
| Tunnel | Telegram reaches the local Activepieces through a Cloudflare quick tunnel (`cloudflared`, no account). Its URL changes on restart; a script re-registers the webhook | 2026-12-04 | Owner |
| Proxy | Two layers (owner, 2026-12-07; was: our Caddy alone on 80/443 with its own Let's Encrypt certificates, a technical default). The server admin's Caddy, which already holds 80/443 on the owner's server, terminates TLS for `erp.<domain>` and `flows.<domain>` and forwards both names to our Caddy on one high port that answers only on the host. Our Caddy serves plain HTTP behind it, stays the only container with a published port and keeps every routing rule (webhook allow-list, body cap, sign-up 404, HSTS). Alternatives: a Cloudflare Tunnel (the domain's DNS moves to Cloudflare) and a new VM with root (paid) | 2026-12-07 | Owner |
| Q12 | A. Separate public repository `welcome_aboard` (named like the app) for the Frappe app; `apps.json` pins a branch or tag. This repository keeps docs, deploy files, flow exports and the Java harness | 2026-12-03 | Owner |
| Q12a | `apps.json` uses branch `main` of `welcome_aboard` (github.com/AlionaVr/welcome_aboard); no release tags | 2026-12-04 | Owner |
| Q10 | Off-site backups deferred: keep the version simple. Only local scheduled backups on the host; off-site copy and restore drill are out of scope for now | 2026-12-03 | Owner |
| Q13 | External uptime check on a free tier (UptimeRobot or similar) | 2026-12-03 | Obvious default |
| F10 | Key-only SSH (`PasswordAuthentication no`) + fail2ban, because the host is ours (owner's server or Google Cloud) | 2026-12-03 | Obvious default after the host change |
| R1 | Internal request fields (approver, round, timestamps, decision) are written only by server code; Access Admin changes the approver only through Reassign (T25), never by a plain save (2.2) | 2026-12-06 | Owner |
| AP1 | Activepieces secrets live in project Variables and are referenced by name (`{{variables['NAME']}}`); both flows check their caller with Catch Webhook Header Auth (WA-1: `X-WA-Secret`, WA-2: Telegram's secret token header) | 2026-12-06 | Technical default (T09) |
| AP2 | WA-1 returns Telegram's raw JSON through `/sync`: Custom API Call with "Return Error as Output", one Return Response per branch (3.2) | 2026-12-06 | Technical default (T09) |
| AP3 | Flow exports go through `deploy/activepieces/save-flow-export.sh`, because the Telegram piece copies the bot token into every export | 2026-12-06 | Technical default (T09) |
| AP4 | Reviewers get a read-only Activepieces account, `activepieces-reviewer@welcome-aboard.example` (was: the admin login, which carried the owner's e-mail). The Community Edition has no UI for project roles, but it has platform invitations and its backend enforces a Viewer row in `project_member`, so one SQL row (`deploy/activepieces/reviewer-viewer.sql`) gives the invited Member read access to the flows' project (7.7) | 2026-12-08 | Owner |
| R2 | Access Admin has no Delete on Access Request; requests are only cancelled. Frappe lowers a naming series when its latest document is deleted (`revert_series_if_last`), so the next request would reuse the name and an old Telegram message for it could act on the new request. Only Administrator can delete (2.4) | 2026-12-06 | Owner |
| AP5 | Activepieces sign-up is never public: Caddy answers 404 on `/api/v1/authentication/sign-up`, and the first admin signs up once through an SSH tunnel to the app container (on the owner's server: to a unix socket of a throwaway proxy, `signup-tunnel.sh`, since the owner's user cannot reach the host's loopback; 2026-12-07), because the first sign-up owns the platform and new host names show up in certificate transparency logs within minutes | 2026-12-06 | Owner (T06 review) |
| Migrate | The host starts from the local data. ERPNext: a local `bench backup --with-files` restored into `erp.<domain>`, with the site's `encryption_key` carried over, so the tracker keeps its statuses, comments and history. Activepieces: a fresh install with new secrets and admin, the flows imported from git (7.5, T33). From the backup on, the local Activepieces stays stopped: both sites number requests on from the same backup and would share one bot, so a press on a locally sent message could decide the host's request of the same name. The local ERPNext keeps running for checks by script (without Activepieces it cannot reach Telegram); checks with real buttons run on the host after a deploy (owner, 2026-12-07) | 2026-12-06 | Owner |
| Energy | Frappe Energy Points on, so each user profile shows a daily activity heatmap: the standard rule gives points for a completed Task, and our rule "On Access Request Decision" gives the decider points for Approve or Reject. Energy Point Log is read by its own user only, and in full by Access Manager, Access Admin and System Manager (permission hooks), because each log names a request and its decider; the profile heatmap shows daily sums only (P4 review). Points start from the day it is turned on; there is no backfill. The rule ships as a fixture; the setting is turned on by a one-time patch, because a Single fixture would rewrite its allocation dates on every migrate | 2026-12-06 | Owner |
| Tracker remote | After the move the reviewers' tracker lives on the host, where threads have no shell (Decision log: Migrate, script checks stay local). So `tracker/update.sh` and `tracker/load.sh` talk to the host ERPNext over its REST API with the owner's API key from WSL, written in Java (tooling outside ERPNext), and still act as the owner. The key lives only in the local secrets file and is rotated after the review (7.4). From the move backup until they work against the host, threads queue their tracker changes as files and apply them once (update.sh is idempotent) | 2026-12-07 | Owner |
| Stretch | P8 (T31, T36, T37) is not started before the submission and stays Open as the backlog: none of it is in the task, and T36 would change approver routing on the day of the live review. Frappe's System Health Report already shows the scheduler, jobs and errors | 2026-12-08 | Owner |

---

## 0. Goal and scope

A manager (or employee) files an access request in ERPNext. The responsible approver gets a Telegram message and decides with one button. The decision goes back to ERPNext automatically; status and history update without a human. Requesters see only their own requests and can never approve them. Managers get a dashboard: volume, outcomes, time to decision.

**In scope**

- ERPNext and Activepieces deployed from scratch with Docker Compose on the owner's server (Host in the Decision log), HTTPS, local backups.
- Request DocType, workflow, roles and permissions, ERPNext ↔ Telegram account linking.
- Two Activepieces flows (outbound to Telegram, inbound from Telegram).
- Edge cases from section 4, each closed and demonstrable.
- Manager dashboard.
- Tracker in ERPNext Projects that tells the story of the work.

**Out of scope (named on purpose, can be discussed in the interview)**

- Actually provisioning accounts in Jira, GitLab and so on after approval. The process ends at "Approved". A follow-up state "Access Granted" is a natural extension (see 2.3).
- Per-service decisions inside one request (one decision covers the whole request, see Q6).
- Multi-stage approval chains. The design keeps this cheap to add (Telegram buttons are derived from the workflow, see 3.5).
- High availability. One host is a single point of failure; we detect and recover, we do not fail over.

---

## 1. Architecture

### 1.1 Roles of the systems

| System | Role | Owns | Must never |
|---|---|---|---|
| **ERPNext** | Source of truth and business logic | Requests, statuses, approver assignment, permissions, history, Telegram account links, notification log, all validation and authorization | Talk to Telegram directly (it does not hold the bot token) |
| **Activepieces** | Transport and orchestration | Bot token, delivery to the Telegram Bot API, routing of Telegram updates, the "temporarily unavailable" reply when ERPNext is down | Hold request state or decide who may approve. Every decision is re-validated by ERPNext |
| **Telegram** | Approver's UI | Messages and buttons | Be trusted. Buttons can be pressed late, twice, by someone else, or from a stale message |

Principle: **Activepieces and Telegram can lose, duplicate, delay or reorder anything, and ERPNext still ends in a correct state.** Every message carries enough identifiers for ERPNext to re-check it against the current state.

### 1.2 Component diagram

```mermaid
flowchart LR
    subgraph VM["Server: owner's or Google Cloud (Docker Compose)"]
        PROXY["Caddy + Let's Encrypt<br/>erp.&lt;domain&gt; / flows.&lt;domain&gt;"]
        subgraph ERP["ERPNext (frappe_docker, custom image)"]
            APP["welcome_aboard app<br/>DocTypes, Workflow, API, scheduler"]
            DB[(MariaDB)]
            Q[(Redis queue)]
        end
        subgraph AP["Activepieces (docker compose)"]
            F1["Flow WA-1 Outbound"]
            F2["Flow WA-2 Telegram inbound"]
            PG[(Postgres)]
        end
    end
    TG["Telegram Bot API"]
    U1["Requester (browser)"]
    U2["Approver (Telegram + browser)"]

    U1 --> PROXY --> ERP
    U2 --> PROXY
    APP -- "internal Docker network + shared secret<br/>send / edit message" --> F1
    F1 -- "sendMessage / editMessageText" --> TG
    TG -- "webhook via Caddy + secret_token<br/>callback_query, /start, replies" --> F2
    F2 -- "internal Docker network + API key<br/>decide_access_request, link_telegram" --> APP
    F2 -- "answerCallbackQuery" --> TG
    U2 <--> TG
```

### 1.3 What data moves, when

| # | When | From → To | Data | Auth |
|---|---|---|---|---|
| D1 | A message is needed (submit, new round, reminder), after DB commit | ERPNext → AP (WA-1) | `op=send`, outbox row id, `chat_id`, text and buttons (callback data) rendered from the current state when the row is delivered, optional `reply_to` (sent as Telegram `reply_parameters` with `allow_sending_without_reply` inside the `telegram` object, which WA-1 forwards as is; verify on the host); plus structured fields (request id, employee, services, deadline) for readable run logs | Shared secret header, internal Docker network |
| D2 | Same call, response | AP → ERPNext | Telegram's JSON as is: `ok`, `result.message_id`, or `error_code`, `description`, `parameters.retry_after`. ERPNext classifies errors (3.2) | — (sync response) |
| D3 | Approver presses a button | Telegram → AP (WA-2) | `callback_query`: id, `from.id`, chat and message id, `callback_data` | `X-Telegram-Bot-Api-Secret-Token` |
| D4 | Same flow | AP → ERPNext | request id, round, action code, presser Telegram user id, chat id and message id of the pressed message, callback query id | ERPNext API key of a dedicated integration user |
| D5 | Response | ERPNext → AP | result `code` (3.4) and toast text | — |
| D6 | Same flow | AP → Telegram | `answerCallbackQuery` (toast). The message itself is edited by ERPNext through the outbox (D7) | Bot token |
| D7 | Any change of state or round (decision from any channel, cancel, expire, reassign, resubmit) | ERPNext → AP (WA-1) | `op=edit` for every sent message of the request, rendered from the current state when delivered (`sync_messages` and the delivery worker, 2.10) | Shared secret |
| D8 | User presses Start via deep link | Telegram → AP → ERPNext | `/start <token>`, Telegram user id, chat id, chat type, username | As D3/D4 |
| D9 | Approver replies to a rejected message with a reason (Q7) | Telegram → AP (WA-2) → ERPNext | chat id, replied message id, Telegram user id, text | As D3/D4 |

Data minimization: Telegram is an external service, so messages contain name, designation, services and deadline only. No emails, phones or free-form HR data. Activepieces keeps run logs with payloads; retention is limited by configuration (`AP_EXECUTION_DATA_RETENTION_DAYS`, a valid setting, T09).

### 1.4 Sequences

Submit and notify:

```mermaid
sequenceDiagram
    autonumber
    actor R as Requester
    participant E as ERPNext
    participant A as Activepieces WA-1
    participant T as Telegram
    R->>E: Submit request
    E->>E: validate, start_round (approver, round=1, expires_at),<br/>state Pending Approval, sync_messages adds an outbox row (Queued)
    Note over E: commit, then enqueue the delivery job
    E->>E: claim the row (Sending, lease) and commit,<br/>render the current state
    E->>A: POST op=send (secret header)
    A->>T: sendMessage + inline keyboard
    T-->>A: result.message_id
    A-->>E: 200, Telegram's JSON as is
    E->>E: row Sent, store message_id and rendered_hash
    Note over E: on error or timeout: row back to Queued with backoff, or Failed;<br/>the scheduler pass retries due rows and expired leases
```

Decision:

```mermaid
sequenceDiagram
    autonumber
    actor M as Approver
    participant T as Telegram
    participant A as Activepieces WA-2
    participant E as ERPNext
    M->>T: presses Approve
    T->>A: callback_query (secret_token header)
    A->>A: check secret, route by update type
    A->>E: decide_access_request(request, round, action, tg_user_id, message ref)
    E->>E: map tg_user_id to user, lock the row and read it fresh,<br/>authorize the presser, then check round and open actions (2.10)
    E->>E: apply workflow as the approver (history shows the real person)
    E-->>A: {code: done, toast}
    A->>T: answerCallbackQuery(toast)
    Note over E: sync_messages marks the message for re-render; after commit<br/>the delivery worker edits it (final text, no buttons) through WA-1
    Note over A,E: ERPNext unreachable: toast "try again later",<br/>buttons stay, state unchanged
```

### 1.5 Architecture forks

**[Fork F1] Where the ERPNext-side logic lives**

| Option | Pros | Cons |
|---|---|---|
| A. Custom Frappe app `welcome_aboard` in this repo (Python): DocTypes, Workflow, roles, workspace exported as fixtures; API, scheduler, permission hooks in code | Reproducible from git; real row locks and transactions; unit tests; one deploy command; reviewers can read the code | Python, not Java; needs bench access for deploys (we have root) |
| B. No-code: DocTypes built in the UI, logic in Server Scripts (API, Scheduler Event, Permission Query types) | Everything visible inside ERPNext; no deploys; shows "learning the standard system" | Server Scripts are disabled by default in v15 and run in a restricted sandbox; hard to version and test; locking is awkward; reproducibility relies on manual export |
| C. Hybrid: configure in the UI first (DocType, Workflow, Notifications, Number Cards), export everything as fixtures into the app; only code what the UI cannot do | Maximum use of standard features (what the review evaluates) and still reproducible from git | Two places to look until fixtures are exported; discipline needed to export after every UI change |

**Decision (2026-12-03): C.** It shows command of standard ERPNext (Workflow, permissions, Notifications, dashboards) and keeps code only for what must be code: the decision API, the outbox, linking, expiry.

**[Fork F2] Who renders the Telegram message text**

| Option | Pros | Cons |
|---|---|---|
| A. ERPNext renders text and keyboard; Activepieces delivers | One template for every state (new, decided, cancelled, expired, stale); text and logic in git; Activepieces stays pure transport, matching the brief | The Activepieces flow looks thin to a reviewer |
| B. Activepieces renders from structured fields | Flow is self-explanatory in the Activepieces UI | Message text for each state lives in two systems; edits after cancel/expire need the same template duplicated |

**Decision (2026-12-03): A**, and the payload also carries the structured fields (employee, services, deadline), so the flow is readable and the brief's payload is visible in run logs.

**[Fork F3] Delivery ERPNext → Activepieces**

| Option | Pros | Cons |
|---|---|---|
| A. Standard Frappe Webhook DocType on submit | Zero code, visible in UI, request log built in | Only a few short in-process retries, then the event is lost; no place to store `message_id`; cannot express edit operations cleanly |
| B. Outbox DocType + background job + scheduler retries (in the app) | Durable: survives Activepieces/Telegram outages; stores message ids; same mechanism for send, edit and reminders; visible to admins | Some code; one more DocType |

**Decision (2026-12-03): B.** Losing the notification is the most likely real failure; an outbox is the standard answer. The outbox rows also give the admin a "delivery failed" view and a dashboard metric.

**[Fork F4] How ERPNext learns the Telegram `message_id`**

| Option | Pros | Cons |
|---|---|---|
| A. Synchronous Activepieces webhook (`/sync` URL + "Return Response" step) | One call; success or failure known immediately; no callback endpoint needed | Call blocks for the whole flow (bounded by the AP webhook timeout); a timeout after Telegram already sent produces a duplicate message on retry |
| B. Async: AP replies 200 immediately, later calls ERPNext `confirm_notification` | Short calls | Two endpoints, two auth paths, more states to reason about |

**Decision (2026-12-03): A** (technical default; sync webhooks verified in T09). Each outbox row is claimed before the call (2.10), so overlapping workers never send it twice. A duplicate is still possible when the call times out after Telegram has already sent; the orphan message is recorded on its first press and edited from then on (section 4, E15).

---

## 2. Data model in ERPNext

### 2.1 DocTypes

| DocType | Type | Purpose |
|---|---|---|
| **Access Request** | Submittable, `track_changes` on | The request. Autoname `ACR-.YYYY.-.#####` (no naming series field) |
| **Access Request Item** | Child table | One row per requested service |
| **Access Service** | Master | Catalogue: Jira, GitLab, Email, 1C, Test environment. Fields: `service_name`, `description`, `disabled` (the standard name, so Link search hides disabled services). Not a fixture: `sync_fixtures` re-imports fixture records on every migrate and would undo the admin's edits, so the T14 seed only adds missing services |
| **Telegram Link** | Master, written only by the bot's `/start`; admins read and delete (disconnect); `track_changes` on | Links one ERPNext user to one Telegram account |
| **Access Request Notification** | Outbox | One row per Telegram message: delivery status, retries, `message_id` |
| **Approver Delegation** *(stretch, T36)* | Master | "I am away from … to …, X decides for me" (Q8b). Fields: `approver`, `delegate`, `from_date`, `to_date`, `reason`, `disabled` |
| **Welcome Aboard Settings** | Single | Activepieces URL and shared secret (Password field, encrypted by Frappe), bot username, default approver (Link User), approval timeout and reminder delay (Duration, 72 h and 24 h), max delivery attempts (Int, 8). System Manager and Access Admin only. Code reads it with `frappe.get_single` or `get_cached_doc`: `frappe.db.get_single_value` returns None for a default that was never saved |

Standard DocTypes reused: **User**, **Employee** (has `user_id` and `reports_to`), **Department**, **Project** (optional context), **ToDo** (through the standard assign-to API), **Notification**, **Version** and **Comment** (history), **Project / Task** (tracker).

### 2.2 Fields

**Access Request**

| Field | Type | Notes |
|---|---|---|
| `employee` | Link Employee, required | For whom access is requested. The Employee record must exist first (Q15). `employee_name`, `designation`, `department` fetched, read-only. `ignore_user_permissions` is on: an approver whose own Employee has ERPNext's default User Permissions must still see requests for other employees (otherwise submit fails in `sync_todo` and the approver cannot decide) |
| `request_type` | Select | New hire / Project transfer / Additional access |
| `project` | Link Project, optional | Context for project transfers |
| `services` | Table (Access Request Item), required, ≥1 row | |
| `needed_by` | Date, required | The deadline. Must be today or later on submit |
| `justification` | Small Text | Frappe stores text that contains a tag HTML-escaped (`R&D <i>x</i>` → `R&amp;D <i>x</i>`), so the renderer turns the stored value back into plain text, then escapes it for Telegram |
| `approver` | Link User, read-only | Written only by `start_round` (2.10). Never user-editable |
| `approver_name` | Data, read-only | Set together with `approver` |
| `submitted_at` | Datetime, read-only | Start of the current round (submit or resubmit); set by `start_round`; the reminder is timed from it |
| `first_submitted_at` | Datetime, read-only | First submit; the dashboard measures lead time from here |
| `expires_at` | Datetime, read-only | `min(end of needed_by, submitted_at + approval timeout)`, set by `start_round` |
| `decided_by` | Link User, read-only | The acting user of Approve or Reject, set by `apply_state_change` (2.10). Expire and Cancel leave it empty |
| `decided_at` | Datetime, read-only | Same |
| `decision_channel` | Select, read-only | Telegram / ERPNext / System. Same |
| `decision_comment` | Small Text | Optional reject reason: set from the approver's Telegram reply (Q7) or typed in ERPNext; only on a Rejected request, only by `decided_by` or Access Admin |
| `decision_hours` | Float, read-only | `decided_at − first_submitted_at`; stored because a Number Card can only average a stored field |
| `notification_round` | Int, read-only, permlevel 1 | Changed only by `start_round`; callbacks from older rounds are outdated |
| `workflow_state` | Link Workflow State | Managed by the Workflow; defined in the DocType (hidden, Allow on Submit, No Copy) as the Workflow's own field would be |
| `amended_from` | Link Access Request | Standard for submittable DocTypes. Cannot change after insert: Frappe checks it only on insert, and a draft pointed at someone else's cancelled request would put "replaced by" into that approver's message (P4 review) |

The requester is the standard `owner` field (shown as "Created By"); no copy is stored. Delivery state is not stored on the request: a virtual (computed, not stored) field `telegram_status` shows it on the form to everyone who can open the request, for example "Sent to the approver", "Waiting: the approver has not connected Telegram" or "Delivery failed" (virtual field confirmed in T13). Admins and managers also see the outbox rows in the Connections tab.

Field protection:

- Internal fields (`approver`, `approver_name`, `submitted_at`, `first_submitted_at`, `expires_at`, `notification_round`, `decided_by`, `decided_at`, `decision_channel`, `decision_hours`) are read-only, on **permlevel 1** and **No Copy**, so an amendment or a duplicate starts clean. Requester, approver, manager and Access Admin only read them; only server code writes them, and Access Admin changes the approver through Reassign (T25, R1), because a plain save would set the approver and round past `start_round`. On Submit the round and decision fields are reset to their new-document values before `start_round`, because a desk amend can carry them over.
- All of them except `first_submitted_at` change after submit, so they are **Allow on Submit**.
- `decision_comment` is Allow on Submit and No Copy, on **permlevel 2**, which Access Approver can write. `apply_state_change` (2.10) refuses a change unless the request is Rejected and the user is `decided_by` or Access Admin.
- Server code writes these fields only inside `before_submit` and `before_update_after_submit`. Both run after Frappe resets the fields of permlevels the user cannot write (confirmed, Appendix A), so a requester's own Resubmit still gets a new round.

Submittable means everything else locks after submit. "Change the request after it was sent" is only possible as Cancel → Amend, which creates `ACR-…-1` and a fresh notification (section 4, E17). Access Requester has the **Amend** permission (If Owner) for that.

**Access Request Item**: `service` (Link Access Service), `access_level` (Select: Read / Write / Admin), `comment` (Data).

**Telegram Link**: `user` (Link User, unique), `telegram_user_id` (Data, unique), `chat_id`, `username`. Linked only from a private chat, so `chat_id` equals `telegram_user_id` (2.7). Re-linking overwrites the user's row; a Telegram id already linked to another user is refused. Link tokens are not stored in the database: a `frappe.cache` key with a 15-minute TTL, deleted when used (one-time). A bot blocked by the user is a delivery error (outbox `error_code` 403), not a link state.

**Access Request Notification** (outbox), one row per Telegram message: `access_request`, `round`, `approver` (Link User: the recipient, so a Notification can address them), `chat_id`, `message_id`, `reply_to` (T26: a reminder row holds the message id of the round's delivered message; `plan_sync` plans at most one per round and approver, only for a delivered message in the current chat; an unsent reminder is Dropped when the request leaves Pending or the approver moves to another chat, and a delivered one is edited like any message), `round_status` (how an earlier round ended, e.g. "Expired …" or "Reassigned to …"; written by `start_round`), `status` (Waiting for Link / Queued / Sending / Sent / Failed / Dropped), `resync` (Check: the state changed while the row was Sending), `attempts`, `next_attempt_at` (next retry, or the end of the lease while Sending), `error_code`, `last_error`, `rendered_hash` (hash of what Telegram shows now).

Rows store no text: it is rendered from the current state when the row is delivered (2.10). A row without `message_id` is delivered as a send, a row with one as an edit, so a message never has two pending operations. A row's `chat_id` never changes once it has a `message_id`: Telegram counts message ids per chat. Dropped means the message is no longer needed: the round changed or the request left Pending before delivery, or the approver re-linked to another Telegram account (3.5). A reminder is one more row with `reply_to`. Rows are named by the controller from the creation time (`ARN-YYYYMMDD-HHMMSS-<microseconds>-<4 hex>`, naming rule "By script"), not by a naming series: a series row is one more lock inside the index range a sync holds, and a later name keeps a request's new row at the end of its own range (P5 review). Presses are found through the composite index (`chat_id`, `message_id`).

### 2.3 Statuses and workflow

Standard **Workflow** "Access Request Approval" on Access Request, shipped as fixtures with its Workflow States and Workflow Action Masters. Emails from Workflow Actions are turned off (`send_email_alert` 0 and `send_email` 0 on every state; Telegram is the channel).

| State | docstatus | Meaning | Who can edit |
|---|---|---|---|
| Draft | 0 | Being filled in | Owner |
| Pending Approval | 1 | Waiting for the approver | Nobody (locked) |
| Approved | 1 | Final | Nobody |
| Rejected | 1 | Final | Nobody; the approver may add a reason (Q7) |
| Expired | 1 | Not decided before `expires_at` | Nobody; owner can Resubmit while `needed_by` has not passed, otherwise Cancel and Amend with a new date |
| Cancelled | 2 | Withdrawn by requester or admin | Nobody; the owner can Amend |

| Transition | From → To | Allowed role | Condition / notes |
|---|---|---|---|
| Submit | Draft → Pending Approval | Access Requester | `start_round` resolves the approver (2.5) |
| Approve | Pending Approval → Approved | Access Approver | **Allow Self Approval = off**; everything else is checked by `validate_transition` (2.10) |
| Reject | Pending Approval → Rejected | Access Approver | Same as Approve |
| Cancel | Pending Approval or Expired → Cancelled | Access Requester, Access Admin | `validate_transition`: a requester cancels only their own requests; Approved and Rejected cannot be cancelled, by Access Admin either; a cancel changes no other field. From Expired it opens the way to Amend with a new `needed_by` |
| Expire | Pending Approval → Expired | WA System: a role no user holds; the expiry job runs as Administrator, who has every role (v15 source) | Not shown to humans, Access Admin included. `validate_transition` refuses it unless `expires_at` has passed |
| Resubmit | Expired → Pending Approval | Access Requester, Access Admin | Refused by `validate_transition` when `needed_by` has passed. `start_round`: approver resolved again, new round and `expires_at` (Q8b) |
| Reassign (admin action, not a state change) | Pending Approval | Access Admin | `start_round` with the chosen approver. A pseudo-action in `process()`, triggered only by `approval.reassign.reassign` through a document flag, so a plain save of `approver` changes nothing (R1); the choices come from the server (`approver_choices`), so an Access Admin needs no read on User; Frappe's docstatus check refuses a cancelled request first (T25). Refused to the request's owner or beneficiary (2.6), for oneself as the new approver and past Needed By (like Resubmit); the chosen user is taken in its stored User spelling, and the choices leave out the asking admin (P5 review) |

The Workflow lists the states in the order of the first table, because a plain submit lands in the first docstatus-1 state. Its "allow edit" role is Access Requester for Draft, Access Approver for Rejected (the reason), Access Admin and Access Requester for Cancelled (two rows) and Access Admin for the rest. In v15 "allow edit" is read only by the desk: `workflow.js` `is_read_only` makes the form read-only for other roles, and `toolbar.js` then hides Save, Cancel and Amend; no Python reads it, so it grants no server right. Cancelled needs the Access Requester row, or the requester gets no Amend button (F-H1, host checks); the amend right itself stays the role permission (If Owner). Cancel and Resubmit have one transition row per role. Frappe still creates Workflow Action records per transition role, not per approver (T15, live); T24 checks whether that list shows other requests to an approver.

```mermaid
stateDiagram-v2
    [*] --> Draft
    Draft --> PendingApproval: Submit
    PendingApproval --> Approved: Approve
    PendingApproval --> Rejected: Reject
    PendingApproval --> Cancelled: Cancel
    PendingApproval --> Expired: Expire (scheduler)
    Expired --> Cancelled: Cancel
    Cancelled --> Draft: Amend (new document)
    Expired --> PendingApproval: Resubmit (same document, new round)
    Approved --> [*]
    Rejected --> [*]
```

Why these states: they are exactly the outcomes a manager needs to count on the dashboard, Approved and Rejected are terminal and Expired only reopens with a new round (no ambiguity for stale buttons), and "changed after sending" is impossible by construction. If the process grows (for example "Access Granted" after IT provisions, or a second approver), we add Workflow states and transitions; the Telegram side does not change because buttons are built from the transitions available to the approver (3.5).

### 2.4 Roles and permissions

| Role | Who | Access Request | Other |
|---|---|---|---|
| **Access Requester** | Employees and managers who file requests | Create; read, write, submit, cancel, amend **If Owner** | Read Access Service, Employee (limited) |
| **Access Approver** | Approvers | Role-level read, write and submit, narrowed by the permission hooks (below) to requests they filed or must decide; write `decision_comment` (permlevel 2, 2.2) | Own Telegram Link and the outbox rows addressed to them (read) |
| **Access Manager** | Dashboard viewers | Read all, reports, workspace; no decisions | Read Telegram Link, Notification log |
| **Access Admin** | Process owner (System Manager on the demo) | Everything incl. reassign, settings, services catalogue, except Delete (R2); internal fields only through Reassign (2.2, R1) | Telegram Link: read, report and delete (disconnect), no create or write (2.6) |
| **WA Integration** | API user `activepieces@…` used only by Activepieces | No desk access; may call only `decide_access_request`, `add_decision_reason` and `link_telegram` (checked in code) | — |
| **WA System** | No user; only Administrator holds it, as it holds every role | Expire transition only (2.3) | — |

Share is off for every role except Access Admin, on Access Request and Access Service: a DocShare grants read past the narrowing hooks.

Access Approver holds Submit at level 0 because Frappe v15.130 checks the `submit` permission on every save of a submitted document (`check_docstatus_transition`); without it Approve, Reject and the reject reason return 403 (T15, live). It does not let an approver submit someone else's request: the narrowing hook keeps approvers to requests they filed or must decide, the Workflow's Submit transition is for Access Requester only, and `validate_transition` lets only the owner submit.

Approver visibility. Frappe's `has_permission` hook can only deny, never grant, and `permission_query_conditions` applies to every user whatever their other roles, Administrator included (v15 source). So the rights come from roles and the hooks only narrow them, depending on the user's roles: no condition for Access Manager and Access Admin; `owner = user OR approver = user` for everyone else. A DocShare grants read even when the hook denies (v15 source), so the app never creates shares (`sync_todo`, 2.10). `manager-a` (Access Manager + Access Approver) therefore sees all requests, and an approver without Access Manager sees only the requests they filed or must decide. Frappe checks write permission after it applies the REST body (v15 source), so the `has_permission` hook reads `owner` and `approver` from the stored row: it refuses any change of `owner` (`{"owner": me}` would take over another user's draft), gives Access Manager only read, select, report, export, print and email, and allows writes only to Access Admin, the stored owner or the stored approver. An amendment is checked by Frappe only for create, so `before_insert` checks the amend right on `amended_from`. An Assignment Rule is not used: it does not move an open assignment when `approver` changes on Reassign (verify), and the share it creates would leave the old approver with access. The approver's ToDo ("Awaiting My Decision") is added and removed through Frappe's standard assign-to API after the request is written, and closed when the request leaves Pending (2.10).

Employee user permissions. ERPNext's Employee has `create_user_permission` on by default: saving an Employee with a `user_id` adds User Permissions that limit the user to links to their own Employee and Company, in every DocType (confirmed live in T14). Access Request links Employee, so `manager-a` would see only requests about themselves. The seed script (T14) creates Employees with `create_user_permission = 0` and deletes such User Permissions where they already exist. Saving an Employee with a `user_id` also gives that user the Employee role (`employee.update_user`), so demo users have it; it grants nothing on our DocTypes.

Field permlevels: see 2.2.

### 2.5 Approver resolution

**[Fork F5] Who is "the responsible person"**

| Option | Pros | Cons |
|---|---|---|
| A. Requester's line manager: `Employee(user_id = requester).reports_to → user_id`, fallback to the default approver in Settings | Standard ERPNext data; realistic; one approver per request | Needs Employee records with `reports_to` for all demo users |
| B. Per-service owner (`Access Service.approver`) | Realistic for IT ("GitLab owner approves GitLab") | A request with several services needs several decisions or splitting: conflicts with one-button UX |
| C. Anyone with role Access Approver (group chat or broadcast) | Simplest routing | "Wrong person pressed" becomes the normal case; weak accountability |

**Decision (2026-12-03): A** with a Settings fallback. Rules on submit: approver ≠ owner, approver ≠ the employee's own user, approver user enabled and holding the Access Approver role (without it the workflow offers them no buttons). If the line manager fails a rule (for example the manager files for themselves), use the fallback; if that fails too, block submit with a message that gives the reason for each (for example "Line manager: … does not have the Access Approver role. Default approver: not set"). Settings refuse a default approver who cannot approve, and a zero approval timeout.

**Delegation (Q8b, stretch T36).** After the line manager is found, ERPNext checks for an active Approver Delegation covering today. If there is one, the delegate becomes the approver, provided the delegate passes the same rules; otherwise the fallback approver is used. Only one level is followed (a delegate's own delegation is ignored), so chains and cycles are impossible. Overlapping delegations for one approver are rejected on save. An approver creates delegations for themselves; Access Admin can create them for anyone. When a delegation starts (on save if it starts today, otherwise by the daily job), the approver's Pending requests are reassigned to the delegate through `start_round` (2.10). When it ends, requests stay with the delegate; new requests go to the approver again.

### 2.6 Self-approval prevention (defence in depth)

The rule is defined here once; other sections refer to it.

At action time the layers fire in this order (T24, live): the permission hook (no write for a user who must not decide), then Frappe's self-approval flag inside `apply_workflow` (the Telegram path included), then `validate_transition`, which is the only layer on a plain save.

1. **Assignment time.** `assign_approver` (2.5) never picks the owner or the beneficiary, including through a delegation. The requester cannot choose the approver, and neither can the beneficiary: an Access Admin cannot reassign a request they filed or that is for them (P5 review).
2. **Standard flag.** Approve and Reject have **Allow Self Approval** off (it defaults to on), so `apply_workflow` refuses them for the document owner (v15 source). The desk hides them from the owner (`form/workflow.js`, `has_approval_access`; Administrator excepted), but the server's `get_transitions` still lists them, so a REST call gets "Self approval is not allowed" from `apply_workflow` (T15, live) and `validate_transition` refuses it too.
3. **Action time, one function.** `validate_transition(doc, user)` runs on every save that changes `workflow_state` (2.10). For Approve and Reject the user must be the current `approver`, must not be the owner or the beneficiary, and the employee and services must still be active. The same function holds the rules of the other transitions (2.3) and runs for every channel: desk, REST API, Telegram (the decide API applies the workflow as the mapped user) and the scheduler.
4. **Identity.** One Telegram account ↔ one ERPNext user (unique `telegram_user_id`). A requester cannot link their Telegram to the approver account without logging in as the approver. Nobody can type a Telegram id into a link either: only `/start` writes a Telegram Link, and System Manager and Access Admin have read, delete and report on it, no create or write (T38+T16 review). What remains is superuser power: Administrator, or a System Manager who edits role permissions or runs code in the System Console.

### 2.7 Linking an ERPNext user to Telegram

**[Fork F6a] Linking method**

| Option | Pros | Cons |
|---|---|---|
| A. Deep link: "Connect Telegram" button in ERPNext → one-time token → `t.me/<bot>?start=<token>` → bot sends `/start <token>` → ERPNext links `from.id` to the logged-in user | Proof of both identities; no typing IDs; also solves "bot cannot message a user who never pressed Start" | Small amount of code; reviewers must do one extra step |
| B. Admin types the Telegram user id into the user's profile | Trivial | Error-prone, spoofable by whoever edits, bot still needs the user to press Start first |
| C. Telegram Login Widget embedded in ERPNext | Polished | Needs domain set in BotFather, custom JS page in Frappe; most work |

**Decision (2026-12-03): A.** The bot reply after linking names the ERPNext user, and `track_changes` on Telegram Link records the change. Re-linking replaces the user's previous Telegram account. A token is accepted only from a private chat (`chat.type = private`), so approval messages never go to a group. `/start <token>` sent in a group invalidates the token, because the whole group has seen it, and the bot asks to connect again from a private chat (E37). `/start` without a token answers with instructions and the ERPNext URL. A bot blocked by the approver shows up as a failed delivery (403), see E12.

Built in T16 (live): the desk page `/app/connect-telegram` (Access Approver, Access Admin, System Manager) gets a `t.me` link from `welcome_aboard.telegram.linking.get_connect_link`. The token is 32 characters of the deep-link alphabet, kept 15 minutes in the cache and taken with GETDEL, so it works once whatever the outcome. A chat that is not private, or a `chat_id` other than `from.id`, gives `not_private` and spends the token (E37). `already_linked_elsewhere` does not name the other user. The Telegram Link row is written as the linked user, so its history shows them.

### 2.8 History

- `track_changes` gives a Version entry for every field change (`decided_by`, `decided_at`, `decision_channel`, `decision_comment`, `approver` on reassignment).
- `apply_workflow` adds the standard workflow comment as the acting user, so the timeline shows "Jane Doe · Approved": the real approver, because the decide API acts as that user. No extra success comment.
- Refused attempts (wrong person, outdated round or state) are logged as Info comments by the inbound pipeline (2.10); Frappe has nothing built in for those. A press on a message with no outbox row by someone who is not the current approver goes to the app log instead (`frappe.logger("welcome_aboard")`), so forged callback data cannot write into any request's history (P4 review).
- Outbox rows show every delivery attempt and error.

### 2.9 Notifications inside ERPNext

Two standard **Notification** fixtures, channel System Notification (the bell), configured in the UI:

1. To the document owner when `workflow_state` becomes Approved, Rejected or Expired (Q14).
2. On Access Request Notification, to Access Admin, System Manager (no user holds Access Admin on the demo) and the row's `approver`, when `status` becomes Failed or Waiting for Link, including rows created in that status: event Save with `doc.has_value_changed("status")` first in the condition (T17, live) (E9, E12, E13).

No email server and no Telegram for requesters. The approver's ToDo comes from `sync_todo` (2.10).

### 2.10 Core mechanisms: one owner per rule

Most edge cases in section 4 are closed by these mechanisms in the app, not by per-case code. Each rule has exactly one owner:

| Mechanism | Owns | Called from |
|---|---|---|
| `validate_transition(doc, user)` | Checks only, writes nothing: who may take a transition (2.6 p.3; for Approve and Reject the user must be the stored `approver` from `get_doc_before_save()` and pass `approver_problem`: not the owner or the beneficiary, enabled, holding Access Approver), active employee and services, Resubmit only while `needed_by` has not passed, Expire only after `expires_at`; a cancel may change no other field (`validate_update_after_submit`, which v15 skips on cancel) | The controller (`transitions.process`): in `before_submit` and `before_cancel` always, in `before_update_after_submit` whenever `workflow_state` differs from `get_doc_before_save()`; a draft save that sets a state is refused. Frappe v15 has no workflow transition hook, and on a plain REST save its `validate_workflow` only checks role and condition between the two states, without self-approval; on cancel it does not run at all (v15 source) |
| `apply_state_change(doc)` | Every field write a transition causes, derived from the old and new `workflow_state`: Submit → reset the round and decision fields to their new-document values, then `start_round`; Resubmit → `start_round`; Approve and Reject → `decided_by` (acting user), `decided_at`, `decision_channel`, `decision_hours`; submitting an amendment → also `request_sync` for the original. Submit is recognised by `doc._action == "submit"`, not by the state value: on a submit outside `apply_workflow` (`frappe.client.submit`) Frappe sets the first submitted state only after `before_submit` (v15 source). Guards `decision_comment` (2.2) on every save after submit. Ends with `request_sync` | `before_submit`, `before_update_after_submit` and `before_cancel`. Cancel moves docstatus 1 → 2, so `apply_workflow` calls `doc.cancel()` and only the cancel hooks run (v15 source). Inside the same save, after Frappe's permlevel reset, so `track_changes` records the values |
| `start_round(doc, approver=None)` | The only writer of `approver` and `approver_name` (through `assign_approver`, 2.5), `notification_round`, `submitted_at` (`first_submitted_at` on the first call) and `expires_at`; writes one history comment | `apply_state_change`, admin Reassign, delegation (stretch) |
| `sync_todo(doc)` | The approver's ToDo, derived from the saved state: while Pending, the current approver has an open assignment and nobody else does; after Pending, all are closed. Runs after the row is written, so Frappe's assign-to API sees the new `approver` and does not share the document with them (it reads the stored row, shares when the assignee has no access, and never removes the share, v15 source) | `on_submit`, `on_update_after_submit`, `on_cancel` |
| `transition(name, action, user, channel, check)` | Lock and fresh read with `frappe.get_doc(..., for_update=True)`, then the caller's `check(doc)`, then `apply_workflow` as `user` with the channel in `frappe.flags`, inside a savepoint (`frappe.db.savepoint`). A workflow refusal rolls back to the savepoint, so none of the refused save's writes are committed, and comes back as `not_allowed`, never as HTTP 500; the refusal is logged after the rollback. A request that does not exist is `not_allowed` with no comment. Called only from token-authenticated or background code, never from a desk session (T19) | Decide API, expiry job. The desk relies on Frappe's standard modified-timestamp check |
| `request_sync(request)` | Registers `sync_messages` for the request once per transaction (`frappe.db.before_commit`, verify), so it runs once, at the end of the transaction, after all changes. A rollback to a savepoint does not drop callbacks registered inside it (v15 source), so it is registered only after a successful transition or stays harmless when the transition was refused (T17, T38) | `apply_state_change`, Reassign, `link_telegram`, the decide API |
| `sync_messages(request)` | Decides which Telegram messages should exist; renders nothing. Every row with a `message_id`, except Dropped ones, goes back to Queued for a re-render. A row that is Sending gets `resync` instead, with or without a `message_id`: a first send may be in flight, so a Sending row is never Dropped. If the request is Pending and the current round has no live row (Waiting for Link, Queued, Sending, Sent) for the approver's current chat, it adds one, as Waiting for Link when the approver is not linked. Once the request is no longer Pending, rows that never got a `message_id` and are not Sending become Dropped. Rows of earlier rounds are re-queued too (no buttons, their `round_status` line); unchanged ones cost no Telegram call because the worker compares `rendered_hash`. Rows for a chat other than the recipient's current linked chat become Dropped, here and in the worker. A Failed send keeps its slot and is not re-created, so a blocked bot does not alert on every change; connecting Telegram again retries it (E12) (T17). After the request lock it reads the request and its rows only with locking reads (see the lock rule below) | `request_sync` |
| Delivery worker | Works one row at a time: claims the next due row in its own short transaction (`SELECT … FOR UPDATE SKIP LOCKED LIMIT 1`; status Sending, `next_attempt_at` = now + lease) and commits before the HTTP call. Each call has an HTTP client timeout longer than the Activepieces webhook timeout and shorter than the lease, so a lease never expires while its call can still run. Then it renders the current state, drops a send whose round is no longer current or whose request is no longer Pending, skips an edit whose `rendered_hash` is unchanged and calls WA-1 (send without `message_id`, edit with it). After the call it re-reads the row under lock, stores the `message_id` and the result (3.2), and puts a row with `resync` back to Queued, now as an edit of the current state. A scheduler pass stops claiming after 180 s (300 s queue timeout minus three WA-1 timeouts), so its last call ends before RQ kills the job; the next pass takes the rest (P4 review) | After-commit job for new work; a scheduler pass every minute for due rows and expired leases |
| Inbound pipeline | `resolve_presser` (Telegram id → user, else `not_linked`) → inside `transition`'s lock: `locate` (a press by its message: the outbox row with that chat id and message id names the request, and callback data supplies only round and action. A message without a row, an orphan (E15), is located by the callback data. A reply is located by chat id + message id), `authorize` (the current approver, or the user the located row was sent to, pressing from their linked chat; for an orphan only the current approver; else `not_allowed`), then the data check (a request name in the callback data that differs from the row's is `not_allowed`, logged on the located request, the one actually locked), then the round and state check (`outdated`) → act. A refusal is logged as an Info comment | `decide_access_request` (action: decide), `add_decision_reason` (action: reason; same lock; authorized is `decided_by` of a Rejected request) |

"Pending" means docstatus 1 and `workflow_state` = Pending Approval.

The decide API records a pressed message that has no outbox row (an orphan duplicate whose `message_id` was never learned, E15) only when the presser is the current approver and the chat is their linked chat; `sync_messages` keeps it up to date from then on. It is recorded after `transition` returns `done` or `outdated`, still under the request lock, only for a round from 1 to the current one; the new row copies its round's `round_status`, and an existing row is looked up first, so it is recorded once (T19). After `outdated`, only an authorized presser's message is re-rendered.

Lock rule (P4 review): every path that changes a request locks the request first, then its outbox rows (transition, `sync_messages`, `relink`, orphan adoption), and after that lock reads the request and its rows only with locking reads. MariaDB runs REPEATABLE READ, and an API call's first plain read (the API key or Telegram Link lookup) fixes its snapshot before the lock wait, so a plain read after the wait returns old data, and saving it fails Frappe's modified-timestamp check. The `outdated` toast is built inside `check` from the locked document. Exceptions and additions from the T22 demos: a request submitted in this transaction has no rows yet and only holders of its lock add any, so its sync skips the locking row read (`request_sync(name, submitted=True)`), which removed the gap-lock deadlock between two parallel submits (only that pair; P5 review); `sync_messages` reads Telegram Link with LOCK IN SHARE MODE (a current read that syncs do not wait on each other for); `link_telegram` first locks, in name order, every request `relink` will sync (the user's pending requests and requests with their non-Dropped rows), then writes the link; the delivery worker, on a claimed row whose chat no longer matches the link, locks the request before the row and requests a sync, then drops the row, which also covers an admin's desk edit of Telegram Link. The outbox indexes (`chat_id`, `message_id`), so the orphan lookup locks no row of another request or chat. P5 review fixes: Frappe's assign-to takes a gap lock on the ToDo index, so a transaction that also does ToDo work writes no outbox row before its sync (an early `round_status` write deadlocked Reassign or Resubmit against a Submit in 4 of 4 forced pairs); `start_round` leaves how the round ended in `doc.flags.wa_round_ended`, and `sync_messages` writes it to that round's rows under the row locks it takes anyway. With rows named by time (2.2) a reminder next to a Reassign no longer deadlocks either: 0 deadlocks in all six forced and free pair variants (T22 pairs, live).

---

## 3. Activepieces flows and the Telegram scenario

### 3.1 Bot

- Created in BotFather, name "Welcome Aboard", commands: `/start`, `/help`, `/status` (optional).
- Bot webhook points at flow WA-2 with `secret_token` and `allowed_updates = ["message", "callback_query"]`. A bot has only **one** webhook, so all inbound updates go through one flow with a router. The Activepieces Telegram trigger calls `setWebhook` itself with its own secret and URL (piece source), so WA-2 uses the generic Catch Webhook trigger and our own `setWebhook` (T09).
- The token lives in the Activepieces connection and, as `TELEGRAM_BOT_TOKEN`, in the host `.env`, which `deploy/activepieces/set-telegram-webhook.sh` reads to call `setWebhook` (Decision log: Tunnel). ERPNext and git never hold it. The Telegram piece also stores the base URL with the token in every Custom API Call step, so each flow export carries it; `deploy/activepieces/save-flow-export.sh` replaces every secrets-file value and refuses to write the export if one is left (AP3).

### 3.2 Flow WA-1 "Outbound" (ERPNext → Telegram)

1. Trigger: Catch Webhook, called on `/sync`, with Header Auth on `X-WA-Secret` against the Variable `WA1_WEBHOOK_SECRET`. A wrong or missing secret gets HTTP 500 `{"message":"The flow has failed and there is no response returned"}` at once and a failed run "Webhook authentication failed", not 401 (T09, live).
2. Router by `op`; both branches are Custom API Calls whose JSON body is ERPNext's `telegram` object as is, with "Return Error as Output" on, so Telegram's error body comes back as output (AP2; the piece's own send and edit actions also accept `reply_markup` in 0.9.4, T09 review). An unknown `op` returns `{ok: false, error_code: 400}`:
   - `send`: `sendMessage(chat_id, text, parse_mode=HTML, reply_markup=inline_keyboard, reply_to_message_id?)`.
   - `edit`: `editMessageText(chat_id, message_id, text, parse_mode=HTML, reply_markup)`. Same parse mode as `send`; without it the escaped text (E24) shows literally.
3. Return Response: Telegram's JSON as is, one per branch. Its body `{{step.output.body ?? step.output.response?.body}}` runs as JavaScript in the engine, so one field returns Telegram's body on success and on error (T09, live). ERPNext reads `result.message_id` on success and `error_code`, `description`, `parameters.retry_after` on failure. No body on timeout; a network error to Telegram makes Return Response fail, and the caller gets 500 (source).

The flow has no business branches. ERPNext classifies the result: "message is not modified" → Sent; 429 → retry after `retry_after`; 5xx or timeout → retry with backoff; 403 (bot blocked) or "chat not found" → Failed (E12); any other 400 → Failed with the description (E24). A WA-1 auth failure is a 500 without `ok`, so a wrong secret is retried until the attempts run out, then Failed with the admin notification (2.9).

### 3.3 Flow WA-2 "Telegram inbound" (Telegram → ERPNext)

1. Trigger: Catch Webhook (async: Telegram gets 200 immediately, so it does not redeliver), with Header Auth on `X-Telegram-Bot-Api-Secret-Token` against the Variable `TELEGRAM_WEBHOOK_SECRET`. A wrong or missing secret still gets 200 `{}` and creates no run, only a worker warning (T09, live).
2. Router:
   - `callback_query` with `wa|…` data → `decide_access_request` → `answerCallbackQuery(toast, show_alert)`. Failures of `answerCallbackQuery` ("query is too old") are ignored. The message itself is updated by ERPNext through the outbox (2.10).
   - ERPNext call fails: timeout, connection refused, any non-2xx status (5xx; 401/403 for a revoked key, E22; 417 for an uncaught validation error), or a 2xx body without a known `code` → `answerCallbackQuery("Welcome Aboard is temporarily unavailable, so your choice may not be saved. Check this message in a minute: if the buttons are still there, press again.", show_alert=true)`. The text does not promise "nothing changed": after Activepieces gives up waiting, ERPNext may still commit, and then the outbox edits the message (T38 review). Then a short alert with the HTTP status goes to the admin's Telegram chat (`ADMIN_CHAT_ID` flow variable), so a down ERPNext (E7) or a revoked API key (E22) does not go unnoticed.
   - `message` with `/start <token>` → `link_telegram` (with `chat.type`) → reply with the result. ERPNext call failures take the same branch as above, with the reply "Welcome Aboard is temporarily unavailable. Press Connect Telegram in Welcome Aboard again in a minute." (owner's choice, P3 review). Pressing Start again would not help: the token is spent before any check.
   - `message` that is a reply with text (`reply_to_message.message_id` and `text` present, text not starting with `/`), routed after `/start <token>` → `add_decision_reason(chat_id, message_id, telegram_user_id, text)` → send ERPNext's `reply` as plain text for `saved`, `not_allowed` or `not_linked`. Anything else takes the unavailable branch: "Welcome Aboard is temporarily unavailable, so the reason may not be saved. Send it again in a minute.", then the admin alert and Fail Flow (Q7, E31, E32; T34).
   - `callback_query` with other data → `answerCallbackQuery` without text (router branch "Other button", T20, live).
   - `/start` without token, `/help`, anything else → static help text with the ERPNext link.
3. Telegram already got 200 from the async trigger, so a run's result never causes redelivery. Business outcomes end green; the unavailable branch ends the run as failed after the toast and the alert (Flow Helper "Fail Flow"), so it also stands out in run history.

### 3.4 Message templates (bot language: English, Q11 decided)

New request:

```
🔐 Access request ACR-2026-00012

Employee: Ivan Petrov, QA Engineer (Mobile)
Requested by: Anna Smirnova
Type: New hire · Project: Phoenix
Services:
 • Jira: Write
 • GitLab: Write
 • Test environment: Read
Needed by: 10 Dec 2026
Reason: Joins the Phoenix team on Monday

[ ✅ Approve ]  [ ❌ Reject ]
[ Open in ERPNext ↗ ]
```

Reminder (T26): a reply to the round's delivered message in the approver's current chat, sent once per round after the reminder delay. It has the same buttons and, after a decision, the same status line as the original:

```
⏰ Reminder: access request ACR-2026-00012

…the same request lines…
⏳ Waiting for your decision until 06 Dec 2026 14:05

[ ✅ Approve ]  [ ❌ Reject ]
[ Open in ERPNext ↗ ]
```

After a decision (the same message is edited, decision buttons removed, the URL button stays):

```
…original text…

✅ Approved by you · 03 Dec 2026 14:05
```

Status lines. The last line of an edited message and the toast for an outdated press come from this one list (one template in git, F2):

- `✅ Approved by <name> · <time>` (`✅ Approved in ERPNext by <name> · <time>` when decided in the desk)
- `❌ Rejected by <name> · <time>. Reply to this message to add a reason (optional).`
- `🚫 Cancelled by the requester · <time>` or `🚫 Cancelled, replaced by ACR-…-1`
- `⌛ Expired, not decided before <date>`
- `↪️ Reassigned to <name>`

`<name>` is "you" for the person who decided. The reject reason is stateless: the reply carries the message id, ERPNext finds the request through its outbox rows, so no "waiting for reason" state exists anywhere.

Result codes and toasts (`answerCallbackQuery`):

| Code | When | Toast | Alert? |
|---|---|---|---|
| `done` | Transition applied | "Approved ✅" / "Rejected ❌" | no |
| `outdated` | Authorized presser (3.5), and the pressed message's round ≠ current round or the action is no longer open (double press, already decided, cancelled, expired, reassigned) | The current status line, e.g. "Already rejected by Maria Ivanova · 14:02" | no if the presser made that decision, otherwise yes |
| `not_allowed` | The presser is neither the current approver nor the user the pressed message was sent to, the callback data names another request than the pressed message, or the workflow refused (own request, inactive employee or service). Reveals nothing about the request | "You cannot decide on this request" | yes |
| `not_linked` | The Telegram id is not linked | "Your Telegram account is not linked to Welcome Aboard" | yes |
| `unavailable` (set by AP) | ERPNext unreachable or an unknown answer (3.3) | "Welcome Aboard is temporarily unavailable, so your choice may not be saved. Check this message in a minute: if the buttons are still there, press again." | yes |

After `outdated`, `sync_messages` re-renders the pressed message. `not_allowed` and `not_linked` never touch the message: it belongs to someone else. A new workflow state adds a status line, not a code.

### 3.5 Callback data and the decision API

`callback_data` (max 64 bytes): `wa|<request>|<round>|<action>`, for example `wa|ACR-2026-00012|1|A` (≈22 bytes). Action codes map to workflow actions (`A` = Approve, `R` = Reject). ERPNext builds the buttons from the transitions the approver can take in the current state, so adding a workflow stage needs no flow change. The buttons are computed for the approver, not for the session user: the delivery worker runs as Administrator, and Frappe's `get_transitions` uses the session user's roles and ignores self-approval (v15 source). So the worker keeps only the transitions out of the current state that have an action code, whose allowed role the approver holds, and that pass the self-approval rule and their conditions. Cancel and Expire have no code and never become buttons.

Callback data is **not** trusted: a modified client can send any data. Authorization relies only on `from.id` → Telegram Link → user, checked by ERPNext.

`POST /api/method/welcome_aboard.api.decide_access_request`

- Input: `request`, `round`, `action`, `telegram_user_id`, `chat_id`, `message_id`, `callback_query_id`.
- Caller must be the WA Integration user.
- Steps (inbound pipeline, 2.10): resolve the presser (else `not_linked`) → locate the request from the pressed message's outbox row (chat id + message id); `request` from the callback data is used alone only for an orphan message (E15) → lock the request and read it fresh → authorize: the presser is the current approver or the user the located row was sent to (else `not_allowed`) → the request in the callback data matches the row's (else `not_allowed`) → round and action still open (else `outdated`; the round is the pressed message's own, from its row, and the callback round counts only for an orphan, so forged data learns nothing of a later round) → `apply_workflow` as the presser → `done`, or `not_allowed` when the workflow or `validate_transition` refuses. Authorization comes before the `outdated` check, so a stranger learns nothing about a request's state.
- Business outcomes return HTTP 200 with a `code`. Only real failures return 5xx. This keeps Activepieces runs green for "already decided".
- Answer body: `{"message": {"code": "done|outdated|not_allowed|not_linked", "toast": "…", "show_alert": true|false}}`. WA-2 passes `toast` and `show_alert` to `answerCallbackQuery` unchanged, so every text except the unavailable one lives in ERPNext (T38).

`POST /api/method/welcome_aboard.api.link_telegram`: `token` (the text after `/start `), `telegram_user_id` (`message.from.id`), `chat_id` (`message.chat.id`), `chat_type` (`message.chat.type`), `username` (`message.from.username`, optional) → `{"message": {"code": "linked|token_invalid|already_linked_elsewhere|not_private", "reply": "<plain text>"}}`. WA-2 sends `reply` to the chat without `parse_mode`, so the bot texts live in ERPNext like the toasts; a non-2xx answer or an unknown code takes the unavailable branch (3.3) (T16) (an expired token is simply gone from the cache, so it is invalid; `not_private` also deletes the token, E37). On success, the user's rows of Pending requests that have no `message_id` (Waiting for Link, failed sends) are re-queued for the new chat. Rows whose `message_id` belongs to another chat become Dropped: Telegram counts message ids per chat, so editing one in the new chat would overwrite an unrelated message. `sync_messages` then adds a fresh message for any Pending request that has no live row in the new chat (E12, E13).

`POST /api/method/welcome_aboard.api.add_decision_reason`: `chat_id`, `message_id` (the replied message), `telegram_user_id`, `text` → `{"message": {"code": "saved|not_allowed|not_linked", "reply": "<plain text>"}}`. The replied message's outbox row names the request; with no row the answer is `not_allowed` and nothing is logged. Inside `transition`'s lock only `decided_by` of a Rejected request, replying from their linked chat, may set `decision_comment`. Every refusal gets the same reply and an Info comment on the request. The save runs as the replier with their own rights, like the desk. The same text again saves nothing. Text is trimmed and cut to 1000 characters; blank text is a 417, which only a broken caller sends (T34).

---

## 4. Edge cases

E-numbers are referenced from tracker tasks. "Detect" says how we notice; "Close" says what the system does.

Most rows follow from five invariants that are built once (2.10), not case by case:

- **I1. Every inbound action is re-validated under a row lock through the workflow engine** (`transition` + `validate_transition`): E1, E2, E3, E5, E6, E10, E21, E26, E28, E36.
- **I2. Each Telegram message is a projection of the current state, reconciled by the outbox** (`sync_messages`): E3, E4, E13, E14, E15, E16, E17, E18, E19.
- **I3. Approver and round change only through `start_round`**: E4, E19, E33–E35.
- **I4. Transport carries no authority** (secrets, API key, callback data re-checked): E20, E21, E22.
- **I5. Each delivery is claimed before the call and retried until Sent or Failed, and every stuck or failed delivery is visible** (outbox, Notification 2.9, admin alert 3.3): E7–E9, E11–E13, E22, E23.

Edge-case tasks (P5) therefore mostly demonstrate a case on the live system and record the evidence. Fix work is expected only where a demo fails, and for the standalone cases (E24, E25, E27, E29, E30, E37).

| # | What breaks | How we detect it | How we close it |
|---|---|---|---|
| E1 | **Button pressed twice** (double tap, or press again later) | The action is no longer open when the second call arrives | Row lock serializes concurrent calls. The second call gets `outdated` ("Already approved by you"), no second Version entry; the message is re-rendered |
| E2 | **Two concurrent presses: Approve and Reject** almost at once | Same as E1 | First committed wins; the second gets `outdated` with who and when |
| E3 | **Old message**: request already decided, cancelled, expired | State is final | `outdated` toast with the real state; the pressed message is re-rendered to the final text (also repairs an edit that failed earlier) |
| E4 | **Old message from an earlier round** (request reassigned or resubmitted) | The pressed message's round ≠ current round | `outdated`; the old message shows "Reassigned to …"; while the request is still Pending the toast is the pressed row's `round_status`, read under lock ("↪️ Reassigned to …" or "⌛ Expired …"), as an alert (T25) |
| E5 | **Wrong person presses** (shared device, group chat; a forwarded copy loses its buttons, T09) | `from.id` not linked, or linked to a user ≠ approver | `not_linked` / `not_allowed`, checked before anything else, so the toast reveals nothing about the request; nothing changes; attempt logged as a comment; message not touched. A refusal from a chat that is not the presser's linked chat is noted on the pressed message's request (T24) |
| E6 | **Self-approval** via desk, API or Telegram | The layers in 2.6 | The request is never routed to its owner or beneficiary; `validate_transition` refuses any attempt, which is logged |
| E7 | **ERPNext down** when the button is pressed | AP HTTP call fails or times out | AP answers "temporarily unavailable, your choice may not be saved"; the approver checks the message a minute later and presses again if the buttons are still there (if ERPNext committed after all, the outbox has edited the message). The admin chat gets an alert and the run is marked failed (3.3); the uptime check also fires |
| E8 | **ERPNext down / workers stopped** when the request is submitted | Outbox row stays Queued past `next_attempt_at` | Scheduler retries; the delivery-problems card counts Queued and Sending rows past `next_attempt_at` (section 5). A stopped scheduler is not noticed inside ERPNext: that is the stretch health job (T37); until then the runbook checks it |
| E9 | **Activepieces down** on submit | WA-1 call refused or times out | Outbox retries with backoff (1, 5, 15, 60 min …); after N attempts Failed, the Notification (2.9) tells Access Admin; the approver can decide in the ERPNext desk |
| E10 | **Activepieces down** when the button is pressed | Telegram cannot deliver the webhook | Telegram keeps updates for up to 24 h and redelivers. The late callback is processed against the current state; the expired callback query toast is ignored; `sync_messages` updates the message. `getWebhookInfo` checked by the runbook |
| E11 | **Telegram API down** or rate limit on send/edit | WA-1 returns Telegram's 5xx or 429 | Outbox retries (respecting `retry_after`); decisions in ERPNext are not blocked by Telegram |
| E12 | **Approver blocked the bot** | 403 from Telegram | Outbox row Failed with `error_code` 403; the Notification (2.9) tells the approver and Access Admin; the ToDo is already in ERPNext, so a decision in the desk is still possible. Connecting Telegram again sends fresh messages to the new chat (3.5) |
| E13 | **Approver not linked at all** (likely in review: the reviewer skips step 0) | No Telegram Link when `sync_messages` runs | Submit allowed; outbox row Waiting for Link; the request form shows "Waiting: the approver has not connected Telegram" (`telegram_status`, 2.2); the approver gets a bell notification and the ToDo in ERPNext; the dashboard counts it. When the approver links Telegram, `link_telegram` re-queues the waiting rows, so a skipped step 0 costs a minute, not a silent bot. The minute job `approval.deadlines.run` also syncs Pending requests whose current row still waits while the approver has a link, which closes the race with a first link (P5 review) |
| E14 | **Deadline passed** without decision | Scheduler finds Pending with `expires_at` < now | Expire through `transition`, as Administrator by the minute job `approval.deadlines.run`, one request per transaction; a race lost under the lock leaves no history note, a failure goes to the Error Log and the job moves on; the message shows "Expired"; requester notified (2.9); later presses get `outdated`. Reminder at 24 h (Q8): the same job syncs Pending requests past the delay that have a delivered message and no reminder yet (T26) |
| E15 | **Duplicate Telegram message** (the WA-1 call timed out after Telegram had sent, the row was retried) | A press carries a message id that no outbox row knows | The row keeps the second message. The orphan is recorded as a new row on its first press by the current approver in their linked chat (2.10) and kept up to date from then on. Overlapping workers cannot cause duplicates: rows are claimed before the call |
| E16 | **Request cancelled after sending** | Cancel transition (the cancel hooks, 2.10) | The message shows "Cancelled by the requester", buttons removed; the ToDo is closed and unsent rows are Dropped; later presses get `outdated` |
| E17 | **Request changed after sending** | Not possible: submitted docs are locked | Change = Cancel + Amend (Amend permission If Owner; internal fields are No Copy, 2.2), which creates a new document and a new message. Submitting the amendment also syncs the original, whose message then shows "Cancelled, replaced by ACR-…-1" |
| E18 | **Decided in ERPNext desk** while the Telegram message is open | Workflow transition with channel ERPNext | The message shows "Approved in ERPNext by …" |
| E19 | **Approver changes** (left, on leave, wrong person) | Admin uses Reassign; approver user disabled | `start_round` with the new approver: new round, the ToDo moves to the new approver, the old message shows "Reassigned to …", a new message goes out; `validate_transition` refuses disabled users |
| E20 | **Forged request to Activepieces webhooks** | Missing or wrong secret header | WA-1: HTTP 500 and a failed run, nothing sent. WA-2: 200 to the caller and no run (3.2, 3.3). Secrets are long random values, rotatable |
| E21 | **Forged callback data** from a modified client | Data does not match an existing request/round/action, or presser not authorized | Validation in ERPNext; callback data carries no authority. The request is taken from the pressed message's outbox row, so data naming another request gets `not_allowed`. A presser who is not the approver gets `not_allowed` before the request's state is read into the answer |
| E22 | **Integration API key revoked or wrong** | 401/403 from ERPNext | Treated like E7 for the user; the admin chat gets an alert with the 401/403 status (3.3); admin fixes the connection. Shown on the host with the integration user disabled: 401 (2026-12-08) |
| E23 | **Notification sent before the transaction committed** (or rolled back after) | — (prevention) | Outbox job enqueued with `enqueue_after_commit`, so AP never sees an uncommitted request |
| E24 | **Unsafe characters in user text** (`<`, `&` in justification) break Telegram HTML parsing | 400 "can't parse entities" | Escape all user text; truncate to the 4096-char limit |
| E25 | **Link token leaked or reused** | Token missing from the cache | One-time token in `frappe.cache` with a 15-minute TTL, deleted on use; the bot names the linked ERPNext user; re-linking replaces the previous Telegram account |
| E26 | **Beneficiary is not an active employee** (status Left) or service disabled | Validation on submit, `validate_transition` on decide | Submit blocked; a decide returns `not_allowed`; admin cancels |
| E27 | **Duplicate request** for the same employee and service while one is Pending | Validation on submit | Warning with a link to the existing request (not a hard block) |
| E28 | **Expiry and a button press at the same moment** | Both go through `transition` (row lock) | Whoever commits first wins; the other gets `outdated` |
| E29 | **Host reboot** before or during review | Services not running | Operations list in 7.6 (restart policy, reboot test, uptime check) |
| E30 | **TLS certificate expires** (Telegram refuses webhooks without valid TLS) | Certificate expiry date | Caddy renews automatically; checks in 7.6 |
| E31 | **Reject reason from the wrong person or on the wrong message** (reply from a forwarded copy, reply to an approved or pending request, reply to a message we have no record of) | Inbound pipeline: reply's chat/message id not found, request not Rejected, or presser ≠ `decided_by` | Refused with `not_allowed` and one bot reply that reveals nothing about the request; nothing stored; an Info comment on the request when the replied message is one of its messages (T34: local; live on the host 2026-12-08, a reply on an approved request refused and logged) |
| E32 | **Several reason replies** or a very long one | — | Every reply overwrites `decision_comment`; the same text again saves nothing (no Version); `track_changes` keeps earlier values. Text is cut to 1000 characters with "…", and the bot says it was shortened (T34: local; live on the host 2026-12-08, each new reason kept in the history, quotes and line breaks intact) |
| E33 | *(stretch, T36)* **Delegate is the requester or the beneficiary** | Same resolution rules as for the line manager | Delegate skipped, fallback approver used; never routed to the owner (closes a self-approval hole that delegation opens) |
| E34 | *(stretch, T36)* **Delegation chains or cycles** (A → B, B → A) | Delegate's own delegation | Only one level is followed; overlapping delegations for one approver rejected on save |
| E35 | *(stretch, T36)* **Delegation starts while requests are pending** | Delegation save / daily job | Pending requests move to the delegate through `start_round`; the approver's old buttons become outdated (E4) |
| E36 | **Resubmit pressed twice**, on a request that is no longer Expired, or after `needed_by` has passed | Frappe's modified-timestamp check and the workflow state; `validate_transition` for the deadline | The second call is refused (stale document or no longer Expired); one new round, one new message. After the deadline Resubmit is refused with "Cancel and amend with a new date" |
| E37 | **Linking from a group chat** (`/start <token>` sent where the bot is a group member) | `chat.type` is not `private` | `not_private`: nothing is linked and the token is deleted, because the group has seen it; the bot asks to connect again from a private chat (2.7). Approval messages never go to a group |

---

## 5. Manager dashboard

All standard ERPNext tools, bundled into a **Workspace "Welcome Aboard"** visible to Access Manager and Admin.

| Metric | Tool |
|---|---|
| Pending now | Number Card, Count, `workflow_state = Pending Approval` |
| Overdue pending (past `needed_by`) | Number Card with filter |
| Approved / Rejected / Expired, last 30 days | Number Cards, Count with date filter |
| Average time to decision, hours (last 30 days) | Number Card, Average of `decision_hours`, filtered to Approved and Rejected (other states have no decision time) |
| Requests per week | Dashboard Chart, Count, time series on `first_submitted_at` |
| Status distribution | Dashboard Chart, Group By `workflow_state` (donut) |
| Average decision time trend | Dashboard Chart, Average of `decision_hours`, time series on `decided_at`, same filter |
| Requests by service | Query/Script Report with chart (Group By charts work on parent fields only, verify). **Stretch (T37)** |
| Per approver: count, approval rate, median and p90 time, open items | Script Report "Access Request Analytics". **Stretch (T37)** |
| Telegram delivery problems | Three Count Number Cards on Access Request Notification, because a card ANDs its filters (T29): Waiting for Link; Failed in the last 7 days; Queued or Sending rows whose `next_attempt_at` is more than 10 minutes old (dynamic filter on `system_datetime()`, verify). Added after T17. Never-sent rows become Dropped when the request leaves Pending, so they do not count forever |
| Pending list oldest first | Saved Report view, shortcut on the workspace |

Shortcuts on the same workspace: Awaiting My Decision, Pending Requests (Oldest First), Connect Telegram, Access Services. New Access Request and My Requests were dropped (owner, 2026-12-06): an Access Manager cannot create requests, and Frappe shows a shortcut to anyone with read, so it would only lead to a permission error.

Requesters get their own workspace, **My Access Requests**, shown to Access Requester only: New Access Request (opens the new form) and My Access Requests (the list the permission hooks already limit). The seed makes it the default workspace of the demo employees, so login opens it instead of ERPNext's Home; managers land on Welcome Aboard (Frappe v15 login goes to the user's default workspace, `auth.py`). The new form fills in the user's own Employee (deploy 3, owner 2026-12-08).

Built in T29 (live): six cards (Pending Now, Overdue Pending, Approved / Rejected / Expired (Last 30 Days), Avg Hours to Decision (Last 30 Days)), three charts (Requests per Week, Request Status Split, Avg Hours to Decision per Week) and the report Pending Requests (Oldest First). The 30-day cards use the static Timespan filter "last 30 days", so they need no dynamic filter. Percentage stats are off: Frappe compares with rows created before yesterday, which means nothing for state counts. Charts never count cancelled requests. Every number is computed under the viewer's permissions, and each one equalled a direct SQL count, edge rows included. The records are non-standard with an empty module and ship as fixtures listed by name, so a card an admin adds later is not overwritten on migrate, and developer mode writes no files for them. Overdue Pending stays near 0 by design (`expires_at` is at most the end of `needed_by`, Q8): a non-zero value means the expiry job (T26) is late. The two weekly charts are full width and show the last month: frappe-charts 2.0.0-rc27 skips x labels when they do not fit but always keeps the last one, so a quarter of weekly labels at half width made the last two overlap (owner's walk, 2026-12-08). Request Status Split is a donut (owner's preference, 2026-12-08). Group By orders slices by count, so a color follows the slice's rank, not its status: frappe-charts' default colors gave Expired green. Its custom_options colors are blue, teal, purple and grey, none of which reads as good or bad. A legend item is a fixed 150 px, so "Pending Approval" can touch the next label when it is not the smallest slice (cosmetic, accepted). Card numbers use a darker amber and green, because Frappe paints the number itself in the card color and the lighter ones were below 3:1 on white (dataviz review, owner 2026-12-08).

---

## 6. Where Java is needed and where ERPNext is enough

Java is the owner's preference, not a requirement of the task. Honest assessment: **the process itself needs no Java.** ERPNext covers storage, workflow, permissions, history, scheduling and dashboards; Frappe customizations are Python by nature. Activepieces covers transport with low-code steps (and TypeScript code steps if needed). A Java service in the request path would add a fourth moving part, a new failure point and a second place for business rules, against the "ERPNext is the source of truth, Activepieces is transport" principle.

| Piece | Tool |
|---|---|
| DocTypes, Workflow, roles, Notifications, Number Cards, Charts, Workspace, Projects tracker | Standard ERPNext UI, exported as fixtures |
| Decision API, linking API, outbox, expiry and reminders, permission hooks, analytics report | Frappe app (Python), because it must run inside the transaction of the source of truth |
| Telegram delivery, routing, error replies | Activepieces |
| End-to-end and edge-case verification against the live system | **Candidate for Java** |

**[Fork F7] Java**

| Option | Pros | Cons |
|---|---|---|
| A. No Java; say so in the interview with the reasoning above | Simplest; no artificial parts; the task does not require Java, so reviewers do not expect it | The owner's wish to use Java goes unmet |
| B. Java E2E test harness (`java/e2e`, JUnit 5 + `java.net.http`): creates requests through the ERPNext REST API as the test users and simulates Telegram updates by POSTing signed callback updates to WA-2 (with the real secret token, fake `from.id`), then asserts ERPNext state, history and outbox rows. Case list: T31 | Real value: edge cases are re-checked in minutes after every change and before the review; outside the request path, so it cannot break production; a good interview artefact | Needs time after the happy path (JDK 21 and Maven are already installed in WSL); editing real Telegram messages from fake updates fails harmlessly |
| C. Java microservice in the path (for example a Telegram gateway or reconciler) | Shows Java service skills | Duplicates Activepieces' job or ERPNext's scheduler; extra failure point; contradicts the brief |

**Decision (2026-12-03): B, as a stretch task.** The core process, edge cases and submission come first; the harness is built only if time remains. Test runs create real requests on the live system, so they use dedicated `e2e-*` users and the dashboard cards exclude them by filter.

---

## 7. Deployment (Docker Compose on the owner's server or Google Cloud)

### 7.0 Access to the server

**Host change (2026-12-03).** The system runs on the owner's own server (chosen 2026-12-06), not on the provided VM: no access to that VM came with the brief. The submission message states where it runs and why. Everything below applies to whichever host is chosen; "VM" means that host. The owner runs every step on the server by hand (Decision log: Deploy), so the SSH access procedure below is optional, and "scripts run over SSH" means the owner runs them from `deploy/` on the host.

Needed before any deploy step (T02):

| Item | Why | Source |
|---|---|---|
| Public IPv4 address | Browser access; Let's Encrypt HTTP-01 challenge; Telegram delivers webhooks only to IPv4, ports 443, 80, 88 or 8443 | Owner's server or Google Cloud console |
| Root or sudo SSH login (password or provider key) | Packages, Docker, firewall. On the owner's server there is none: Docker is rootless and root steps go to the server admin (Decision log: Host) | Owner's server or Google Cloud console |

Everything else is checked on first login instead of asked: CPU, RAM, disk (`nproc`, `free -h`, `df -h`), OS (`lsb_release -a`), public IP on the interface or behind NAT (`ip -4 addr`), and whether the provider firewall lets 80/443 in (`curl` from WSL once Caddy answers).

Outbound network is checked on the same first login, because the install plan depends on it: `curl -sI` to `api.telegram.org`, `registry-1.docker.io` and `ghcr.io` (Activepieces images), `github.com` (bench, apps), `pypi.org` and `registry.npmjs.org` (Frappe dependencies), `acme-v02.api.letsencrypt.org` (certificates). Any of them blocked or very slow from the VM's network changes F8 (mirrors, another image source) and is recorded in the Decision log before T04 starts.

Access procedure. The root password never goes into chat, git or the tracker:

1. A dedicated key pair in WSL: `ssh-keygen -t ed25519 -f ~/.ssh/welcome_aboard_vm -C welcome-aboard-deploy`.
2. The owner installs the public key once from their own terminal: `ssh-copy-id -i ~/.ssh/welcome_aboard_vm.pub root@<ip>` (the password is typed there).
3. Host alias `wa-vm` in `~/.ssh/config`; all scripts and commands use `ssh wa-vm`.
4. Deploy scripts live in `deploy/` and run over SSH from WSL, so every server change is reproducible from git. A manual fix on the VM is copied back into the scripts the same day.

SSH hardening: key-only (`PasswordAuthentication no`) + fail2ban, because the host is ours (Decision log, F10).

### 7.1 Sizing

ERPNext (MariaDB, Redis, workers) needs about 3–4 GB RAM under light load; Activepieces with Postgres and Redis about 1–2 GB; building the custom ERPNext image needs a few GB more for a short time. Target: 4 vCPU / 8 GB / 50 GB. Minimum workable: 2 vCPU / 8 GB, or 4 GB + 4 GB swap with slow image builds. On Google Cloud this is an `e2-standard-2` or `e2-standard-4` class machine.

Only two image builds are planned (first install and the final release, 7.2). On a small host, stop Activepieces during a build. If memory is tight, one queue worker for all queues instead of `queue-short` + `queue-long` saves a few hundred MB.

### 7.2 Install method

**[Fork F8] How to install**

| Option | Pros | Cons |
|---|---|---|
| A. ERPNext natively with bench (production setup: nginx + supervisor); Activepieces with its official docker compose; one nginx in front | bench is the most documented ERPNext path; custom app iteration is `git pull && bench migrate`; easy debugging | Two styles of deployment on one host; Python/Node/MariaDB on the host |
| B. Everything in Docker: `frappe_docker` with a custom image that includes `welcome_aboard`, Activepieces compose, one reverse proxy in front | Uniform, isolated, reproducible from compose files | Every app release means an image rebuild (slow on a small host); more layers to debug; RAM overhead |
| C. ERPNext easy-install script (it wraps `frappe_docker`) | Fastest first install | Same rebuild cost as B for the custom app; less control |

**Decision (2026-12-03): B, everything in Docker Compose** (owner's choice): one deployment style, all compose files in git, familiar model (an image is like an executable JAR with its runtime). The custom app lives inside the ERPNext image, so a release means an image rebuild (10–20 min); during development the app source is bind-mounted, so a Python change needs only a container restart (verify in T04). Versions: ERPNext/Frappe image of the latest stable major, pinned by exact tag; Activepieces pinned by exact tag, never `latest`.

bench is still used, inside the container: `docker compose exec backend bench --site <site> migrate | backup | console | execute`.

Outline (scripts go to `deploy/`, idempotent where practical):

1. Base host: SSH by key (7.0), `ufw` (22, 80, 443 only), swap, timezone, `unattended-upgrades` for security patches only, Docker Engine + compose plugin, outbound checks from 7.0.
2. DNS: A records `erp.<domain>` and `flows.<domain>` → host IP (F9), set by the server admin, who holds the domain's DNS (Decision log: Host).
3. Reverse proxy, two layers (Decision log: Proxy). The server admin's Caddy holds 80/443: it gets and renews the Let's Encrypt certificates for both names (Telegram requires a valid certificate on port 443/80/88/8443), redirects HTTP to HTTPS and forwards both names, Host header kept, to our Caddy at `127.0.0.1:18480` (`CADDY_HOST_PORT` in `deploy/stack.env`); the admin's Caddy is a host process, so it reaches the host's loopback (checked from outside 2026-12-07: sign-up answers our Caddy's 404 with our HSTS header through both layers; Let's Encrypt certificates for both names until 2027-03-07). Our Caddy runs on its own Docker network `welcome-aboard-proxy` (a generic `proxy` network of another stack would let that stack bypass Caddy) and serves plain HTTP: `erp.<domain>` → ERPNext `frontend:8080`, `flows.<domain>` → Activepieces. It is the only container that publishes a port, so nothing bypasses its rules: overrides remove the `ports:` of the ERPNext and Activepieces compose files (the official Activepieces compose publishes `8080:80`); a debug port, if ever needed, binds to `127.0.0.1`. Webhooks are an allow-list: only WA-2's exact `/api/v1/webhooks/<id>` passes, with a 1 MB body cap; every other flow, WA-1 included, gets 404 on all its routes, and so does `/api/v1/authentication/sign-up` (AP5). IPv4 only (A records, no AAAA), HSTS on both names; our Caddy takes the client address only from the admin's Caddy (`trusted_proxies` with the proxy network's gateway, strict), sends ERPNext only that address in `X-Forwarded-For` and Activepieces in `X-Real-IP`; its HSTS header replaces the ERPNext frontend's own. `PUBLIC_DOMAIN` in the host's secrets file switches `deploy/dc.sh` to host mode (each stack's `compose.host.yaml`, the `caddy` stack); locally it stays empty and nothing changes (T06).
4. ERPNext: `frappe_docker` production compose (base compose + MariaDB and Redis overrides, no bundled Traefik), pinned tag. The `welcome_aboard` repository is scaffolded first (T11), so the custom image `welcome-aboard-erpnext:<tag>` is built once at install from `apps.json` (erpnext + welcome_aboard), and the site is created with both apps (`bench new-site`, `install-app erpnext welcome_aboard`); no stock-image detour. Setup wizard (Company, timezone, currency). Scheduler and queue workers are their own containers. The site's `host_name` is set to `https://erp.<domain>`: a background job builds the "Open in ERPNext" link with `get_url`, which otherwise gives `http://<site>:<port>` (T38). The site itself is named `erp.<domain>`: Frappe's realtime needs the Host to equal the Origin host name, and the frontend nginx rewrites Origin to the site name. Behind Caddy the frontend trusts the forwarded proto and real IP (`TRUST_UPSTREAM_FORWARDED_PROTO`, `UPSTREAM_REAL_IP_ADDRESS`) and gunicorn takes the https scheme (`FORWARDED_ALLOW_IPS`), so session cookies get Secure and the login lock (10 failures per IP) sees the real client (source, T06; checked on the host).
5. Dev loop: a clone of `welcome_aboard` on the host is bind-mounted into `backend`, `queue-*` and `scheduler` from day 1, with `developer_mode` on, so DocTypes created in the UI are written as files straight into the app; Workflow, Roles, Notifications, Number Cards and Workspace go out as fixtures. Edit the host clone (VS Code Remote-SSH, or rsync from WSL on save), restart only the affected container, run `bench migrate` when the schema changes. Fixtures and flows are exported and committed once per task. Release: rebuild the image once for submission (T33) and run without the bind mount.
6. Activepieces: official compose with Postgres and Redis, pinned tag, attached to `welcome-aboard-proxy`, `AP_CLIENT_REAL_IP_HEADER=x-real-ip`, `AP_FRONTEND_URL=https://flows.<domain>`, telemetry off, webhook timeout set, execution-data retention set.
7. Internal calls: ERPNext and Activepieces reach each other over the shared Docker network `welcome-aboard`, not through the public URLs. Activepieces calls `http://erpnext:8080` (the `frontend` alias; `FRAPPE_SITE_NAME_HEADER` maps every Host to the site). Only `frontend` and the queue workers are on that network, not the web `backend`, so every call to Activepieces runs in a background job (T38, live). Only browsers and Telegram go through Caddy.
8. Telegram: create bot, `setWebhook` to WA-2 with `secret_token` and `allowed_updates`.

### 7.3 Domain and HTTPS

**[Fork F9] Domain**

| Option | Pros | Cons |
|---|---|---|
| A. Own domain: `erp.<domain>`, `flows.<domain>` | Clean links in the submission; full control | Needs a domain and DNS access |
| B. Wildcard DNS service (`erp.<ip>.sslip.io`, `flows.<ip>.sslip.io`) | Free, instant, Let's Encrypt works in practice | Depends on a third-party DNS service; shared rate limits; ugly URLs |
| C. IP only with a self-signed cert | No DNS | Browser warnings for reviewers; Telegram needs the cert uploaded; looks unfinished |

**Decision (2026-12-03): A**, the owner's existing domain.

### 7.4 Secrets

| Secret | Lives in | Never in |
|---|---|---|
| Telegram bot token | Activepieces connection (encrypted with `AP_ENCRYPTION_KEY`), and in plain text in the Custom API Call steps of the stored flow versions (T09 review); host `.env` (`TELEGRAM_BOT_TOKEN`, read by `set-telegram-webhook.sh` for `setWebhook`) | ERPNext, git |
| Telegram webhook `secret_token` | WA-2 flow (Header Auth against the variable), and in plain text in every WA-2 run's trigger output and in its sample data (T38 review); host `.env` (`TELEGRAM_WEBHOOK_SECRET`, sent with `setWebhook`) | git |
| ERPNext → AP shared secret | Welcome Aboard Settings (Password field) and WA-1 | git |
| ERPNext integration API key/secret (user `activepieces@welcome-aboard.example`, role WA Integration only) | Activepieces variable `ERPNEXT_API_TOKEN` as `<key>:<secret>` (AP1); host `.env` `ERPNEXT_API_TOKEN`, so the export cleaner can catch it (AP3). On the host the user's Restrict IP is `172.18.`, the `welcome-aboard` subnet, pinned when `deploy/lib.sh` creates the network, so a recreated network cannot silently break every press (T28; Frappe v15 matches it as a prefix of the first X-Forwarded-For address, and a forged header from outside still gets 401) | git |
| `AP_ENCRYPTION_KEY`, `AP_JWT_SECRET`, Postgres password | Activepieces compose `.env` on the host, mode 600 | git |
| MariaDB root, site admin password, Frappe `encryption_key` | ERPNext compose `.env` and `site_config.json` in the sites volume | git |
| Reviewer account passwords | Submission message only | git, tracker |
| Site `db_password` (MariaDB user of the site) | `site_config.json`, and in plain text in Frappe's `database.log` (`CREATE USER … IDENTIFIED BY`, at new-site and restore; same volume and readers as `site_config.json`, not served, so left as is; T28) | git |
| Host backup sets (7.5) | `~/wa-backups` on the host, 700/600: `site_config.json` with `encryption_key` and `db_password`, the bot token inside the Activepieces dump | git, any served folder |
| Tracker API token (owner's user, System Manager) | WSL `.env` `TRACKER_API_TOKEN` only | git, the host |

The repo carries `.env.example` with names and comments only. A copy of the critical keys (Frappe `encryption_key`, `AP_ENCRYPTION_KEY`) is kept outside the VM (password manager): without them, backups cannot decrypt stored passwords and connections.

Upstream risk (T09 review, source): Activepieces pieces-common 0.12.5 and telegram-bot 0.9.4 (the latest) set `NODE_TLS_REJECT_UNAUTHORIZED=0` on every HTTP request, for the whole worker process. Outbound HTTPS from the worker is not verified, and the bot token travels in the URL, so whoever can intercept the host's outbound traffic can read it. A flow cannot fix this. Mitigation: a host with a trusted outbound network, ERPNext calls only over the internal network, and a new bot token after the review (T28, T33).

Rotation after the review (T28, T33): the reviewers' read-only Activepieces account (AP4) still reads run data, where WA-2's trigger keeps the webhook secret header, and the flow definitions, whose Telegram steps keep the bot token in their form cache; with the webhook secret anyone can forge a press as any approver. So the bot token, `TELEGRAM_WEBHOOK_SECRET` and `ERPNEXT_API_TOKEN` are replaced together, and every copy is checked against the new value. Optional (T28): the proxy lets the WA-2 path through only from Telegram's published webhook ranges.

### 7.5 Backups and recovery

- ERPNext: nightly `bench --site all backup --with-files` from the owner's crontab (`deploy/backup.sh`, runbook "Host: backups"), plus a manual one before risky migrations; the set is written outside the sites volume and copied out.
- Activepieces: nightly `pg_dump -Fc` from the Postgres container by the same script.
- Rotation keeps the 7 newest complete sets of each app, counted rather than aged, so failed nights never push a good set out (T08). A set holds secrets (site config with `encryption_key`; the bot token in the dump): folders 700, files 600, under the home folder, which no web server serves.
- The Activepieces dump holds the bot token in plain text (7.4). On 2026-12-08 a set was 1.2 MB for ERPNext and 274 MB for Activepieces (its database 744 MB a day after install). Flows are also exported as JSON into `activepieces/flows/` in git at the end of each task.
- Move to the host (Decision log: Migrate): ERPNext from a local backup with the site's `encryption_key`; Activepieces fresh, with the flows imported from git.
- Off-site copy and restore drill: **deferred** (Q10). Local backups protect against our own mistakes (a bad migration), not against losing the host.

### 7.6 Operations

The single list of what keeps the system up; other sections refer here.

- Autostart: Docker service enabled, `restart: unless-stopped` on every container; one real reboot test in T33 (E29).
- Exposure: only 22, 80 and 443 answer from outside, because only Caddy publishes ports (7.2); checked in T28 from inside the host (`ss`, listening sockets) and from outside for our ports; no external scan, because the server is the admin's and a scan could get the owner's address blocked (owner, 2026-12-08).
- External uptime check of both URLs (Q13, E29), set up early (T30) so it also watches the host during development: UptimeRobot (free, 5 min, e-mail) on `https://erp.<domain>/api/method/ping` and `https://flows.<domain>/api/v1/health`. The ERPNext monitor must use GET: UptimeRobot's default HEAD gets 403, because a Frappe v15 whitelisted method allows only GET, POST, PUT and DELETE by default (`frappe.whitelist`, `handler.is_valid_http_method`). So it is a Keyword monitor (it sends GET; down when `pong` is missing), not an HTTP(s) one, which kept sending HEAD on the free plan (2026-12-08).
- Certificates: Caddy renews automatically; the runbook checks the expiry date and Telegram `getWebhookInfo.last_error_message` (E30, E10).
- Disk and memory: swap, Activepieces execution-data retention, backup rotation.
- Freeze: no upgrades or risky changes in the last days before review; a provider snapshot before review if available.
- Health job (stuck outbox rows, scheduler alive, webhook info) with an admin notification: **stretch (T37)**; check first whether Frappe's built-in System Health Report covers it. Until then: the delivery-problems number card and the runbook.

### 7.7 Live and usable for reviewers

The system "works for reviewers" when a stranger with only the submission message can do every review step (access, end-to-end run, permissions and failures, tracker) without asking us. Five things make that true.

**1. Reachable.** Two HTTPS URLs with valid certificates (7.3) and the bot link `t.me/<bot>`. No browser warnings, no ports in URLs. Valid TLS is also a hard requirement for Telegram webhooks.

**2. Accounts.** Created by an idempotent seed script (written in T14, re-run in T32): `bench --site <site> execute welcome_aboard.demo.seed`, sets A and B by default. It creates `<login>@welcome-aboard.example` with user name `<login>` and turns on "Allow Login using User Name" in System Settings, so reviewers type `manager-a`. The managers get Tracker Reader when the role exists (T07). A rerun prints "nothing to change" or repairs drift: a disabled user, a missing role, a ticked `create_user_permission`. The seed sets no passwords: the owner sets each with `docker exec -it erpnext-backend-1 bench --site <site> set-password <email>`, which prompts. Passwords only in the submission message, never in the public repo.

| Login | System | Roles | Used for |
|---|---|---|---|
| `manager-a` | ERPNext | Access Manager, Access Approver, Tracker Reader | Dashboard, all requests, tracker; receives approvals in Telegram |
| `employee-a` | ERPNext | Access Requester; Employee record with `reports_to` = manager-a | Creates requests; shows "sees only own, cannot approve own" |
| `manager-b`, `employee-b` | ERPNext | Same | A second reviewer at the same time (F11) |
| Activepieces login | Activepieces | See below | Flows and run history |
| Server | SSH | Key-based access on request | Only if the reviewer wants it |

Activepieces: reviewers get a read-only account (AP4). The Community Edition has no UI for project roles, but an admin can invite a Member by link (no SMTP needed), and a Viewer row in `project_member` gives that Member read access to the flows' project; the invited reviewer signs up once through the sign-up tunnel (activepieces/README.md). Sign-up is never reachable from outside (AP5). Flows are exported to git and Postgres is backed up nightly, so an accidental edit is restored in minutes (runbook).

**3. Telegram onboarding (the non-obvious step).** The reviewer receives the approval in their own Telegram, so before the first request two things must be true: the reviewer has pressed Start in the bot (a bot cannot message a user who never did), and ERPNext knows this Telegram account belongs to `manager-a` (needed to check who pressed the button). One action does both: log in as `manager-a` → **Connect Telegram** → the bot opens → Start → the bot replies "Linked to manager-a". The README makes this step 0. If a reviewer skips it and creates a request first, the request form shows "Approver has not connected Telegram", and the message arrives as soon as the approver connects (E13).

Two traps the README explains:

- The reviewer plays two roles with one Telegram account: requester in ERPNext (`employee-a`) and approver in Telegram (`manager-a`). Without a note, approving "your own" request from "your" Telegram looks like self-approval. The README says: your Telegram acts as manager-a.
- One Telegram account ↔ one ERPNext user. If two reviewers link to the same manager account, the second link takes over the notifications. Hence sets A and B.

**[Fork F11] Reviewer onboarding**

| Option | Pros | Cons |
|---|---|---|
| A. Connect Telegram button (F6a-A) + two demo sets (A, B) | Same path a real approver uses; linking is shown as part of the design; parallel reviewers do not collide | One extra step for the reviewer |
| B. Same button, one demo set | Simpler instructions | Two reviewers at once take each other's notifications |
| C. Static link code in the submission message (`/start <code>` binds to manager-a) | No ERPNext login needed before Telegram | A shared static secret; a second linking path to secure and test; does not show the real flow |

**Decision (2026-12-03): A.**

**4. Stays up until the review is over.** Everything in 7.6 applies. Specific to reviewers: their activity is not cleaned up (it is real history), and a broken demo state is restored by re-running the seed script.

**5. Review script.** `README.md` and `docs/review-script.md`: links, logins (no passwords), step 0 (connect Telegram), then the review steps in the order the reviewer runs them, each with "what you should see": approve, reject, log in as the employee, press the button again, open an old message.

---

## 8. Task breakdown (ERPNext Projects)

Tracker conventions:

- Project "Welcome Aboard" in ERPNext Projects. Phases are group tasks (`is_group`), work items are child tasks with **Depends On** filled.
- Task description template: **Result** (what exists after), **Done when** (checkable criterion), **Notes** (decisions, surprises).
- Status flow: Open → Working → Pending Review (works on the live system, not yet re-checked) → Completed. Dropped work: Cancelled with a reason, never deleted.
- Plan changes: a comment on the affected task ("Plan change: … because …") and new tasks prefixed `Plan change:`. Edge-case tasks reference E-numbers from section 4.
- Assignment: a work item is assigned (Assign To) to whoever works on it when it moves to Working; phases stay unassigned. ERPNext closes the assignment when the task is Completed.
- A phase is Open until one of its tasks starts, Working while any of its tasks is not closed, and Completed when all are Completed or Cancelled.
- Reviewers read the tasks in plan order through the saved report "Welcome Aboard tasks in plan order" (sorted by task name, that is creation order), linked from the README; a task added later (T39) comes last. A tree sort (`lft`) was dropped: in v15 a saved Report Builder report then shows "Not Saved" or loses the sort (`sort_selector.js` adds a `name` tie-breaker to every other field). Projects → Task opens each user's last view, not this report.
- Comments and Notes are one or two short sentences in plain English for colleagues: what happened and why. Hashes, versions and internals stay in git and this plan.
- Tasks done before the tracker exists (P0, P1) are backfilled with real dates when it is set up (T07).
- The owner moved tasks by hand at first. Since 2026-12-06 each thread updates its own tasks with `tracker/update.sh`, which acts as the owner's user, so entries show the owner as author; each change is listed in the thread's report. After the move it reaches the host over REST with the owner's API key (Decision log: Tracker remote).
- Size: S ≤ 2 h, M ≈ half a day, L ≈ a day.
- Task IDs are stable identifiers (they are referenced across this plan); the row order in the table is the execution order.

| ID | Task | Result | Done when | Depends on | Size |
|---|---|---|---|---|---|
| **P0** | **Planning** | | | | |
| T01 | Project plan and decisions | `docs/PLAN.md` with the Decision log | Forks F1–F11 and open questions decided; plan reviewed | — | M |
| **P1** | **Infrastructure** | | | | |
| T02 | Server baseline | The owner's server, whose base its admin manages: rootless Docker for the project user, the project's SSH key installed (Decision log: Host; 7.0) | SSH by key works, outbound checks pass, only the admin's proxy faces the internet and our ports listen on loopback (checked from outside) | T01, host chosen | S |
| T03 | Domain and DNS | `erp.` and `flows.` names; the server admin sets the A records (Decision log: Host) | Both resolve to the host | T01 | S |
| T11 | App repository skeleton | Public repo `welcome_aboard` with a minimal Frappe app (hooks, modules, pyproject) on branch `main` (Q12a) | The T04 image installs the app from `apps.json` (branch `main`) | T01 | S |
| T04 | Install ERPNext (frappe_docker, custom image) | Custom image with erpnext + welcome_aboard, site with both apps, Company set up, bind mount and `developer_mode`; ports on `127.0.0.1` only (Decision log: Local) | Site answers on `http://erp.localhost:8000`; scheduler and queue containers healthy; `bench` works through `docker compose exec`; a Python change in the host clone is live after a container restart | T11 | M |
| T05 | Install Activepieces | Pinned compose with an admin account; port on `127.0.0.1` only (Decision log: Local) | Admin login works on `http://localhost:8080`; the port does not answer from outside the machine | T01 | M |
| T06 | Reverse proxy and HTTPS | Our Caddy behind the server admin's Caddy, which holds 80/443 and the certificates (Decision log: Proxy); ours is the only container with a published port (7.2). ERPNext and Activepieces move behind it: `proxy` network, upstream `ports:` removed | `erp.<domain>` and `flows.<domain>` open with valid TLS, HTTP→HTTPS; our Caddy's port and `:8080` do not answer from outside | T02, T03, T04, T05 | M |
| T30 | Uptime monitoring | External checks for both URLs (7.6) | An alert arrives when a URL goes down | T06 | S |
| T07 | Tracker setup | Project "Welcome Aboard" loaded from `docs/tasks.csv` (generated from this table) by a small idempotent script run with the bench's Python inside `backend` (`tracker/load.sh`; `bench execute` imports only installed apps): it creates the tasks with the ID in the subject, then sets parent tasks and Depends On by looking the IDs up. A one-pass Data Import cannot do this: Task names are generated and the links point at tasks that do not exist yet. P0–P1 backfilled | Reviewer account can read the project; every task has its parent and dependencies | T04 | S |
| T39 | Tracker over REST | `tracker/load.sh` and `update.sh` reach the host ERPNext over its REST API as the owner (Java client, owner's API token) (Decision log: Tracker remote) | Load reruns with 0 changes on the host; an update shows the owner in history, comments and Assign To | T07 | M |
| T08 | Local backups | Host cron: nightly ERPNext backup and Activepieces `pg_dump`, the 7 newest sets kept (7.5) | Fresh files appear on schedule and old ones rotate | T04, T05 | S |
| **P2** | **Telegram transport** | | | | |
| T09 | Activepieces flows v1 | WA-1 complete (send/edit, raw Telegram result, header auth); WA-2 skeleton (auth, router, `answerCallbackQuery`, `/start` and help branches); bot webhook set. Former T18 merged here | Appendix A items for Activepieces and Telegram confirmed or replaced (result in the Decision log); a test message with buttons is sent and a press reaches WA-2 | T05 | M |
| **P3** | **ERPNext data model** (former spike T10 merged into T14 and T15: the real objects are built and checked directly) | | | | |
| T12 | Access Service + Settings | Catalogue with 5 services, Settings single | Services visible to requesters; settings editable by admin only | T04 | S |
| T13 | Access Request + Item DocTypes | Submittable request with the fields and field protection from 2.2 (permlevels, Allow on Submit, No Copy, virtual `telegram_status`), built in the UI with `developer_mode` | Draft can be created and submitted; other fields lock after submit; the owner cannot change protected fields through the REST API; history tracked | T12 | M |
| T14 | Roles, permissions, approver resolution, seed | Roles from 2.4 with the role-aware permission hooks; `assign_approver` (including the role rule), `start_round` and `sync_todo` (2.5, 2.10); idempotent seed script for demo users and Employee records with `create_user_permission = 0` (2.4) | Matrix in 2.4 verified by logging in as each role: `manager-a` (Access Manager + Access Approver) sees every request and opens one filed by `employee-a`; demo users have no Employee User Permissions; WA Integration can call only the three methods in 2.4; a manager without Access Approver is never chosen; Appendix A permission items confirmed | T13 | M |
| T15 | Workflow and transition core | Workflow from 2.3; `validate_transition`, `apply_state_change`, `transition` (2.10); submit validations for an inactive employee or a disabled service (E26) and the duplicate warning (E27) | Desk approve/reject works; the owner never gets Approve through (E6, desk path); decision fields are set only by Approve and Reject; a REST `set_value` of `workflow_state` and a `frappe.client.submit` both pass through `validate_transition` (Resubmit after `needed_by` refused; the submit gets an approver and a round); E26 and E27 shown; Appendix A workflow items confirmed | T14 | M |
| T38 | Plan change: walking skeleton | The thinnest live path (walking skeleton): Telegram Link DocType (moved from T16; the demo row is entered by the admin) → on submit an after-commit job renders the message with `welcome_aboard.core` and calls WA-1 directly (no outbox, no retries) → press → WA-2 → minimal `decide_access_request` (presser via Telegram Link, lock, current-approver check, `transition`) → the message is edited the same direct way. T17 and T19 replace the direct calls and harden them | On live: a request submitted as `employee-a` reaches `manager-a`'s Telegram; Approve and Reject set the state, the history shows `manager-a`, the message loses its buttons | T09, T15 | M |
| T16 | Telegram linking | Connect button, token in cache, `link_telegram` (private chats only), WA-2 `/start` branch wired | Linking works end to end through the bot; E25 and E37 closed; re-linking to another account replaces the link | T09, T14, T38 | M |
| **P4** | **Integration** | | | | |
| T17 | Outbox and `sync_messages` | Outbox DocType, `request_sync` and `sync_messages`, delivery worker with per-row claims and render at delivery (replaces T38's direct calls), message template, scheduler pass, error classification (3.2), Notification fixtures (2.9), `telegram_status` | Submit creates exactly one Sent row with `message_id`; a decision during a slow first send still ends with the final text; AP stopped with several rows due → retries without duplicates, then Failed and a notification; linking later sends the pending messages; re-linking to another account drops the old chat's rows and sends fresh messages (E8, E9, E13, E23, E24) | T09, T15, T16, T38 | L |
| T19 | Decision API | Inbound pipeline and `decide_access_request` (2.10, 3.5), grown from T38's minimal version: locate by the pressed message, lock first, authorize before the `outdated` check, savepoint around `apply_workflow` | One script (`bench execute` or curl) drives every result code on the live site, including a stranger pressing a decided request and forged callback data naming another request (`not_allowed`, no status in the toast); its output is the evidence reused in P5 | T15, T16, T38 | M |
| T20 | Flow WA-2 complete | Decide branch with toast, unavailable branch with the admin alert for every non-2xx or unknown answer (3.3), exported to git | All codes from 3.4 reachable from Telegram; stopping ERPNext and revoking the API key each give the toast and an admin alert | T09, T19 | S |
| T21 | Happy path end to end | Live Approve and Reject runs | Reviewer script steps for Approve and Reject pass on live; history shows the real approver; the message is updated through the outbox | T17, T20 | S |
| T34 | Optional reject reason via reply (Q7) | `add_decision_reason` on the inbound pipeline, WA-2 reply branch, hint in the rejected message | A reply on a rejected message stores the reason; E31, E32 behave as described | T21 | S |
| **P5** | **Edge cases** (demonstrate on live and record the evidence in the task; fix only where a demo fails, see the invariants in section 4) | | | | |
| T22 | Double and concurrent presses | E1, E2, E28 shown | Two parallel calls → one transition; the second gets `outdated` | T21 | S |
| T23 | Stale and duplicate messages | E3, E15 shown (E4 needs Reassign and Resubmit, so it is shown in T25 and T35) | An old message press gives the right toast and the message is re-rendered | T21 | S |
| T24 | Wrong person and self-approval | E5, E6, E21 shown on all paths | Unlinked, other-user and owner presses refused and logged | T21 | S |
| T25 | Cancel, amend, decided in desk, reassign | Admin Reassign action (calls `start_round`; `sync_todo` moves the ToDo); E4 and E16–E19 shown | The Telegram message reflects each case; after Reassign only the new approver has the ToDo and access (no DocShare left); Cancel from Pending and from Expired removes the buttons, closes the ToDo and drops unsent rows | T21 | M |
| T26 | Deadline expiry and reminders | Expiry job and 24 h reminder, configurable timeout | A short demo timeout expires a request and its message shows "Expired" (E14) | T21 | M |
| T27 | System failures | E7, E10–E13, E22 shown | Each failure simulated on live (stop ERPNext, stop AP, block the bot, revoke the API key) with the documented outcome, including the admin alert | T21 | M |
| T28 | Security pass | Secrets inventory applied, integration user least privilege; E20 (forged webhook calls) and E30 (certificate expiry and renewal) shown | The host's listening TCP sockets on public addresses are only 22, 80 and 443, apart from the admin's own UDP services (`ss` on the host; no external scan of the admin's server, owner 2026-12-08), and our loopback ports do not answer from outside; runbook checklist all green; no secret in git history | T21 | S |
| T35 | Resubmit from Expired (Q8b) | Resubmit transition through `start_round`; Cancel from Expired | An expired demo request is resubmitted: a new message arrives, the old one stays "Expired" (E4); Resubmit after `needed_by` is refused and Cancel + Amend works; E36 | T26 | S |
| **P6** | **Visibility** | | | | |
| T29 | Manager dashboard | Workspace, number cards, charts (core rows of section 5) | The manager account sees all core metrics with demo data | T15 | M |
| **P7** | **Submission** | | | | |
| T32 | Demo data and reviewer accounts | Seed script (T14) re-run for demo sets A and B, role Tracker Reader for the managers (read-only tracker, T07); README and review script with links and "connect Telegram first" | A fresh person follows the README and completes the review script | T29 | S |
| T33 | Release, rehearsal and freeze | Final image rebuild without the bind mount; fixtures load on a clean site; full review script after one reboot; interview notes ("what breaks first") | Every review step passes twice; tracker statuses up to date | T32, T30, T08 | M |
| **P8** | **Stretch (only if time remains after T33)** | | | | |
| T31 | Java E2E harness (F7) | `java/e2e` suite for E1–E7, E14–E17, E20–E21, E31; dedicated `e2e-*` users excluded from the dashboard | `mvn test` against live passes; report saved in the task | T33 | L |
| T36 | Approver delegation (Q8b) | Approver Delegation DocType, resolution step, delegation start through `start_round` | Delegation routes new and pending requests to the delegate; E33–E35 closed | T25, T14 | M |
| T37 | Analytics report and health job | Script Report per approver and per service (section 5); health job (7.6), or Frappe's System Health Report if it covers it | The report shows median and p90 time; a stopped scheduler or stuck delivery raises an admin notification within 10 min | T29, T30 | M |

Critical path: T01 → T02/T03 → T06 → T04 (needs T11) → T12 → T13 → T14 → T15 → T38 (needs T09) → T17 and T19 → T20 → T21 → P5 → T29 → T32 → T33. In parallel: T05 → T09 while ERPNext is being built; T16 right after T38. Former T10 and T18 are merged (see P2 and P3), so their IDs are unused.

Plan change (2026-12-04, Decision log: Local): no host yet. T04, T05, T09 and everything after them run on the local stack first; T02, T03, T06, T08 and T30 wait for the host. On 2026-12-05 the dependencies followed: T04 and T05 no longer depend on T02 and T06, and their public-address checks moved to T06.

Estimate by the sizes above (S = 2 h, M = 4 h, L = 8 h): about 102 h for P0–P7 (98 h before the walking skeleton T38 was added on 2026-12-04, 118 h before the first cleanup). That is still more than the five days to 2026-12-08, so the P5 tasks rely on the invariants (most cases are demonstrated, not fixed) and anything that slips moves to P8.

---

## 9. Open questions

Everything else is decided; see the Decision log.

| # | Question | Why it matters | Default if no answer |
|---|---|---|---|
| Q3 | Until when must the system stay live (interview date)? | Host lifetime, freeze | At least two weeks after submission |
| Q4 | The owner's server is chosen and deployed by hand (Decision log: Host, Deploy); checked 2026-12-07: size and outbound access fine, ports 80/443 held by the admin's Caddy (Decision log: Proxy) | Blocks T02 and the submission; until then the stack runs locally (Decision log: Local) | — (hard requirement) |

---

## Appendix A. Assumptions to verify

ERPNext / Frappe (T13–T17):

- Server-side writes to permlevel-1 fields in `before_update_after_submit` (Resubmit) survive a save by a user without permlevel-1 write (the submit path is confirmed, see below; live check in T35).
- `frappe.db.before_commit` / `after_commit` callbacks (or `enqueue_after_commit`) on the installed version.
- `frappe.get_doc(..., for_update=True)` holds the row lock (`flags.for_update` in the source; `transition` uses it); two parallel presses are shown in T22.
- An Assignment Rule does not follow a changed `approver` field; if it does, it can replace the assign-to calls (T25).
- The desk's `amend_doc` copies No Copy fields (`create_new.js`; reported by the P3 reviewer, not checked). Submit resets the round and decision fields anyway (2.2).
- The role-based Workflow Action list does not show an approver other people's requests (T24).

Confirmed on the pinned version (Frappe v15.130.0, ERPNext v15.128.0) on 2026-12-05 and 2026-12-06 (T12–T16, T29, T38):

- Allow on Submit + read-only + permlevel fields: the owner cannot change them through the REST API. Values a requester sends for permlevel 1 and 2 fields are reset silently, on create and after submit; a field without Allow on Submit gets 417 UpdateAfterSubmitError (live).
- `validate_higher_perm_levels` runs before the `before_*` methods in both `Document._save` and `insert` (source).
- Virtual DocField `telegram_status`: the value comes from a controller property, the requester receives it, and the table has no column (live).
- Frappe HTML-escapes every string field that contains a tag when it saves (`_sanitize_content`); `<script>` is stored as `&lt;script&gt;` (live).
- `sync_fixtures` deletes and re-inserts fixture records on every migrate, so data an admin edits is never a fixture (source).
- Server-side writes to permlevel-1 fields in `before_submit` survive a requester's submit: `start_round` set the approver, round, timestamps and `expires_at` (live).
- The `has_permission` hook can only deny; a DocShare still grants read. An approver-only user got 403 on another user's request, 200 once the Administrator shared it, and 403 again after the share was removed (live). The hook returns None, not True, when it allows, so other hooks still run: the first non-None answer wins (source).
- Employee `create_user_permission` defaults to 1 and adds Employee and Company User Permissions; unticking it removes them (live).
- `assign_to.add` re-reads the stored document and shares it only when the assignee has no access (source); assigning a pending request to its approver created no DocShare (live).
- The WA Integration user gets 403 on Access Request, Access Service, Employee and the Settings (live). That it may call only its three methods is checked in T16 and T19.
- Allow Self Approval off: the server's `get_transitions` ignores it and lists Approve for an owner who holds Access Approver; `apply_workflow` then refuses with "Self approval is not allowed", and `validate_transition` refuses it on every REST path (live, through the API). The desk hides such a transition from the owner, Administrator excepted (`form/workflow.js` `has_approval_access`, source; reported by the P3 walkthrough).
- The desk's workflow buttons call `frappe.model.workflow.apply_workflow` (source); the T15 checks called the same endpoint (live).
- Role-level read and write are **not** enough for `apply_workflow`: saving a submitted document checks the `submit` permission, so Access Approver holds Submit (2.4). With it, an approver-only user approves their own assigned request and gets 403 from the permission hook on others (live; 417 from `validate_transition` before the P3 review).
- `apply_workflow` under `frappe.set_user` records the approver as the actor: after `transition` run as `manager-a`, `modified_by` and the last Version owner are `manager-a` (live).
- `frappe.db.savepoint` and rollback inside a request: a refused `transition` returns `not_allowed`, writes nothing and adds an Info comment after the rollback (live). After-commit callbacks registered inside a savepoint are not undone (source).
- ROLLBACK TO SAVEPOINT keeps the row locks taken after the savepoint (MySQL/MariaDB InnoDB docs, verify; not proven concurrently live), so after a refused or outdated `transition` the request stays locked until commit. Orphan adoption (E15) relies on this (T19).
- `relink` enqueues the failed sends it puts back to Queued: `sync_messages` enqueues only rows it changes, so otherwise they waited for the minute scheduler pass (T17 fix, T19 live).
- MariaDB 11.8 runs REPEATABLE READ (`--innodb-snapshot-isolation=OFF`, Frappe sets no level): a plain read returns the snapshot of the transaction's first consistent read, a `for_update` read the latest commit. Two concurrent decide calls on fcd9b75 gave a raw 500 every round (TimestampMismatchError on an outbox row in `before_commit`, which runs outside `app.py`'s error handling); after the lock rule, `t19_parallel.py` 30/30: E1 and E2 three rounds each, one `done` and one quiet `outdated`, one Version; E15 race adopts one row (T19 review fix, live).
- Energy Point Log: read and report for Desk User and no permission hook in v15.130; `get_energy_points_heatmap_data` is a query with no permission check (daily sums only); `get_energy_points_list` uses `get_list`, so the hooks filter it (source, P4 review).
- A cron job runs on the `default` queue with a 300 s RQ timeout (`scheduled_job_type.get_queue_name`, source).
- InnoDB REPEATABLE READ locking reads on a non-unique index take next-key and gap locks, so two transactions that lock the end of the same index and then insert into that gap deadlock: two parallel submits did, 4 of 4 forced and 4 of 4 free pairs, with the ARN naming-series lock in the cycle (T22, live; 0 of 12 after the fix).
- Lock waits behind one holder were granted first come, first served in every forced T22 run (observed, not a documented guarantee).
- Frappe v15 `QueryDeadlockError` subclasses `Exception`, not `frappe.db.InternalError`, so `execute_job` does not retry a deadlocked job (source); outbox rows are claimed again by the scheduler pass anyway.
- E28 race (T22, live): Expire through the same `transition` call as the T26 job against a press at the same moment gives exactly one transition and one Version in every order; the late press gets `outdated` with the expiry line and an alert, a late Expire is refused and changes nothing.
- Frappe's assign-to takes a gap lock on the ToDo (`reference_type`, `reference_name`) index, so a transaction that holds an outbox index gap and then assigns deadlocks with a submit (source; T22 pairs, live).
- A controller `autoname` method runs before the DocType's autoname rule; removing `search_index` from a field drops its index on migrate; `on_doctype_update` adds a composite index on migrate once the DocType's `modified` changes (source, P5 review fix).
- `Document._save` checks write permission after the REST body is applied (`api/v1.update_doc`: `doc.update(data)`, then `save`), so a permission hook must read the stored row; an amendment is checked only for create (source; both closed and re-checked live after the P3 review).
- On cancel, v15 skips `_validate` and `validate_update_after_submit` (`document.py` 526–541), so `PUT {docstatus: 2, justification: …}` stored unvalidated text until the controller called `validate_update_after_submit()` itself (source; live).
- `run_workflow_transition` reloads the document with `load_from_db`; Select fields without a default start as "" (`_set_defaults` uses `new_doc(as_dict=True)`) (source).
- On a plain save, `validate_workflow` checks only role and condition; on a submit outside `apply_workflow` the first submitted state is set after `before_submit`; Cancel skips `validate_workflow`. Handled: a REST submit gets Pending Approval, an approver and round 1; a REST `set_value` of `workflow_state` passes `validate_transition`; a REST cancel gets Cancelled from `before_cancel` (live).
- `decide_access_request` called over REST as the WA Integration user reaches `done`, `outdated`, `not_allowed` and `not_linked`; after `done` the state, `decided_by` and the channel are set and the last Version is owned by the presser; a requester gets 403 and GET is refused (T38, live, 27 checks). A missing request is `not_allowed`: `DoesNotExistError` is a `ValidationError` inside `transition` (live).
- A DocPerm row added through the DocType form turns most rights on by default, so each right is set explicitly (T16, live).
- Number Card dynamic filters are JavaScript expressions that the browser evaluates and appends to the filters; `frappe.datetime.now_date()` gives `YYYY-MM-DD`. The static Timespan "last 30 days" runs on the server: today−30 00:00 to today 23:59:59.999999 on a Datetime field (T29, live at the boundary seconds).
- A Number Card Average runs `avg(field)` with the card's filters under the viewer's permissions (T29, live).
- Dashboard Chart queries add `docstatus < 2`, so cancelled requests never appear (T29, source and live); chart results are not cached on v15.130 (source).
- Group By on a child table: the chart's DocType can be the child with Parent Document Type set, and it counts child rows, not distinct requests (T29, source only; T37).
- Workspace roles hide only the sidebar entry; the numbers on it are permission-filtered anyway (T29, live).
- Developer mode writes a file for a Number Card or Dashboard Chart only when it is standard, for a Workspace when it is public and has a module, and for a Report when `is_standard = Yes`; a Report saved by Administrator becomes standard unless `is_standard` is given (T29, source).
- Each user's list of allowed reports is cached for 6 hours (`has_role:Report`), so a new report's shortcut stays hidden until that key is cleared or a migrate runs (T29, live).
- `frappe.new_doc` fills Link fields from defaults named like the field: a Number Card or Dashboard Chart gets `currency` = the global default, and the widget then prints every value as money. Non-money cards keep `currency` empty, in the fixtures too (T29, source and live).
- A Number Card shortens a non-Count result with `shorten_number`, which rounds 2.507143 to "3"; Show Full Number keeps the decimals (T29, source).
- Energy points (Decision log: Energy): `process_energy_points` runs on every `on_change` and skips patches, install, migrate and import, so there is no backfill. A Custom rule is checked on every save; Apply Only Once gives one log per rule and document. Points go only to enabled users other than Administrator, and a cancel reverts them. `install_app` marks every patch of the app as done before `after_install`, so the setting is turned on by `after_install` on a fresh site and by the patch on an existing one (T17 follow-up, source). The bell notification and the realtime alert are after-commit, so a rolled-back save sends nothing (T29 follow-up, source and live rolled back).
- Notification event Save with `doc.has_value_changed("status")` covers newly inserted rows; Value Change never fires on insert. The status test comes first in the condition, because Frappe validates the condition against a plain dict (T17, source and live).
- ERPNext never fills Task `completed_by`, and its "On Task Completion" rule reads it, so `tracker/update.sh` sets it to the owner (`Update.java` since T39; source, live rolled back).
- Turning energy points on adds a Reviews block to every form's sidebar and weekly and monthly summary emails for users with energy-point email on (source).
- Deleting the latest document lowers its naming series (`naming.revert_series_if_last`, called from `delete_doc`), so the next document reuses the name (source; R2).

Read in the `version-15` source on 2026-12-04, to confirm on the pinned version (T13–T15, T25):

- `permission_query_conditions` applies to every user, Administrator included, unless the hook skips them; `frappe.get_all` ignores it.
- Frappe v15 has no `before_transition` / `after_transition` hooks. `apply_workflow` sets the state and calls `save`, `submit` or `cancel`, so Cancel runs only the cancel hooks.
- No assign-to call removes a share that `assign_to.add` created.
- `get_transitions` uses the session user's roles (Administrator has every role).
- The stuck-outbox Number Card's dynamic filter on `frappe.datetime.system_datetime()` minus 10 minutes (expression from source, T29; check live after T17).
- `frappe.cache` `set_value(..., expires_in_sec=...)` for one-time link tokens; cron syntax in `scheduler_events`.
- Frappe's built-in System Health Report on the pinned version (T37, stretch).

Confirmed in the image (ERPNext v15.128.0, Frappe v15.130.0) on 2026-12-04 (T07):

- `bench execute` imports only installed apps (`frappe.get_attr` raises AppNotInstalledError), so the tracker loader runs with the bench's Python instead.
- A child Task adds itself to its parent's Depends On, so a phase closes only after its children.
- Completed needs every Depends On task Completed or Cancelled and asks for Completed On.
- Task has no Track Changes by default; T07 turns it on so status moves show in the timeline.
- A read-only user still sees every module's workspace unless its other modules are blocked.
- Read on a Task is enough to assign it (Add to ToDo) and to comment on it (`assign_to.add` and `add_comment` check read); tags and saves are refused. The owner keeps this for the tracker reviewer: task data stays protected and the traces carry the reviewer's name (2026-12-05).
- A Small Text value with `<` or `>` goes through `sanitize_html` on save, other text is stored as is; a save without a diff writes no Version (source, T34).
- `get_url` (absolute links, e.g. "Open in ERPNext") appends `webserver_port` to a `host_name` without a port unless `restart_supervisor_on_update` or `restart_systemd_on_update` is set (`utils/data.py`, their only reader); `create-site.sh` sets the first on the public site, since our `webserver_port` 8000 exists only for the websocket (owner's walk, 2026-12-08).

frappe_docker (T04):

- Custom image build with `apps.json` pointing at our app repository; build time and peak RAM on the chosen host.
- Bind-mounting the app source over the installed app in `backend`, `queue-*` and `scheduler` makes Python changes live after a restart; `developer_mode` writes UI-created DocTypes into the bind-mounted app.
- `bench` commands through `docker compose exec backend` (migrate, backup, console, execute) on the pinned version.
- Running behind Caddy instead of the bundled Traefik override: the knobs are `TRUST_UPSTREAM_FORWARDED_PROTO` and `UPSTREAM_REAL_IP_ADDRESS` (nginx template, source); live check on the host (T06).

Host setup (T06), from source or a local test on 2026-12-06:

- Docker's apt repository supports Ubuntu 26.04 "resolute" (docs.docker.com; `dists/resolute/stable` exists).
- Frappe locks an IP for 60 s after 10 failed logins (System Settings defaults, `auth.py`), so the proxy must pass the real client IP.
- Frappe realtime requires the Host to equal the Origin host name; the frontend nginx rewrites Origin to `<proto>://FRAPPE_SITE_NAME_HEADER` (source).
- Session cookies get Secure only when `request.scheme` is https (`auth.py`); gunicorn takes the scheme from `X-Forwarded-Proto` only from `FORWARDED_ALLOW_IPS` (source).
- API keys are checked against the user's Restrict IP (`auth.py`), so the WA Integration user can be pinned to the internal subnet (source; T28).
- Activepieces 0.94: webhook routes are `/:flowId`, `/sync`, `/draft`, `/draft/sync` and `/test`; Fastify 5.12.5 is case-sensitive, ignores a trailing slash and neither merges duplicate slashes nor resolves `..`; `AP_CLIENT_REAL_IP_HEADER` takes the raw header; the web UI calls `window.location.origin + /api`; webhook bodies over 512 KB are stored before the secret check (source).
- Caddy 2.11.9 matches on the lowercased, decoded and cleaned path but forwards the raw path, and replaces a client's `X-Forwarded-For`. A throwaway Caddy with the real Caddyfile gave 404 on 27 bypass paths (WA-1 routes, encodings, case, `..`, sign-up variants) and 413 on a 2 MB WA-2 body (tested locally).
- ERPNext move rehearsed locally into a throwaway second site (T06, 2026-12-07): restore with files 21 s, migrate 17 s; the Settings secret decrypted with the copied `encryption_key`, so the integration API key keeps working; tracker, users, requests and outbox matched the backup; the copy ran no job and sent nothing to Activepieces; the site was dropped afterwards.
- Scheduler switches (Frappe v15 source): site_config `maintenance_mode`, `pause_scheduler`, `disable_scheduler`, then System Settings `enable_scheduler`; site_config is re-read on every tick, so `bench --site S scheduler pause` needs no restart. A restore re-applies the target site's own `enable_scheduler`, not the backup's, so the new site is paused and disabled before the restore. migrate leaves the pause alone; `--skip-search-index` drops its only job.
- At the move backup (62b1816) welcome_aboard's only cron was `outbox.deliver_due` (every minute), so the local outbox had to have no Queued or Sending rows, and the server's scheduler resumes only after the WA-1 URL and the Telegram webhook point to the server. T26 adds a second minute cron, `approval.deadlines.run` (expiry and reminders), so a later backup also needs no overdue Pending request it should not expire.
- Workers run enqueued jobs whatever the scheduler state; only Scheduled Job Types check pause and disable (Frappe v15 `utils/background_jobs.py`, source). New deliveries are one-off `frappe.enqueue` jobs, so a request goes out with the scheduler paused and only retries, expiry and reminders stop (T06 rehearsal).
- A restore brings the backup's Administrator password, not the target's `ERPNEXT_ADMIN_PASSWORD`: on the rehearsal copy the hash equalled the original. `bench --site <site> set-admin-password` sets the host's own (T06 rehearsal).
- A migrate whose app code is older than the database (Frappe v15 source, not rehearsed): `remove_orphan_doctypes` deletes every non-custom DocType whose controller does not import, with its permissions and the Custom Fields pointing at it (the table and its rows stay), and `clear_events` deletes every Scheduled Job Type missing from hooks. So the server image carries the backup's app commit or a newer one (the move used 8636dc0 on a 62b1816 backup); a later migrate with the right code brings both back. Under the dev bind mount the image label `welcome-aboard.app.welcome_aboard` is stale: the running commit is `git rev-parse HEAD` in `apps/welcome_aboard` inside `backend`.
- `encryption_key` is copied with a Python one-liner inside the container, not `bench set-config`, because bench.log records the full command line.
- The server move (2026-12-07): image `welcome-aboard-erpnext:v15.128.0-1` built on the host at welcome_aboard main 8636dc0, one deploy instead of the backup's commit plus a second one (newer code plus migrate is a normal upgrade); restore with files 12 s, migrate clean, 0 jobs queued before and after, sessions from the laptop destroyed, the frontend kept stopped until runbook step 6 so the restored site is out of reach. In the image the `frappe` user's group is 0, so files copied in with `compose cp` need `chown -R frappe:0`; Python run inside `backend` starts in `sites/` (the logger writes `../logs`); a script fed through `ssh host 'bash -s' < file` stops at the first `compose exec -T`, which reads the rest of stdin, so it runs as a file.
- Still to check on the host: certificates issued, realtime on `erp.<domain>`, Secure cookies, the host reaching its own public IP (webhook health probe). First admin sign-up and `wa1-test.sh` no longer need container IPs: a loopback proxy and `exec` (rootless).
- Rootless Docker (docs.docker.com engine/security/rootless, troubleshoot, tips; verify on the host): ports below 1024 need a root step (`net.ipv4.ip_unprivileged_port_start` in /etc/sysctl.d, or setcap on rootlesskit, which an upgrade resets); the client source IP survives only with the builtin port driver without userland-proxy, slirp4netns or pasta (else every client shares one IP and the per-IP login lockout hits everyone); the host cannot reach container IPs, so first sign-up and `wa1-test.sh` go through published loopback ports or `exec`; the stack survives logout and reboot only with `systemctl --user enable docker` and root's `loginctl enable-linger <user>`; the data root is under the user's home; whether ufw filters rootlesskit's listeners is not in the docs.
- The owner's server (read-only checks, 2026-12-07): Docker 29.1.3 rootless from Ubuntu's docker.io package, overlayfs, data root under the user's home, 211 GB disk free, 61 GB RAM; RootlessKit 2.0.2 with slirp4netns and the builtin port driver, which loses the client IP before RootlessKit 3.0; behind the admin's Caddy that does not matter, because the client address travels in `X-Forwarded-For`, so the builtin driver stays (no drop-in); linger on and the user's docker service enabled, so the stack survives logout and reboot; `ip_unprivileged_port_start` is 1024, and ports 80 and 443 are already held by another service on the host.
- Behind the admin's Caddy (2026-12-07, read-only on the server and a local two-Caddy test, 37 of 37): the admin's Caddy 2.11.9 runs as a systemd host process, so it reaches `127.0.0.1`; a connection through a rootless published port reaches the container from the Docker network's gateway (server and Docker Desktop), so our Caddy trusts only that address; the owner's user is refused on `127.0.0.1` on every port tried, while its TCP connections to the host's own public IP on 443 go through. Any host process can reach our port and name a client address: the host's own trust level.
- Frappe v15 takes the first `X-Forwarded-For` address (`auth.py`, `set_request_ip`) and the frontend nginx appends to the header, so our Caddy sends only the checked client address; frappe_docker's frontend sends its own HSTS header (two years, includeSubDomains, preload), which ours replaces (source; local test).

Activepieces, still open:

- Importing the exported flows: tested on the local instance with copies (2026-12-06). Both imported as valid draft flows with step settings equal to the exports, all four variables were found by name, and runs through `/draft/sync` reached Telegram and ERPNext; the copies were deleted and the published originals did not change. Exports name the Telegram connection by its internal id, so on a fresh instance each Telegram step needs the connection picked again (0.94 UI source; first done on the host).
- `/draft/sync` runs an unpublished flow's latest draft as a test run, and a rejected secret there still makes a failed run (source); Caddy refuses `/draft` from outside.
- Deleting a flow removes its versions and runs, but run-log and webhook-payload files stay until the retention cleanup, so secret headers in run data outlive the flow (live; 7.4).
- A network error to Telegram in WA-1 makes Return Response fail and the caller get 500 (source, not tested).
- Reviewer account (AP4), 0.94 source and a check on the host 2026-12-08: CE registers platform invitations (Admin, Operator, Member; the link is shown when SMTP is off) and checks project roles on every project route (`project-member.service.js` getRole, `rbac-service.js`), with no UI or route to add a project member. A Viewer reads flows, runs and variable names, and gets 403 on a variable reveal and on creating a flow. The `/sign-up` page only redirects to `/sign-in?email=…`, which shows the sign-up form unless the browser already holds a session for that origin.

Activepieces, confirmed on 0.94.0-hotfix.1 Community Edition (webhook piece 0.1.45, telegram-bot piece 0.9.4) on 2026-12-05 and 2026-12-06 (T09):

- `/sync` and Return Response: the caller waits for Return Response (JSON, status 200 by default, Flow Execution Stop); request headers and body are in the trigger output; a body token runs as JavaScript in the engine (live).
- Catch Webhook Header Auth compares the header with a project Variable (encrypted). A wrong or missing secret: an async caller still gets 200 `{}` and no run is created, only a worker warning, despite the piece description; a `/sync` caller gets 500 at once and a failed run (live).
- Telegram piece: WA-1 uses Custom API Call for `sendMessage` and `editMessageText` (AP2; the piece's own send and edit actions also accept `reply_markup` in 0.9.4, T09 review); `answerCallbackQuery` is native with `show_alert`; the piece's trigger calls `setWebhook` itself (source), so WA-2 uses Catch Webhook (live: `callback_query` arrives through our `setWebhook`). Custom API Call keeps the base URL with the bot token in the step settings, so it is in every export.
- Custom API Call "Return Error as Output" returns `{response: {status, body}}` instead of throwing; step-level "continue on failure" exists; Router works in the Community Edition (first match, then Otherwise) (live). With "execute first match" every branch condition is evaluated and only the first true branch runs, so "Other button" sits after the `wa|` branch (T20, live).
- Add Error Handler on a piece step creates real Success and Failure branches; the steps below the join run either way (T20, live).
- Send Text Message defaults to MarkdownV2, so the admin alert sets Format None (T20, live).
- An HTTP call to a host on a disconnected network gives status 0, "fetch failed (ENOTFOUND …)" (T20, live).
- The Community Edition has no failed-run alerts (paid editions only), so the admin chat alert (3.3) is our own step.
- No built-in "stop and fail" step in 0.94; the official Flow Helper piece 0.2.2 has "Fail Flow" (throws, the run ends FAILED) and "Stop Flow" (the run ends SUCCEEDED) (T20).
- Export from the flow menu works and strips sample data (live).
- The Data Selector lists a step's output fields only after the step has sample data; a `{{step_N['output']…}}` expression pasted as text works the same at run time (T34, live).
- In a Router branch, conditions in one group are joined by And and groups by Or; three alternative codes need three groups (T34, live: two codes in one group never matched).
- No project roles, custom roles, team projects or API keys in the Community Edition; sign-up after the first user is by invitation only (plan flags and UI source).
- `AP_EXECUTION_DATA_RETENTION_DAYS`, `AP_WEBHOOK_TIMEOUT_SECONDS` and `AP_TELEMETRY_ENABLED` are valid setting names (the app's system validator); the first two show in the platform flags.
- Run inputs and sample data keep the request headers, so anyone with Activepieces access can read the Telegram secret header (T28).
- WA-2 decide branch (T38, live): Approve and Reject pressed in Telegram give `done`; a press with the real webhook secret from an unlinked Telegram id gives `not_linked` and changes nothing; a failed `answerCallbackQuery` (made-up query id) does not fail the run.
- WA-2 `/start` branch (T16, live): Connect Telegram as `manager-a` gives `linked` and the reply arrives; the same link again gives `token_invalid` (E25); a forged `/start` from a group chat gives `not_private` (E37); the same Telegram account through `manager-b`'s link gives `already_linked_elsewhere`, the bot asks to have it disconnected by an Access Admin, and `manager-a`'s link stays unchanged. Re-linking to another Telegram account is covered by the app's check with made-up ids, not tried live.
- WA-2 unavailable branches (T20, live): with ERPNext cut off from the Activepieces network, an Approve press and two `/start` messages got the 3.3 texts, the admin chat got "HTTP 0" alerts and the runs ended FAILED (E7). With the WA Integration role removed from the integration user, a press and a `/start` got 403 and the same answer, alert and failed run (E22). A press with foreign callback data takes "Other button" and the run stays green.
- pieces-common 0.12.5 and telegram-bot 0.9.4 set `NODE_TLS_REJECT_UNAUTHORIZED=0` on every HTTP request, process-wide (source, T09 review; 7.4).
- The stored flow versions keep the bot token in plain text in the Custom API Call URL (database rows counted, not printed; T09 review), so an Activepieces database dump is secret material (7.4, 7.5).

Telegram, still open:

- Editing a bot message older than 48 hours: the Bot API docs limit only business messages not sent by the bot (deleting is limited to 48 hours, so we never delete); not tried on an old message.

Telegram, confirmed on 2026-12-05 and 2026-12-06 (T09):

- `secret_token` arrives as `X-Telegram-Bot-Api-Secret-Token` on every update; `allowed_updates` (message, callback_query) is respected (live, `getWebhookInfo`).
- A copy forwarded to Saved Messages loses its callback buttons (owner's client), so it cannot be pressed. A double press on the original reaches WA-2 twice with different callback query ids; `from.id` is the presser (live).
- The same edit twice gets 400 "message is not modified" (live; delivery treats it as Sent).
- An inline URL button to `http://erp.localhost:8000/app/access-request/…` is accepted, so the template keeps the URL button locally (live).

## Appendix B. Repository layout

The Frappe app lives in its own repository `welcome_aboard` (Q12), referenced from `deploy/erpnext/apps.json` by branch `main` (Q12a). This repository:

```
docs/            PLAN.md, runbook.md, review-script.md, tasks.csv (generated from section 8)
deploy/          host-bootstrap.sh, erpnext/ (compose, apps.json), activepieces/ (compose), caddy/Caddyfile, backup/
activepieces/    flows/*.json (exported flows, no secrets)
tracker/         PlanToCsv.java (section 8 table -> docs/tasks.csv, JDK 21 single file), pom.xml + src (REST client run as the owner, T39), load.sh (idempotent loader, T07), update.sh, lib.sh
java/            e2e/ (stretch, T31)
.env.example
```
