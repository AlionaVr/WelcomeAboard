#!/usr/bin/env bash
# Point the Telegram bot at flow WA-2: on the host at https://flows.<PUBLIC_DOMAIN> through Caddy,
# locally through the current quick tunnel (Decision log: Tunnel).
#   deploy/activepieces/set-telegram-webhook.sh          setWebhook, then show the webhook state
#   deploy/activepieces/set-telegram-webhook.sh --info   only show the public URL and webhook state
# Locally, run it after every tunnel start (the hostname changes). Reads the TELEGRAM_* keys from .env.
# WA-2 uses the generic Webhook trigger: the Telegram piece's own trigger would set its own webhook and secret.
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
  local json
  json=$("$DEPLOY_DIR/dc.sh" activepieces exec -T app \
    curl -fsS --max-time 5 http://cloudflared:20241/quicktunnel 2>/dev/null) || return 1
  python3 -I -c 'import json, sys; print(json.load(sys.stdin)["hostname"].removeprefix("https://"))' <<<"$json"
}

# telegram METHOD JSON: call the Bot API with the token in a curl config and the body on stdin, both out of ps.
telegram() {
  printf '%s' "$2" | curl -sS --max-time 20 -H 'Content-Type: application/json' --data-binary @- \
    -K <(printf 'url = "https://api.telegram.org/bot%s/%s"\n' "$TELEGRAM_BOT_TOKEN" "$1")
}

# http_code [curl options] URL: the HTTP status, 000 when there is no answer.
http_code() {
  local code
  code=$(curl -sS --max-time 20 -o /dev/null -w '%{http_code}' "$@") || code=000
  echo "$code"
}

host=
health=000
if [[ -n $PUBLIC_DOMAIN ]]; then
  host=flows.$PUBLIC_DOMAIN
  echo "public URL: https://$host"
elif host=$(tunnel_host); then
  echo "tunnel: https://$host"
else
  host=
  echo "tunnel: unavailable (start it: deploy/dc.sh activepieces --profile tunnel up -d)"
fi
if [[ -n $host ]]; then
  health=$(http_code "https://$host/api/v1/health")
  echo "Activepieces at https://$host: HTTP $health"
fi

if [[ $mode == apply ]]; then
  [[ -n ${TELEGRAM_BOT_TOKEN:-} && -n ${TELEGRAM_WEBHOOK_SECRET:-} && -n ${TELEGRAM_WEBHOOK_FLOW_ID:-} ]] ||
    die "set TELEGRAM_BOT_TOKEN, TELEGRAM_WEBHOOK_SECRET and TELEGRAM_WEBHOOK_FLOW_ID in $ENV_FILE"
  check_public_flow_id "$TELEGRAM_WEBHOOK_FLOW_ID" "${WA1_FLOW_ID:-}"
  [[ -n $host ]] || die "the tunnel is not running: deploy/dc.sh activepieces --profile tunnel up -d"
  [[ $health == 200 ]] || die "https://$host does not reach Activepieces yet; retry in a minute"
  if [[ -n $PUBLIC_DOMAIN ]]; then
    # Caddy lets only WA-2's webhook through. Without the secret header WA-2 answers 200 and starts no run.
    code=$(http_code -X POST -H 'Content-Type: application/json' --data '{}' \
      "https://$host/api/v1/webhooks/$TELEGRAM_WEBHOOK_FLOW_ID")
    [[ $code == 200 ]] || die "the WA-2 webhook answers HTTP $code: check TELEGRAM_WEBHOOK_FLOW_ID," \
      "then deploy/dc.sh caddy up -d --force-recreate"
  fi
  # Pending updates are kept: Telegram redelivers what arrived while the webhook was unreachable (PLAN E10).
  body=$(WEBHOOK_URL="https://$host/api/v1/webhooks/$TELEGRAM_WEBHOOK_FLOW_ID" python3 -I -c 'import json, os
print(json.dumps({"url": os.environ["WEBHOOK_URL"], "secret_token": os.environ["TELEGRAM_WEBHOOK_SECRET"],
                  "allowed_updates": ["message", "callback_query"]}))')
  telegram setWebhook "$body" | python3 -I -c 'import json, sys
r = json.load(sys.stdin)
print("setWebhook:", "ok" if r.get("ok") else "FAILED: " + str(r.get("description")))
sys.exit(0 if r.get("ok") else 1)'
fi

if [[ -n ${TELEGRAM_BOT_TOKEN:-} ]]; then
  telegram getWebhookInfo '{}' | python3 -I -c 'import json, sys, datetime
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
