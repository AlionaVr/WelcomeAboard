#!/usr/bin/env bash
# Call flow WA-1 (ERPNext -> Telegram) the way ERPNext does (activepieces/README.md) and print the answer.
#   deploy/activepieces/wa1-test.sh send <chat_id>               test request with Approve and Reject buttons
#   deploy/activepieces/wa1-test.sh edit <chat_id> <message_id>  mark it decided and drop the buttons
#   deploy/activepieces/wa1-test.sh checks <chat_id>             refusals: wrong secret, unknown op, Telegram error
# Reads WA1_WEBHOOK_SECRET and WA1_FLOW_ID from .env. Runs curl inside the Activepieces app container, never
# through the tunnel or Caddy (Caddy refuses WA-1): rootless Docker hides container addresses from the host.
set -euo pipefail

# shellcheck source=../lib.sh
. "$(dirname "${BASH_SOURCE[0]}")/../lib.sh"
require_env_file
# Only the keys it needs, not exported: the Python and curl children never see the other secrets.
secret=$(env_value WA1_WEBHOOK_SECRET)
flow_id=$(env_value WA1_FLOW_ID)

usage() { die "usage: deploy/activepieces/wa1-test.sh send <chat_id> | edit <chat_id> <message_id> | checks <chat_id>"; }

[[ -n $secret && -n $flow_id ]] || die "set WA1_WEBHOOK_SECRET and WA1_FLOW_ID in $ENV_FILE"
# The app serves on port 80 inside its container (AP_PORT).
url="http://127.0.0.1:80/api/v1/webhooks/$flow_id/sync"
request=ACR-TEST-00001

# wa1 SECRET OP CHAT_ID [MESSAGE_ID]: POST one WA-1 call and print the HTTP status and the body.
# URL, secret and body reach curl as a config on stdin, so the secret never shows in a process list.
wa1() {
  {
    printf 'url = "%s"\nheader = "X-WA-Secret: %s"\n' "$url" "$1"
    OP=$2 CHAT_ID=$3 MESSAGE_ID=${4:-} REQUEST=$request python3 -I - <<'PY'
import json, os

op, request = os.environ["OP"], os.environ["REQUEST"]
text = (f"🔐 <b>Access request {request}</b> (test from wa1-test.sh)\n\n"
        "Employee: Test Employee, QA Engineer\nServices:\n • Jira: Write\nNeeded by: 10 Dec 2026")
telegram = {"chat_id": int(os.environ["CHAT_ID"]), "parse_mode": "HTML"}
if os.environ["MESSAGE_ID"]:
    telegram["message_id"] = int(os.environ["MESSAGE_ID"])
    telegram["text"] = text + "\n\n✅ Approved by you"
    telegram["reply_markup"] = {"inline_keyboard": []}
else:
    telegram["text"] = text
    telegram["reply_markup"] = {"inline_keyboard": [[
        {"text": "✅ Approve", "callback_data": f"wa|{request}|1|A"},
        {"text": "❌ Reject", "callback_data": f"wa|{request}|1|R"},
    ]]}
body = json.dumps({"op": op, "outbox": "TEST", "telegram": telegram,
                   "request": {"name": request, "employee": "Test Employee",
                               "services": ["Jira: Write"], "needed_by": "2026-12-10"}})
# A quoted value in a curl config takes backslash escapes.
print('data-binary = "' + body.replace("\\", "\\\\").replace('"', '\\"') + '"')
PY
  } | "$DEPLOY_DIR/dc.sh" activepieces exec -T app \
    curl -sS --max-time 40 -w '\nHTTP %{http_code}\n' -H 'Content-Type: application/json' -K -
}

case ${1:-} in
  send)
    (($# == 2)) || usage
    wa1 "$secret" send "$2"
    ;;
  edit)
    (($# == 3)) || usage
    wa1 "$secret" edit "$2" "$3"
    ;;
  checks)
    (($# == 2)) || usage
    echo "== wrong secret: expect a refusal and a failed run in the history"
    wa1 wrong-secret send "$2"
    echo "== unknown op: expect ok false, error_code 400"
    wa1 "$secret" delete "$2"
    echo "== chat that does not exist: expect Telegram's own error, ok false"
    wa1 "$secret" send 1
    ;;
  *) usage ;;
esac
