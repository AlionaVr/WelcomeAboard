# Runbook

How to run Welcome Aboard on one machine (WSL with Docker), check it and operate it. Until a host exists, this is the only environment (Decision log: Local). Of the host steps, only the proxy ("Host: proxy") and the Activepieces part of the move ("Host: Activepieces") are here; the ERPNext move and cron backups are not here yet.

## What runs

| Stack | Containers | Reached at |
|---|---|---|
| `activepieces` | `app` (UI, API, webhooks), `worker` (flow runs), `postgres`, `redis`, `cloudflared` (quick tunnel for Telegram, compose profile `tunnel`) | http://localhost:8080; Telegram via `https://<random>.trycloudflare.com` |
| `erpnext` | `frontend` (nginx), `backend` (gunicorn), `websocket`, `queue-short`, `queue-long`, `scheduler`, `configurator` (runs once), `db` (MariaDB), `redis-cache`, `redis-queue` | http://erp.localhost:8000 |

- Only `127.0.0.1` ports are published. The tunnel is the one public entry.
- Open ERPNext at http://erp.localhost:8000, not `localhost`: live updates (socket.io) accept only the site name as the host. Browsers send every `*.localhost` name to this machine.
- The stacks reach each other by name on the Docker network `welcome-aboard`: ERPNext's queue workers call `http://activepieces`, Activepieces calls `http://erpnext:8080`.
- Pinned versions and their sources: `deploy/stack.env`. Secrets: `.env` (template `.env.example`).
- `deploy/dc.sh <stack> <compose args>` wraps `docker compose` with the right files, project name and env files. Use it for every command below.

## First start

1. **Secrets.** Copy `.env.example` to `.env` in the main checkout, fill it (each key says how), `chmod 600`. In a git worktree, link it: `ln -s <main checkout>/.env .env`.
2. **Activepieces without the tunnel.** `deploy/dc.sh activepieces up -d`. Wait until `deploy/dc.sh activepieces ps` shows `app` as `healthy`.
3. **Activepieces admin.** Open http://localhost:8080 and sign up. The first account owns the platform; after it, sign-up for a new email returns 403 `INVITATION_ONLY_SIGN_UP` (checked 2026-12-04). Do this before step 4: the tunnel makes the sign-up page public.
4. **Tunnel.** `deploy/dc.sh activepieces --profile tunnel up -d`. `deploy/activepieces/set-telegram-webhook.sh --info` prints the tunnel URL and checks Activepieces through it.
5. **ERPNext image.** `deploy/erpnext/build-image.sh` (about 8 min, 4 GB). It records the app commits in image labels: `docker image inspect welcome-aboard-erpnext:<tag> --format '{{json .Config.Labels}}'`. The labels show the commits at build start.
6. **ERPNext.** `deploy/dc.sh erpnext up -d`, then `deploy/erpnext/create-site.sh` (about 2 min; a rerun only re-applies the settings). Open http://erp.localhost:8000, log in as `Administrator` with `ERPNEXT_ADMIN_PASSWORD`, finish the setup wizard (company, currency, timezone; leave "Generate Demo Data" off).
7. **Flows and Telegram.** Create the ERPNext user `activepieces@welcome-aboard.example` (role WA Integration) and its API token, the Telegram connection and the variables, import both flows from `activepieces/flows/`, publish them and fill `WA1_FLOW_ID` and `TELEGRAM_WEBHOOK_FLOW_ID` ([activepieces/README.md](../activepieces/README.md), "Set up on a new instance"). Then run `deploy/activepieces/set-telegram-webhook.sh`. WA-2 uses the generic Webhook trigger because the Telegram piece's own trigger calls `setWebhook` itself, with another secret and URL (piece source at 0.94.0-hotfix.1).

## Checks

| What | Command | Expect |
|---|---|---|
| Containers | `deploy/dc.sh <stack> ps -a` | all `Up`, `app` and `worker` `healthy`; `configurator` `Exited (0)` |
| Activepieces | `curl -s http://127.0.0.1:8080/api/v1/health` | `{"status":"Healthy"}` |
| ERPNext | `curl -s http://127.0.0.1:8000/api/method/ping` | `{"message":"pong"}` |
| Live updates | open http://erp.localhost:8000, browser console (F12) | no socket.io errors |
| Apps on the site | `deploy/dc.sh erpnext exec backend bench --site erp.localhost list-apps` | frappe, erpnext, welcome_aboard |
| Only local ports | `ss -ltn` | 8000 and 8080 on `127.0.0.1` only |
| Tunnel and webhook | `deploy/activepieces/set-telegram-webhook.sh --info` | HTTP 200 through the tunnel; webhook URL on the current tunnel; no recent error |
| WA-1 (ERPNext -> Telegram) | `deploy/activepieces/wa1-test.sh send <chat_id>` | HTTP 200 and Telegram's `{"ok":true,...}`; the message arrives with two buttons, and a press shows up as a run of WA-2 and gets ERPNext's toast: `not_linked` until your Telegram is connected, then `not_allowed` (the test request does not exist) |
| WA-2 linking (Telegram -> ERPNext) | send `/start test-token` to the bot | the reply "This link has expired or was already used…" (ERPNext's `token_invalid`) |
| WA-2 with ERPNext down (local) | `docker network disconnect welcome-aboard erpnext-frontend-1`, send `/start test-token`, then `docker network connect --alias erpnext --alias frontend welcome-aboard erpnext-frontend-1` | the reply "…temporarily unavailable…", an admin alert with HTTP 0 in the `ADMIN_CHAT_ID` chat, a failed WA-2 run; ERPNext itself stays up for the desk |
| ERPNext -> Activepieces | `deploy/dc.sh erpnext exec queue-short curl -s http://activepieces/api/v1/health` | `{"status":"Healthy"}` |
| Activepieces -> ERPNext | `deploy/dc.sh activepieces exec worker curl -s http://erpnext:8080/api/method/ping` | `{"message":"pong"}` |

## Day to day

- **Logs:** `deploy/dc.sh erpnext logs -f backend` (Ctrl+C to stop following).
- **Python change in welcome_aboard** (development mode, `ERPNEXT_APP_SRC` set): `deploy/dc.sh erpnext restart backend queue-short queue-long scheduler`. A schema change (DocType JSON) also needs `deploy/dc.sh erpnext exec backend bench --site erp.localhost migrate`. A new Python dependency needs a new image.
- **JS or CSS bundles** (`app_include_js`): without development mode they need a new image. In development mode the clone hides the bundles built into the image, so they must be built into the clone; the command is not verified yet (first bundle in the app).
- **bench:** `deploy/dc.sh erpnext exec backend bench --site erp.localhost <command>` (console, execute, migrate, backup). Anything that calls Activepieces (a WA-1 test send) runs in `queue-short` instead: only the queue workers are on the shared network.
- **Stop and start:** `deploy/dc.sh <stack> stop` / `start`; for Activepieces add `--profile tunnel` so the tunnel is included. `down` removes the containers but keeps the data volumes; never add `-v` unless the data should go.
- **After every tunnel restart** (WSL restart, `up` that recreates `cloudflared`): run `deploy/activepieces/set-telegram-webhook.sh` again. Telegram keeps undelivered updates for 24 h and redelivers them.
- **New image:** bump `CUSTOM_TAG` in `deploy/stack.env`, run `build-image.sh`, then `deploy/dc.sh erpnext up -d` and `bench --site erp.localhost migrate`.

## Host: proxy

Two layers (PLAN 7.2 item 3). The server admin's Caddy holds 80/443 and the certificates, redirects HTTP to HTTPS and forwards `erp.<domain>` and `flows.<domain>` to our Caddy at `127.0.0.1:<CADDY_HOST_PORT>` (`deploy/stack.env`). Ours serves plain HTTP and keeps every routing rule.

1. **The admin's part**, one request: A records `erp` and `flows` → the host's public IPv4, no AAAA; in the admin's Caddyfile `erp.<domain>, flows.<domain> { reverse_proxy 127.0.0.1:<CADDY_HOST_PORT> }`, with no header changes: Caddy's default `X-Forwarded-For`, `-Proto` and `-Host` are what ours reads.
2. **Start.** `deploy/dc.sh caddy up -d`. Until step 5 of "Host: Activepieces" no webhook passes.

- **Client address.** Every connection through the published port arrives from the proxy network's gateway, so our Caddy takes `X-Forwarded-For` only from that address (`trusted_proxies`) and passes on the address the admin's Caddy saw. The client address travels in that header, so it does not matter that the rootless builtin port driver hides the TCP source: no slirp4netns drop-in is needed. Any process on the host can reach the port and name a client address: that is the host's own trust level.
- **No loopback for the owner's user.** On this host it cannot connect to `127.0.0.1` (refused, likely a firewall rule; checked 2026-12-07), so host-side checks go through the public names: its connections to the host's public IP on 443 do go through.

## Host: Activepieces

The host gets a fresh Activepieces with the flows imported from `activepieces/flows/` (Decision log: Migrate). Before this part, the local Activepieces is stopped right after the ERPNext backup (the local ERPNext may keep running: without Activepieces it cannot reach Telegram), Caddy runs, and ERPNext is restored on the host with its scheduler paused and disabled. Nobody uses the host ERPNext desk before step 6: a new request would go to the restored local WA-1 URL. Commands run on the host in the repository checkout unless a step says WSL.

Rollback until step 7: start the local Activepieces (and the local ERPNext if it is down), `deploy/dc.sh erpnext exec backend bench --site erp.localhost scheduler resume`, then run `set-telegram-webhook.sh` locally. Telegram keeps the presses made while the bot was offline and delivers them after the webhook is set (PLAN E10).

1. **Secrets.** In the host's `.env`:
   - new values for `AP_ENCRYPTION_KEY` (`openssl rand -hex 16`), `AP_JWT_SECRET`, `AP_POSTGRES_PASSWORD`, `TELEGRAM_WEBHOOK_SECRET` and `WA1_WEBHOOK_SECRET` (`openssl rand -hex 32` each);
   - `TELEGRAM_BOT_TOKEN`, `ADMIN_CHAT_ID` and `ERPNEXT_API_TOKEN` copied from the local `.env`: the restored ERPNext keeps the integration user and its key. All three are replaced after the review (PLAN 7.4);
   - `WA1_FLOW_ID`, `TELEGRAM_WEBHOOK_FLOW_ID` and `ACTIVEPIECES_PORT` empty for now.
2. **Start.** `deploy/dc.sh activepieces up -d`, then wait until `deploy/dc.sh activepieces ps` shows `app` as `healthy`.
3. **First admin through an SSH tunnel.** Caddy answers 404 on sign-up (AP5), so the first account, which owns the platform, is made past Caddy. Rootless Docker hides container addresses from the host, so a throwaway proxy publishes the app on the host's loopback for the sign-up only:
   - on the host: `docker run --rm -d --name wa-signup --network welcome-aboard-proxy -p 127.0.0.1:8081:8081 "caddy:$(sed -n 's/^CADDY_TAG=//p' deploy/stack.env)" caddy reverse-proxy --from :8081 --to activepieces:80`;
   - in WSL: `ssh -N -L 8081:127.0.0.1:8081 <user>@<host>`, leave it running and open http://localhost:8081. With no user yet the page shows "Create your account": First Name, Last Name, Email, Password, then **Sign up**. Stop the tunnel with Ctrl+C;
   - on the host: `docker rm -f wa-signup`, so the app is reachable only through Caddy again;
   - from now on sign in at `https://flows.<domain>`.
4. **Activepieces setup.** Steps 1, 3 and 4 of "Set up on a new instance" in [activepieces/README.md](../activepieces/README.md): the Telegram connection, the four variables with the values from the host's `.env`, then import of both flows, the connection picked again in every Telegram step, and **Publish**. Skip step 2: the restored ERPNext has the user and its key.
5. **Flow ids and Caddy.** Put each flow's id into the host's `.env` as `WA1_FLOW_ID` and `TELEGRAM_WEBHOOK_FLOW_ID`. The id is the last part of the webhook URL in the flow's Catch Webhook step, and the part after `/flows/` in the editor's address. Then `deploy/dc.sh caddy up -d --force-recreate`, so Caddy lets WA-2's path through.
6. **ERPNext.** Welcome Aboard Settings: **Outbound Webhook URL** `http://activepieces/api/v1/webhooks/<WA1_FLOW_ID>/sync`, **Shared Secret** the new `WA1_WEBHOOK_SECRET`, then Save (Ctrl+S). The restored values point at the local flow and the old secret.
7. **Telegram webhook.** `deploy/activepieces/set-telegram-webhook.sh`. It checks that `https://flows.<domain>` reaches WA-2 through Caddy, then points the bot there.
8. **Scheduler on.** `deploy/dc.sh erpnext exec backend bench --site erp.<domain> scheduler enable`, then the same with `scheduler resume`; `scheduler status` must say `enabled`. Do not skip it: new messages go out as one-off jobs that run with the scheduler paused, so the whole-path check passes anyway, and only retries, expiry and reminders stop.
9. **Local Activepieces stays off.** It was stopped at the ERPNext backup. The local ERPNext keeps running for checks by script; its deliveries end as Failed with a bell notification. Never start the local Activepieces with this bot, and never run `set-telegram-webhook.sh` locally again: a bot has one webhook, and both sites number requests on from the same backup, so a press on a message the local stack sent could decide the host's request of the same name.

Checks on the host:

| What | Command | Expect |
|---|---|---|
| Webhook | `deploy/activepieces/set-telegram-webhook.sh --info` | HTTP 200 on `https://flows.<domain>`; the webhook URL ends in `TELEGRAM_WEBHOOK_FLOW_ID`; no recent error |
| WA-1 | `deploy/activepieces/wa1-test.sh send <ADMIN_CHAT_ID>` | HTTP 200 and `{"ok":true,...}`; a press on the message shows up as a WA-2 run and gets `not_allowed` (the test request does not exist) |
| WA-2 linking | send `/start test-token` to the bot | the `token_invalid` reply |
| Refusals from outside | `curl -s -o /dev/null -w '%{http_code}\n' https://flows.<domain>/api/v1/webhooks/<WA1_FLOW_ID>/sync`, the same for `/api/v1/authentication/sign-up` | 404 for both |
| HTTPS end to end | `curl -s -D - -o /dev/null https://erp.<domain>/login`, from WSL | `Strict-Transport-Security`, and `Secure` on every `Set-Cookie` |
| Client address | log in at `https://erp.<domain>`, open `https://erp.<domain>/app/activity-log` and the newest entry of your login | its **IP Address** is your own public address, not a `172.x` one |
| Whole path | submit a request as an employee in ERPNext, press Approve in Telegram as its approver | state Approved; the message loses its buttons |

## Tracker (ERPNext Projects)

The project "Welcome Aboard" and its tasks come from the task table in `docs/PLAN.md` section 8.

- **After a change to that table:** `java tracker/PlanToCsv.java docs/PLAN.md docs/tasks.csv` (JDK 21, checks IDs, phases, sizes and dependencies), commit both files, then `tracker/load.sh`.
- **What `tracker/load.sh` does:** creates the missing tasks in plan order, finds the others by the ID at the start of the subject, and brings the plan's part of each task in line with the CSV: subject, the Result and Done when paragraphs, expected time (S 2 h, M 4 h, L 8 h), parent (the phase) and Depends On (rows are added, never removed). It prints every change and `N changes` at the end; a rerun prints `0 changes`.
- **Status, Assign To, comments:** `tracker/update.sh changes.json` applies them as the user in `TRACKER_OWNER` (the owner's login, never Administrator), so the timeline shows the owner. The format is at the top of `tracker/update_task.py`. A task already on the given status path continues from its current status, and a rerun changes nothing.
- **What `load.sh` never touches:** status, the Notes paragraph, comments and dates; people edit those in ERPNext. It deletes nothing: work dropped from the plan is set to Cancelled by hand, with a reason. A description whose Result or Done when paragraph was removed by hand is reported as a `WARNING` and left as it is. Non-task items of Depends on (such as "host chosen") go into the Notes paragraph when the task is created and are not synced later.
- **Once, on the first run:** Track Changes on Task (status moves appear in the timeline), the role `Tracker Reader` (read, report and export on Project and Task, no write; like any reader in Frappe it can still comment, like and assign, shown in the timeline) and the user `tracker-reviewer@welcome-aboard.example` with only that role, the Projects workspace as its home and every other module blocked.
- **After an ERPNext upgrade:** Project and Task now have their own permission rules (Custom DocPerm), so new standard rules from the upgrade do not apply. Role Permissions Manager → Project, then Task → Restore Original Permissions, then `tracker/load.sh` adds the Tracker Reader rule again.
- **Reviewer password:** the user has none until the owner sets it by hand: User list → `tracker-reviewer@…` → tab Settings → Set New Password → Save. It goes only into the submission message, never into git or chat.
- `bench execute` imports only installed apps, so the loader runs as a script with the bench's Python from `sites/`, with the same init, connect and commit.

## Limits and assumptions

- Quick tunnel: no uptime guarantee, at most 200 requests in flight, a new hostname on every start (Cloudflare docs, "Quick Tunnels"). It exposes the whole Activepieces app; the login rate limit keys on `cf-connecting-ip`, which Cloudflare sets.
- Development mode mounts the host clone over the app in the image: writable only in `backend` (developer mode saves DocTypes there), read-only elsewhere, and its `.git` read-only everywhere. frappe_docker advises against source mounts in production, so the release (T33) runs without `compose.dev.yaml`.
- `create-site.sh` gives the passwords to `bench` on stdin: `bench` writes its command line to `logs/bench.log`.
- Stopping the worker waits up to 705 s for running flows (upstream `stop_grace_period`).
- The frappe_docker v15 recipe uses MariaDB 11.8 (pinned here to 11.8.10), so `bench` prints "MariaDB version ... is more than 10.8 which is not yet tested with Frappe Framework". Site creation and the checks above pass with it.
