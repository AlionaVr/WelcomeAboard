# Welcome Aboard

Access requests in ERPNext, approved with one button in Telegram.

An employee files a request in ERPNext. The approver gets it in Telegram and presses Approve or Reject. The decision comes back to ERPNext on its own: the status, who decided and the history.

## For reviewers

1. Open the links below. Passwords are in the submission message, never in this public repository.
2. Follow the [review script](docs/review-script.md), about 15 minutes. **Step 0 first: connect your Telegram to `manager-a`**, so the bot can message you.
3. Read the tracker top to bottom.

| What | Link | Login |
|---|---|---|
| ERPNext: requests, dashboard, tracker | https://erp.vinahrad.space | set A: `manager-a`, `employee-a`; set B: `manager-b`, `employee-b` |
| Activepieces: flows and run history | [flows.vinahrad.space](https://flows.vinahrad.space/sign-in?from=/projects/s95l9t56d04uhb2GQihMP/automations): the link goes to sign-in; after it, the flows open | `activepieces-reviewer@welcome-aboard.example` (read only) |
| Telegram bot | https://t.me/welcome_aboardbot | your own Telegram account |
| Tracker | [Welcome Aboard tasks in plan order](https://erp.vinahrad.space/app/task/view/report/Welcome%20Aboard%20tasks%20in%20plan%20order) | `manager-a` (read only) |

- **ERPNext login:** type the login, such as `manager-a`, into the first field (it shows `jane@example.com`).
- **Who is who:** your Telegram plays the approver `manager-a`; in ERPNext you file requests as `employee-a`. So pressing Approve is the manager deciding on the employee's request, not you approving your own.
- **Set B** is for a second reviewer at the same time. It needs a second Telegram account: one Telegram account connects to one user.
- **The same in one page, in Russian:** [docs/reviewer-guide.html](docs/reviewer-guide.html). The copy attached to the submission message has the passwords.

## How it works

- **ERPNext** is the source of truth: the request, its status, permissions and history live there.
- **Activepieces** only carries messages between ERPNext and Telegram and keeps no state.
- **Telegram** is where the approver decides: Approve and Reject buttons.

1. `employee-a` submits an Access Request. ERPNext picks the approver: the employee's line manager, or a fallback approver from the settings.
2. ERPNext asks Activepieces (flow WA-1) to send the message. The approver gets it with Approve and Reject.
3. A press goes through Activepieces (flow WA-2) to `decide_access_request` in ERPNext. ERPNext checks who pressed, whether that person is the current approver and whether the request is still pending. Then it applies the workflow as that person.
4. ERPNext edits the Telegram message to show the result, and the presser sees a short toast.

Every check runs in ERPNext against current data. A second press, an old message, a stranger's press and a press while a system is down each have a defined answer. [PLAN section 4](docs/PLAN.md#4-edge-cases) lists the 37 edge cases; the P5 tasks in the tracker hold the evidence.

## Where to read more

- [docs/review-script.md](docs/review-script.md): the review steps, each with what you should see.
- [docs/PLAN.md](docs/PLAN.md): architecture, decisions (Decision log), data model, permissions, flows, edge cases, deployment, task breakdown.
- [docs/runbook.md](docs/runbook.md): running and checking the stack.
- [activepieces/README.md](activepieces/README.md): the two flows, their contracts and how to rebuild them.
- [welcome_aboard](https://github.com/AlionaVr/welcome_aboard): the Frappe app with the ERPNext customizations, a separate public repository.

## Repository layout

```
docs/            PLAN.md, review-script.md, runbook.md, reviewer-guide.html, tasks.csv (generated from PLAN section 8)
deploy/          compose files and scripts for ERPNext and Activepieces
activepieces/    exported flows (no secrets) and their notes
tracker/         loads PLAN section 8 into ERPNext Projects and keeps it in sync
.env.example     names of every secret, with how to generate it; the real .env is never committed
```
