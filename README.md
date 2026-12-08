# Welcome Aboard

An access request filed in ERPNext is approved with one button in Telegram, and the decision comes back to ERPNext on its own.

- **ERPNext** is the source of truth: the request, its status, permissions and history live there.
- **Activepieces** is transport only: it carries messages between ERPNext and Telegram and keeps no state.
- **Telegram** is the approver's interface: Approve and Reject buttons.

## For reviewers

| What | Link | Login |
|---|---|---|
| ERPNext (requests, dashboard, tracker) | https://erp.vinahrad.space | `manager-a`, `employee-a` (set A) or `manager-b`, `employee-b` (set B) |
| Activepieces (flows and run history) | https://flows.vinahrad.space, flows in [the Welcome Aboard project](https://flows.vinahrad.space/projects/s95l9t56d04uhb2GQihMP/automations) | `activepieces-reviewer@welcome-aboard.example` (read only) |
| Telegram bot | https://t.me/welcome_aboardbot | your own Telegram account |
| Tracker | https://erp.vinahrad.space/app/task/view/report/Welcome%20Aboard%20tasks%20in%20plan%20order | `manager-a` (read only) |

Passwords are in the submission message only, never in this public repository.

**Start with step 0 of the [review script](docs/review-script.md): connect your Telegram to `manager-a`.** The bot can only message you after you press Start in it, and ERPNext must know which Telegram account belongs to the approver.

Your one Telegram account plays the approver `manager-a`. In ERPNext you file requests as `employee-a`. So approving in Telegram is the manager deciding on the employee's request, not you approving your own. If two people review at the same time, the second one uses set B.

## How it works

1. `employee-a` files an Access Request in ERPNext and submits it. ERPNext picks the approver: the employee's line manager, or a fallback approver from the settings.
2. ERPNext renders the message and asks Activepieces (flow WA-1) to send it. The approver gets it in Telegram with Approve and Reject buttons.
3. A button press goes from Telegram to Activepieces (flow WA-2), which calls `decide_access_request` in ERPNext. ERPNext checks who pressed, whether that person is the current approver and whether the request is still pending, then applies the workflow as that person.
4. ERPNext edits the Telegram message to show the result, and the toast tells the presser what happened.

Every check runs in ERPNext against current data. A repeated press, an old message, a stranger's press and a press while a system is down each have a defined answer; see the edge cases in [PLAN section 4](docs/PLAN.md#4-edge-cases).

## Where to read more

- [docs/PLAN.md](docs/PLAN.md): architecture, decisions (Decision log), data model, permissions, flows, edge cases, deployment, task breakdown.
- [docs/review-script.md](docs/review-script.md): the review steps with what you should see.
- [docs/runbook.md](docs/runbook.md): running and checking the stack.
- [activepieces/README.md](activepieces/README.md): the two flows, their contracts and how they are exported.
- The Frappe app with the ERPNext customizations is a separate public repository: [welcome_aboard](https://github.com/AlionaVr/welcome_aboard).

## Repository layout

```
docs/            PLAN.md, review-script.md, runbook.md, tasks.csv (generated from PLAN section 8)
deploy/          compose files and scripts for ERPNext and Activepieces
activepieces/    exported flows (no secrets) and their notes
tracker/         loads PLAN section 8 into ERPNext Projects and keeps it in sync
.env.example     names of every secret, with how to generate it; the real .env is never committed
```
