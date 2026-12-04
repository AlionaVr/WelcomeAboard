#!/usr/bin/env bash
# Run docker compose for one Welcome Aboard stack with its files, project name and env files.
#   deploy/dc.sh activepieces up -d
#   deploy/dc.sh activepieces logs -f app
# Env files: .env at the repository root (secrets, never in git), then deploy/stack.env (pins, wins).
# WA_ENV_FILE points at another secrets file (static checks use dummy values).
set -euo pipefail

DEPLOY_DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
ENV_FILE=${WA_ENV_FILE:-$(dirname "$DEPLOY_DIR")/.env}

usage() {
  echo "usage: deploy/dc.sh activepieces <docker compose arguments>" >&2
  exit 2
}

(($# >= 2)) || usage
stack=$1
shift
case $stack in
  activepieces) files=(docker-compose.yml compose.override.yaml) ;;
  *) usage ;;
esac

if [[ ! -f $ENV_FILE ]]; then
  echo "missing $ENV_FILE: copy .env.example to it and fill every key" >&2
  exit 1
fi

file_args=()
for file in "${files[@]}"; do
  file_args+=(-f "$DEPLOY_DIR/$stack/$file")
done

# A fixed project name keeps volumes (and data) the same from any checkout or worktree.
exec docker compose --project-name "$stack" --project-directory "$DEPLOY_DIR/$stack" \
  --env-file "$ENV_FILE" --env-file "$DEPLOY_DIR/stack.env" "${file_args[@]}" "$@"
