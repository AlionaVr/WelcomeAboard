#!/usr/bin/env bash
# Run docker compose for one Welcome Aboard stack with its files, project name and env files.
#   deploy/dc.sh activepieces up -d
#   deploy/dc.sh erpnext exec backend bench --site <site> migrate   (erp.localhost; on the host erp.<domain>)
#   deploy/dc.sh caddy up -d          (host only)
# Env files: .env at the repository root (secrets, never in git), then deploy/stack.env (pins, wins).
# On the host, PUBLIC_DOMAIN in .env adds each stack's compose.host.yaml and allows the caddy stack.
set -euo pipefail

# shellcheck source=lib.sh
. "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

usage() {
  echo "usage: deploy/dc.sh <activepieces|erpnext|caddy> <docker compose arguments>" >&2
  exit 2
}

(($# >= 2)) || usage
stack=$1
shift
require_env_file

case $stack in
  activepieces)
    files=("$DEPLOY_DIR/activepieces/docker-compose.yml" "$DEPLOY_DIR/activepieces/compose.override.yaml")
    ;;
  erpnext)
    ensure_frappe_docker
    files=(
      "$FRAPPE_DOCKER_DIR/compose.yaml"
      "$FRAPPE_DOCKER_DIR/overrides/compose.mariadb.yaml"
      "$FRAPPE_DOCKER_DIR/overrides/compose.redis.yaml"
      "$DEPLOY_DIR/erpnext/compose.override.yaml"
    )
    # Development mode: the host clone of the app replaces the one in the image.
    if [[ -n $(env_value ERPNEXT_APP_SRC) ]]; then
      files+=("$DEPLOY_DIR/erpnext/compose.dev.yaml")
    fi
    ;;
  caddy)
    [[ -n $PUBLIC_DOMAIN ]] || die "caddy runs only on the host: set PUBLIC_DOMAIN in $ENV_FILE"
    check_public_flow_id "$(env_value TELEGRAM_WEBHOOK_FLOW_ID)" "$(env_value WA1_FLOW_ID)"
    files=("$DEPLOY_DIR/caddy/compose.yaml")
    ;;
  *) usage ;;
esac

# Idempotent, and any subcommand (up, run, create) may need the networks.
ensure_network "$SHARED_NETWORK" --subnet "$SHARED_SUBNET"
if [[ -n $PUBLIC_DOMAIN ]]; then
  ensure_network "$PROXY_NETWORK"
  PROXY_SUBNET=$(proxy_ipam Subnet) || die "network $PROXY_NETWORK has no IPv4 subnet"
  PROXY_GATEWAY=$(proxy_ipam Gateway) || die "network $PROXY_NETWORK has no IPv4 gateway"
  export PROXY_SUBNET PROXY_GATEWAY
  if [[ $stack != caddy ]]; then
    files+=("$DEPLOY_DIR/$stack/compose.host.yaml")
  fi
fi

file_args=()
for file in "${files[@]}"; do
  file_args+=(-f "$file")
done

# A fixed project name keeps volumes (and data) the same from any checkout or worktree.
exec docker compose --project-name "$stack" --project-directory "$DEPLOY_DIR/$stack" \
  --env-file "$ENV_FILE" --env-file "$DEPLOY_DIR/stack.env" "${file_args[@]}" "$@"
