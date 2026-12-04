#!/usr/bin/env bash
# Point the Telegram bot at flow WA-2 through the current quick tunnel (Decision log: Tunnel).
# The tunnel hostname changes whenever cloudflared starts: run this again after every start.
#   deploy/activepieces/set-telegram-webhook.sh          setWebhook, then show the webhook state
#   deploy/activepieces/set-telegram-webhook.sh --info   only show the tunnel and webhook state
# Reads TELEGRAM_BOT_TOKEN, TELEGRAM_WEBHOOK_SECRET and TELEGRAM_WEBHOOK_FLOW_ID from .env.
# WA-2 must use the generic Webhook trigger: the Telegram piece's own trigger calls setWebhook itself,
# with its own secret and AP_FRONTEND_URL, and drops pending updates.
set -euo pipefail

# shellcheck source=../lib.sh
. "$(dirname "${BASH_SOURCE[0]}")/../lib.sh"
load_secrets

mode=apply
case ${1:-} in
  '') ;;
  --info) mode=info ;;
  *) die "usage: deploy/activepieces/set-telegram-webhook.sh [--info]" ;;
esac

# cloudflared's image has no shell or curl; the app container has curl and shares its network.
tunnel_host() {
  "$DEPLOY_DIR/dc.sh" activepieces exec -T app curl -fsS --max-time 5 http://cloudflared:20241/quicktunnel |
    python3 -c 'import json, sys; print(json.load(sys.stdin)["hostname"].removeprefix("https://"))'
}

# telegram METHOD JSON: call the Bot API. The token goes through a curl config on a file descriptor,
# so it never shows in the process list or the output.
telegram() {
  curl -sS --max-time 20 -H 'Content-Type: application/json' -d "$2" \
    -K <(printf 'url = "https://api.telegram.org/bot%s/%s"\n' "$TELEGRAM_BOT_TOKEN" "$1")
}

host=$(tunnel_host) || die "no tunnel hostname: is cloudflared running? deploy/dc.sh activepieces ps"
echo "tunnel: https://$host"
health=$(curl -sS --max-time 20 -o /dev/null -w '%{http_code}' "https://$host/api/v1/health") || health=000
echo "Activepieces through the tunnel: HTTP $health"

if [[ $mode == apply ]]; then
  [[ -n ${TELEGRAM_BOT_TOKEN:-} && -n ${TELEGRAM_WEBHOOK_SECRET:-} && -n ${TELEGRAM_WEBHOOK_FLOW_ID:-} ]] ||
    die "set TELEGRAM_BOT_TOKEN, TELEGRAM_WEBHOOK_SECRET and TELEGRAM_WEBHOOK_FLOW_ID in $ENV_FILE"
  [[ $health == 200 ]] || die "the tunnel does not reach Activepieces yet; retry in a minute"
  # Pending updates are kept: Telegram redelivers what arrived while the tunnel was down (PLAN E10).
  body=$(WEBHOOK_URL="https://$host/api/v1/webhooks/$TELEGRAM_WEBHOOK_FLOW_ID" python3 -c 'import json, os
print(json.dumps({"url": os.environ["WEBHOOK_URL"], "secret_token": os.environ["TELEGRAM_WEBHOOK_SECRET"],
                  "allowed_updates": ["message", "callback_query"]}))')
  telegram setWebhook "$body" | python3 -c 'import json, sys
r = json.load(sys.stdin)
print("setWebhook:", "ok" if r.get("ok") else "FAILED: " + str(r.get("description")))
sys.exit(0 if r.get("ok") else 1)'
fi

if [[ -n ${TELEGRAM_BOT_TOKEN:-} ]]; then
  telegram getWebhookInfo '{}' | python3 -c 'import json, sys, datetime
r = json.load(sys.stdin)
if not r.get("ok"):
    sys.exit("getWebhookInfo FAILED: " + str(r.get("description")))
info = r["result"]
print("webhook url:", info.get("url") or "(none)")
print("pending updates:", info.get("pending_update_count"))
print("allowed updates:", info.get("allowed_updates", "(all default)"))
if info.get("last_error_date"):
    when = datetime.datetime.fromtimestamp(info["last_error_date"]).isoformat(" ", "seconds")
    print("last error:", when, info.get("last_error_message"))'
else
  echo "TELEGRAM_BOT_TOKEN is empty: webhook state not shown"
fi
