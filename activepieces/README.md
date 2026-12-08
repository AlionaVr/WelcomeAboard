# Activepieces flows

Activepieces only carries messages between ERPNext and Telegram. Request state lives in ERPNext.
The files in `flows/` are UI exports, with secrets replaced by `<KEY>` placeholders.

| Flow | File | Trigger | What it does |
|---|---|---|---|
| WA-1 ERPNext to Telegram | `flows/wa-1-erpnext-to-telegram.json` | Catch Webhook, called on `/sync` | Sends or edits one Telegram message and returns Telegram's answer as is |
| WA-2 Telegram inbound | `flows/wa-2-telegram-inbound.json` | Catch Webhook, set as the bot's webhook | Passes button presses, `/start` links and reject-reason replies to ERPNext and answers them; alerts the admin when ERPNext does not answer; replies to other messages |

## WA-1: ERPNext to Telegram

ERPNext calls `POST http://activepieces/api/v1/webhooks/<WA1_FLOW_ID>/sync` with the header `X-WA-Secret: <WA1_WEBHOOK_SECRET>` and this body:

```json
{
  "op": "send",
  "outbox": "<outbox row id>",
  "telegram": {"chat_id": 123, "parse_mode": "HTML", "text": "...", "reply_markup": {"inline_keyboard": []}},
  "request": {"name": "ACR-2026-00012", "employee": "...", "services": ["..."], "needed_by": "2026-12-10"}
}
```

- `op` is `send` (Telegram `sendMessage`) or `edit` (`editMessageText`, `telegram.message_id` set).
- `telegram` goes to Telegram unchanged. `outbox` and `request` are there for the run history only.

What ERPNext gets back:

| Case | Answer |
|---|---|
| Telegram answered | HTTP 200 with Telegram's JSON, success or error: `{"ok": true, "result": {...}}` or `{"ok": false, "error_code": 400, "description": "..."}`. ERPNext reads `message_id` and decides on retries from this body |
| Unknown `op` | HTTP 200 `{"ok": false, "error_code": 400, "description": "Unknown op"}` |
| Wrong or missing secret | HTTP 500 `{"message": "The flow has failed and there is no response returned"}` at once. The run history shows a failed run: "Webhook authentication failed" |
| Telegram unreachable | The piece returns the network error as a string, the JSON response step fails, and the caller gets the same HTTP 500, a body without `ok`, so ERPNext retries later (from the piece source, not tested) |
| The same edit sent twice | Telegram's 400 "message is not modified", which ERPNext counts as delivered |

Test from the host: `deploy/activepieces/wa1-test.sh send|edit|checks` (see its header).

WA-1 is meant for ERPNext on the internal network only, but the tunnel forwards every path, so it also answers from outside. The public proxy must block `/api/v1/webhooks/<WA1_FLOW_ID>` and everything under it (T28).

## WA-2: Telegram to ERPNext

Telegram sends updates with the header `X-Telegram-Bot-Api-Secret-Token`. The trigger rejects any request without the right value: the caller still gets HTTP 200, and no run appears in the history.

A router then picks the first match:

| Update | Step that calls ERPNext | ERPNext method | Body | Codes answered with ERPNext's text |
|---|---|---|---|---|
| `callback_query` with data starting `wa\|` (T38) | **Decide in ERPNext** | `decide_access_request` | `request`, `round` and `action` split from `wa\|<request>\|<round>\|<action>`, plus `telegram_user_id`, `chat_id`, `message_id` and `callback_query_id` of the press | `done`, `outdated`, `not_allowed`, `not_linked` |
| A message that starts with `/start` and is not just `/start` (T16), sent by Connect Telegram's deep link | **Link in ERPNext** | `link_telegram` | `token` (the text after the first space, empty if none), `telegram_user_id`, `chat_id`, `chat_type` and `username` of the message | `linked`, `token_invalid`, `already_linked_elsewhere`, `not_private` |
| A reply to a message, with text that does not start with `/` (T34); checked after `/start`, so a `/start <token>` sent as a reply still links | **Reason in ERPNext** | `add_decision_reason` | `chat_id`, `message_id` of the replied message, `telegram_user_id` and `text` | `saved`, `not_allowed`, `not_linked` |
| `callback_query` with any other data (T20) | none | | | answered without text, so Telegram stops the spinner |
| Anything else, `/start` alone included | none | | | a help text |

The three ERPNext calls are HTTP piece steps and work the same way:

- `POST http://erpnext:8080/api/method/welcome_aboard.api.<method>` as the WA Integration user, header `Authorization: token {{variables['ERPNEXT_API_TOKEN']}}`.
- Timeout 10 s. On Failure: continue on all errors, so a failure comes back as data instead of stopping the run.
- A router after each call checks `body.message.code` against the exact codes in the table. A match sends ERPNext's text; anything else (no answer, non-2xx, unknown body; a missing field resolves to an empty string) goes to the unavailable branch below.
- ERPNext does every check. WA-2 only passes the update on.

Per branch:

- **Decide.** Router **ERPNext answer** answers the press with ERPNext's `toast` and `show_alert` (Show Alert is a dynamic value). Both answer steps of a press, this one and the unavailable one, have Add Error Handler on, so a press Telegram no longer accepts ("query is too old") does not fail the run. WA-2 never edits the message: after a decision ERPNext edits it through WA-1.
- **Link.** Router **ERPNext link answer** sends ERPNext's `reply` to the chat as plain text (Format: None, so names cannot break the markup). ERPNext checks everything, including private chat and the one-time token.
- **Reason.** Router **ERPNext reason answer** has each code in its own Or group; **Reply with ERPNext reason** sends ERPNext's `reply` as plain text. ERPNext decides who may add the reason: only the person who rejected, from their linked chat.

**Unavailable branch** (T20, PLAN 3.3), the same for all three ERPNext calls:

1. Tell the person: the press gets a pop-up ("…so your choice may not be saved. Check this message in a minute…"), a `/start` gets "…Press Connect Telegram in Welcome Aboard again in a minute.", a reason reply gets "…so the reason may not be saved. Send it again in a minute."
2. **Alert admin** sends "Welcome Aboard: ERPNext did not answer … (HTTP <status>)" to the chat in the variable `ADMIN_CHAT_ID`. The status comes from the HTTP step: `0` means no answer at all (unknown host, refused, timeout), `401` or `403` a key ERPNext no longer accepts (a disabled integration user gave 401 on the host, E22).
3. Flow Helper **Fail Flow** ends the run as failed, so it stands out in the run history. The Community Edition sends no failure alerts of its own.

Steps 1 and 2 have Add Error Handler on, so a failed answer or alert still reaches Fail Flow.

`deploy/activepieces/set-telegram-webhook.sh` points the bot at WA-2. It uses the generic Webhook trigger because the Telegram piece's own trigger calls `setWebhook` itself, with its own secret and URL.

## Set up on a new instance

1. **Connection.** Connections → **New Connection** → Telegram Bot, Connection Name `welcome-aboard-bot`, Bot Token `TELEGRAM_BOT_TOKEN` → **Save**.
2. **ERPNext user.** `activepieces@welcome-aboard.example`, role WA Integration only, no welcome email. On its form: Settings → API Access → **Generate Keys** → **Copy token to clipboard** (the secret is shown once). The `<api_key>:<api_secret>` token goes into `.env` as `ERPNEXT_API_TOKEN`.
3. **Variables.** Variables → New variable → **Create**, for `WA1_WEBHOOK_SECRET`, `TELEGRAM_WEBHOOK_SECRET`, `ERPNEXT_API_TOKEN` and `ADMIN_CHAT_ID`, with the same values as in `.env`. To change a value later: ⋯ → Edit → **Rotate value** → **Save new value**. Closing the dialog keeps the old value.
4. **Import.** Automations → **Import** → **Import Flow** (in an empty project: Build a Flow → **Import**), Flow: one file → **Import**; the flow opens in the editor. Do it for both files. The browser takes them from your local checkout, so check out the commit you deploy.
5. **Connection in every Telegram step.** The export names the connection by the old instance's internal id, so on a new instance the field shows "Connection not found". Pick `welcome-aboard-bot` in each:
   - WA-1, 2 steps (both Custom API Call);
   - WA-2, 11 steps: Answer with ERPNext toast, Answer unavailable, Alert admin, Reply with ERPNext text, Reply unavailable, Alert admin (link), Reply with ERPNext reason, Reply unavailable (reason), Alert admin (reason), Answer other button, Send Text Message.

   Variables need nothing: steps find them by name. Then **Publish** each flow.
6. **Ids.** Put each flow's id (the last part of its webhook URL) into `.env` as `WA1_FLOW_ID` and `TELEGRAM_WEBHOOK_FLOW_ID`. In ERPNext, Welcome Aboard Settings: **Outbound Webhook URL** `http://activepieces/api/v1/webhooks/<WA1_FLOW_ID>/sync`, **Shared Secret** `WA1_WEBHOOK_SECRET`, Save. Then run `deploy/activepieces/set-telegram-webhook.sh`.

Import tested on the local instance (2026-12-06): copies of both files came out as valid drafts equal to the exports, found all four variables and ran through `/draft/sync` (WA-1 reached Telegram, WA-2 got ERPNext's answer). The old connection exists locally, so the "Connection not found" re-pick comes from the 0.94 UI source and is first done on the host.

## Reviewer account (read only)

Reviewers get `activepieces-reviewer@welcome-aboard.example`, a Member with the Viewer role on the flows' project (PLAN AP4). The Community Edition has no UI for project roles, but it enforces them.

1. As the admin: Platform Admin → Users → Invite, the reviewer e-mail, Platform Role Member. Without SMTP the dialog shows the invitation link; it works for 7 days, so keep it out of chats.
2. On the host `deploy/activepieces/signup-tunnel.sh up`, then the SSH command it prints, in WSL.
3. In a new private window (a saved admin session for `http://localhost:8081` skips the form): the invitation link with `https://flows.<domain>` replaced by `http://localhost:8081` → **Accept invitation**, then `http://localhost:8081/sign-in?email=<reviewer e-mail, URL-encoded>` → "Create your account": First name, Last name, a password of 8–64 characters with a lowercase and an uppercase letter, a digit and a special character → **Sign up**.
4. On the host `deploy/activepieces/signup-tunnel.sh down`, then from `~/WelcomeAboard`: `deploy/dc.sh activepieces exec -T postgres sh -c 'psql -X -U "$POSTGRES_USER" -d "$POSTGRES_DB"' < deploy/activepieces/reviewer-viewer.sql` → `INSERT 0 1`.

The reviewer's own project is empty, and signing in at the root lands there. The README and the guide link `/sign-in?from=/projects/<id>/automations`, so after sign-in the flows' project opens. A plain project link works only when already signed in: for a signed-out visitor the route guard logs out with a hard redirect to `/sign-in`, which drops `from`. Checked on the host (2026-12-08) over the API as the reviewer: flows and runs 200, a variable reveal 403, creating a flow 403. A Viewer still reads run data and flow definitions, so the secret rotation after the review stays (PLAN 7.4). Undo: Platform Admin → Users → the reviewer → Delete User.

## Export after a change

Flow menu ⋯ → Export, then:

```sh
deploy/activepieces/save-flow-export.sh ~/Downloads/<file>.json activepieces/flows/<name>.json
```

The script replaces the bot token, every other value from `.env` and anything shaped like a secret, refuses to write if one is left, and deletes the downloaded file after a clean write. From a worktree, point `WA_ENV_FILE` at the main checkout's `.env`.

## Where secrets end up

- **Exports.** The Telegram piece keeps its base URL, bot token included, in each Custom API Call step's form cache, so every export carries the token. `save-flow-export.sh` removes it (above).
- **Database.** The same cache sits in plain text in the Activepieces database, outside the encrypted connection. Keep a database dump as secret as `.env`.
- **Run history.** WA-2's trigger output keeps every request header, so `TELEGRAM_WEBHOOK_SECRET` is in plain text in each run and in the saved sample data. With it anyone can forge a button press as any approver: treat an Activepieces login, the run history and a database dump as decision rights.
- **Steps.** A step holds a variable reference such as `{{variables['NAME']}}`, never the value (see Pitfalls).

## Pitfalls seen while building

- **Custom API Call URL:** the field starts filled with `https://api.telegram.org/bot<token>/`. Replace it with the method name only (`sendMessage`), or the token is saved in the step.
- **JSON fields:** they start with `{}`. A token inserted after it becomes text, not an object. Leave only the token, for example `{{trigger['output']['body']['telegram']}}`.
- **Variable references:** type `{{variables['NAME']}}` with the variable's name in it; Activepieces puts in the value at run time. Never paste the value itself into a step.
- **Return Response body:** `{{step_2.output.body ?? step_2.output.response?.body}}` is evaluated as JavaScript. It returns Telegram's body on success and on a Telegram error ("Return Error as Output" on). `step_N` is the Custom API Call step of the same branch.
- **Sample data:** the editor saves sample data only while the trigger test is listening. A request sent before that is ignored. The button is **Test Trigger** on the first test and **Retest Step** once sample data exists. A published flow opens read-only and hides it: press **Edit flow** first.
- **Continue on failure:** on piece steps 0.94 calls it **Add Error Handler**. The HTTP piece hides it and has its own On Failure setting.
- **Error handler branches:** Add Error Handler draws Success and Failure branches under the step. A step added inside one runs only in that case; add the next step with the **+** below the point where both branches join, so it runs either way.
- **Send Text Message format:** it defaults to MarkdownV2, which rejects unescaped `(`, `.` or `-`. Set Format to None for plain texts.
