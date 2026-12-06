#!/usr/bin/env bash
# Call flow WA-1 (ERPNext -> Telegram) the way ERPNext does (activepieces/README.md) and print the answer.
#   deploy/activepieces/wa1-test.sh send <chat_id>               test request with Approve and Reject buttons
#   deploy/activepieces/wa1-test.sh edit <chat_id> <message_id>  mark it decided and drop the buttons
#   deploy/activepieces/wa1-test.sh checks <chat_id>             refusals: wrong secret, unknown op, Telegram error
# Reads WA1_WEBHOOK_SECRET and WA1_FLOW_ID from .env. Calls Activepieces directly, never through the tunnel
# or Caddy: locally on its 127.0.0.1 port, on the host on the app container's address.
set -euo pipefail

# shellcheck source=../lib.sh
. "$(dirname "${BASH_SOURCE[0]}")/../lib.sh"
require_env_file
# Only the keys it needs, not exported: the Python and curl children never see the other secrets.
secret=$(env_value WA1_WEBHOOK_SECRET)
flow_id=$(env_value WA1_FLOW_ID)
port=$(env_value ACTIVEPIECES_PORT)

usage() { die "usage: deploy/activepieces/wa1-test.sh send <chat_id> | edit <chat_id> <message_id> | checks <chat_id>"; }

[[ -n $secret && -n $flow_id ]] || die "set WA1_WEBHOOK_SECRET and WA1_FLOW_ID in $ENV_FILE"
if [[ -n $PUBLIC_DOMAIN ]]; then
  # The host publishes no Activepieces port and Caddy refuses WA-1; the host reaches container addresses.
  app=$("$DEPLOY_DIR/dc.sh" activepieces ps -q app)
  [[ -n $app ]] || die "the activepieces app container is not running"
  addr=$(docker inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}} {{end}}' "$app" | awk '{print $1}')
  base=http://$addr:80
else
  base=http://127.0.0.1:${port:-8080}
fi
url="$base/api/v1/webhooks/$flow_id/sync"
request=ACR-TEST-00001

# wa1 SECRET OP CHAT_ID [MESSAGE_ID]: POST one WA-1 call and print the HTTP status and the body.
# The secret goes through a curl config on a file descriptor, so it never shows in the process list.
wa1() {
  local body
  body=$(OP=$2 CHAT_ID=$3 MESSAGE_ID=${4:-} REQUEST=$request python3 -I - <<'PY'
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
print(json.dumps({"op": op, "outbox": "TEST", "telegram": telegram,
                  "request": {"name": request, "employee": "Test Employee",
                              "services": ["Jira: Write"], "needed_by": "2026-12-10"}}))
PY
  )
  curl -sS --max-time 40 -w '\nHTTP %{http_code}\n' -H 'Content-Type: application/json' -d "$body" \
    -K <(printf 'url = "%s"\nheader = "X-WA-Secret: %s"\n' "$url" "$1")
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
