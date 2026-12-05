# Activepieces flows

Activepieces only carries messages between ERPNext and Telegram. Request state lives in ERPNext.
The files in `flows/` are UI exports, with secrets replaced by `<KEY>` placeholders.

| Flow | File | Trigger | Does |
|---|---|---|---|
| WA-1 ERPNext to Telegram | `flows/wa-1-erpnext-to-telegram.json` | Catch Webhook, called on `/sync` | Sends or edits one Telegram message and returns Telegram's answer as is |
| WA-2 Telegram inbound | `flows/wa-2-telegram-inbound.json` | Catch Webhook, set as the bot's webhook | Takes button presses and messages from Telegram |

## WA-1 contract

ERPNext calls `POST http://activepieces/api/v1/webhooks/<WA1_FLOW_ID>/sync` with the header `X-WA-Secret: <WA1_WEBHOOK_SECRET>` and this body:

```json
{
  "op": "send",
  "outbox": "<outbox row id>",
  "telegram": {"chat_id": 123, "parse_mode": "HTML", "text": "...", "reply_markup": {"inline_keyboard": []}},
  "request": {"name": "ACR-2026-00012", "employee": "...", "services": ["..."], "needed_by": "2026-12-10"}
}
```

- `op` is `send` (Telegram `sendMessage`) or `edit` (`editMessageText`, `telegram.message_id` set). `telegram` goes to Telegram unchanged. `outbox` and `request` are there for the run history only.
- **Answer:** HTTP 200 with Telegram's JSON, success or error: `{"ok": true, "result": {...}}` or `{"ok": false, "error_code": 400, "description": "..."}`. ERPNext reads `message_id` and decides on retries from this body.
- **Unknown `op`:** HTTP 200 `{"ok": false, "error_code": 400, "description": "Unknown op"}`.
- **Wrong or missing secret:** HTTP 500 `{"message": "The flow has failed and there is no response returned"}` at once. The run history shows a failed run: "Webhook authentication failed".
- **Telegram unreachable:** the piece returns the network error as a string, the JSON response step fails, and the caller gets the same HTTP 500, a body without `ok`, so ERPNext retries later (from the piece source, not tested).
- The same edit sent twice gets Telegram's 400 "message is not modified", which ERPNext counts as delivered.

Test from the host: `deploy/activepieces/wa1-test.sh send|edit|checks` (see its header).

WA-1 is meant for ERPNext on the internal network only, but the tunnel forwards every path, so it also answers from outside. The public proxy must block `/api/v1/webhooks/<WA1_FLOW_ID>` and everything under it (T28).

## WA-2 (skeleton, T09)

Telegram sends updates with the header `X-Telegram-Bot-Api-Secret-Token`. The trigger rejects any request without the right value: the caller still gets HTTP 200, and no run appears in the history. A router then picks the first match:

- `callback_query` with data starting `wa|`: answer the press with an alert. Decisions come in T20.
- A message `/start <token>`: a placeholder reply. Linking comes in T16.
- Anything else: a help text.

`deploy/activepieces/set-telegram-webhook.sh` points the bot at WA-2. It uses the generic Webhook trigger because the Telegram piece's own trigger calls `setWebhook` itself, with its own secret and URL.

## Set up on a new instance

1. **Connection:** Connections → New → Telegram Bot, name `welcome-aboard-bot`, token `TELEGRAM_BOT_TOKEN`.
2. **Variables:** Variables → New variable, `WA1_WEBHOOK_SECRET` and `TELEGRAM_WEBHOOK_SECRET`, with the same values as in `.env`. To change a value later: ⋯ → Edit → **Rotate value** → **Save new value**. Closing the dialog keeps the old value.
3. **Import:** Flows → Import Flow, once per file. In every Telegram step choose the connection again: the export names it by its old internal id. Publish both flows.
4. **Ids:** put each flow's id (the last part of its webhook URL) into `.env` as `WA1_FLOW_ID` and `TELEGRAM_WEBHOOK_FLOW_ID`, then run `deploy/activepieces/set-telegram-webhook.sh`.

Import on a fresh instance is not tested yet (assumption).

## Export after a change

Flow menu ⋯ → Export, then:

```sh
deploy/activepieces/save-flow-export.sh ~/Downloads/<file>.json activepieces/flows/<name>.json
```

The Telegram piece keeps its base URL, bot token included, in each Custom API Call step's form cache, so every export carries the token. The script replaces it, every other value from `.env` and anything shaped like a secret, refuses to write if one is left, and deletes the downloaded file after a clean write. From a worktree, point `WA_ENV_FILE` at the main checkout's `.env`.

The same cache sits in plain text in the Activepieces database, outside the encrypted connection. Keep a database dump as secret as `.env`.

## Pitfalls seen while building

- **Custom API Call URL:** the field starts filled with `https://api.telegram.org/bot<token>/`. Replace it with the method name only (`sendMessage`), or the token is saved in the step.
- **JSON fields:** they start with `{}`. A token inserted after it becomes text, not an object. Leave only the token, for example `{{trigger['output']['body']['telegram']}}`.
- **Variable references:** type `{{variables['NAME']}}` with the variable's name in it; Activepieces puts in the value at run time. Never paste the value itself into a step.
- **Return Response body:** `{{step_2.output.body ?? step_2.output.response?.body}}` is evaluated as JavaScript. It returns Telegram's body on success and on a Telegram error ("Return Error as Output" on). `step_N` is the Custom API Call step of the same branch.
- **Sample data:** the editor saves sample data only while Test Trigger is listening. A request sent before that is ignored.
