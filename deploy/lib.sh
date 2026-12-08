# Shared paths and helpers for the deploy scripts. Sourced by them, not run directly.
# shellcheck shell=bash

DEPLOY_DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
# Secrets, never in git. WA_ENV_FILE points elsewhere (static checks use dummy values).
ENV_FILE=${WA_ENV_FILE:-$(dirname "$DEPLOY_DIR")/.env}
# Docker network that links the stacks by name (erpnext <-> activepieces).
SHARED_NETWORK=welcome-aboard
# Fixed: on the host the WA Integration user's Restrict IP is its prefix (172.18.); another subnet refuses every press.
SHARED_SUBNET=172.18.0.0/16
# Host only: Caddy reaches the ERPNext frontend and the Activepieces app on this network.
# A name of our own: a generic "proxy" network of another stack would bypass Caddy.
PROXY_NETWORK=welcome-aboard-proxy

# shellcheck source=stack.env
. "$DEPLOY_DIR/stack.env"
# The recipe is cloned outside the repository, once per pinned tag, and shared by all checkouts.
FRAPPE_DOCKER_DIR=${FRAPPE_DOCKER_DIR:-${XDG_CACHE_HOME:-$HOME/.cache}/welcome-aboard/frappe_docker-$FRAPPE_DOCKER_REF}

die() {
  echo "ERROR: $*" >&2
  exit 1
}

require_env_file() {
  [[ -f $ENV_FILE ]] || die "missing $ENV_FILE: copy .env.example to it and fill every key"
}

# Load every secret into the environment, for scripts that pass them to bench or curl.
load_secrets() {
  require_env_file
  set -a
  # shellcheck source=/dev/null
  . "$ENV_FILE"
  set +a
}

# env_value KEY: one value from the secrets file, without loading the rest; empty when the key is missing.
env_value() {
  require_env_file
  { grep -E "^$1=" "$ENV_FILE" || true; } | tail -n 1 | cut -d= -f2-
}

ensure_frappe_docker() {
  if [[ ! -f $FRAPPE_DOCKER_DIR/compose.yaml ]]; then
    echo "cloning frappe_docker $FRAPPE_DOCKER_REF into $FRAPPE_DOCKER_DIR" >&2
    git -c advice.detachedHead=false clone --quiet --depth 1 --branch "$FRAPPE_DOCKER_REF" \
      https://github.com/frappe/frappe_docker "$FRAPPE_DOCKER_DIR"
  fi
  # A moved tag would bring other compose files and another Containerfile.
  local head
  head=$(git -C "$FRAPPE_DOCKER_DIR" rev-parse HEAD)
  [[ $head == "$FRAPPE_DOCKER_COMMIT" ]] ||
    die "$FRAPPE_DOCKER_DIR is at $head, deploy/stack.env pins $FRAPPE_DOCKER_COMMIT"
}

# ensure_network NAME [CREATE_OPTION...]: create the network if missing; an existing one is left as is.
ensure_network() {
  docker network inspect "$1" >/dev/null 2>&1 || docker network create "${@:2}" "$1" >/dev/null ||
    die "could not create network $1 ${*:2}"
}

# proxy_ipam Subnet|Gateway: the proxy network's IPv4 value. The ERPNext frontend takes X-Forwarded-For
# only from the subnet; our Caddy only from the gateway, the source of every connection to its port.
proxy_ipam() {
  docker network inspect "$PROXY_NETWORK" --format "{{range .IPAM.Config}}{{println .$1}}{{end}}" |
    grep -m 1 -F .
}

# check_public_flow_id ID WA1_ID: Caddy makes this flow's webhook public, so it must not be WA-1 or a typo.
check_public_flow_id() {
  [[ -z $1 ]] && return 0
  [[ $1 =~ ^[0-9A-Za-z]{21}$ ]] || die "TELEGRAM_WEBHOOK_FLOW_ID must be a flow id: 21 letters and digits"
  [[ $1 != "$2" ]] || die "TELEGRAM_WEBHOOK_FLOW_ID equals WA1_FLOW_ID: WA-1 would be public"
}

# Host mode (PLAN 7.2): PUBLIC_DOMAIN in the secrets file adds the host compose files and Caddy.
# The site is then erp.<domain>: realtime accepts only a browser Host equal to the site name.
PUBLIC_DOMAIN=
if [[ -f $ENV_FILE ]]; then
  PUBLIC_DOMAIN=$(env_value PUBLIC_DOMAIN)
fi
if [[ -n $PUBLIC_DOMAIN ]]; then
  [[ $PUBLIC_DOMAIN =~ ^[a-z0-9-]+(\.[a-z0-9-]+)+$ ]] ||
    die "PUBLIC_DOMAIN must be a bare lowercase domain such as example.com, without scheme or slash"
  # Exported, because compose prefers the environment over deploy/stack.env.
  export ERPNEXT_SITE=erp.$PUBLIC_DOMAIN
fi
