#!/usr/bin/env bash
# Apply tracker changes (status, Assign To, comment) as the owner's ERPNext user. Idempotent.
#   tracker/update.sh changes.json        (format: tracker/update_task.py)
# The user is TRACKER_OWNER from the environment or the secrets file: the owner's login, never Administrator.
set -euo pipefail

repo=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
# shellcheck source-path=SCRIPTDIR source=../deploy/lib.sh
. "$repo/deploy/lib.sh"

[[ $# -eq 1 && -f $1 ]] || die "usage: tracker/update.sh <changes.json>"
owner=${TRACKER_OWNER:-$(env_value TRACKER_OWNER)}
[[ -n $owner ]] || die "set TRACKER_OWNER in $ENV_FILE to your ERPNext login"

dc() {
  "$DEPLOY_DIR/dc.sh" erpnext "$@"
}

# Same runner as load.sh; update_task.py reuses the loader's task lookup.
work=/tmp/welcome-aboard-tracker
dc exec -T backend mkdir -p "$work"
for file in load_tracker.py update_task.py; do
  dc --progress quiet cp "$repo/tracker/$file" "backend:$work/$file"
done
dc --progress quiet cp "$1" "backend:$work/changes.json"
dc exec -T -w /home/frappe/frappe-bench/sites backend \
  ../env/bin/python "$work/update_task.py" "$ERPNEXT_SITE" "$owner" "$work/changes.json"
