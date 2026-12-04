#!/usr/bin/env bash
# Run docker compose for one Welcome Aboard stack with its files, project name and env files.
#   deploy/dc.sh activepieces up -d
#   deploy/dc.sh erpnext exec backend bench --site erp.localhost migrate
# Env files: .env at the repository root (secrets, never in git), then deploy/stack.env (pins, wins).
set -euo pipefail

# shellcheck source=lib.sh
. "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

usage() {
  echo "usage: deploy/dc.sh <activepieces|erpnext> <docker compose arguments>" >&2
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
  *) usage ;;
esac

# Idempotent, and any subcommand (up, run, create) may need the network.
ensure_shared_network

file_args=()
for file in "${files[@]}"; do
  file_args+=(-f "$file")
done

# A fixed project name keeps volumes (and data) the same from any checkout or worktree.
exec docker compose --project-name "$stack" --project-directory "$DEPLOY_DIR/$stack" \
  --env-file "$ENV_FILE" --env-file "$DEPLOY_DIR/stack.env" "${file_args[@]}" "$@"
