# Shared paths and helpers for the deploy scripts. Sourced by them, not run directly.
# shellcheck shell=bash

DEPLOY_DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
# Secrets, never in git. WA_ENV_FILE points elsewhere (static checks use dummy values).
ENV_FILE=${WA_ENV_FILE:-$(dirname "$DEPLOY_DIR")/.env}
# Docker network that links the stacks by name (erpnext <-> activepieces).
SHARED_NETWORK=welcome-aboard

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

# env_value KEY: one value from the secrets file, without loading the rest.
env_value() {
  require_env_file
  grep -E "^$1=" "$ENV_FILE" | tail -n 1 | cut -d= -f2-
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

ensure_shared_network() {
  docker network inspect "$SHARED_NETWORK" >/dev/null 2>&1 ||
    docker network create "$SHARED_NETWORK" >/dev/null
}
