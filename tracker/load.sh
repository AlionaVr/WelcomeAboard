#!/usr/bin/env bash
# Load docs/tasks.csv into the ERPNext tracker (project "Welcome Aboard"). Idempotent: a rerun changes nothing.
# Needs the erpnext stack running. After a change to the table in docs/PLAN.md section 8:
#   java tracker/PlanToCsv.java docs/PLAN.md docs/tasks.csv && tracker/load.sh
# Tasks are written as TRACKER_OWNER (environment or secrets file), like tracker/update.sh.
set -euo pipefail

repo=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
# shellcheck source-path=SCRIPTDIR source=../deploy/lib.sh
. "$repo/deploy/lib.sh"

owner=${TRACKER_OWNER:-$(env_value TRACKER_OWNER)}
[[ -n $owner ]] || die "set TRACKER_OWNER in $ENV_FILE to your ERPNext login"

dc() {
  "$DEPLOY_DIR/dc.sh" erpnext "$@"
}

# bench execute imports only installed apps, so the loader runs as a script with the bench's Python.
work=/tmp/welcome-aboard-tracker
dc exec -T backend mkdir -p "$work"
dc --progress quiet cp "$repo/tracker/load_tracker.py" "backend:$work/load_tracker.py"
dc --progress quiet cp "$repo/docs/tasks.csv" "backend:$work/tasks.csv"
dc exec -T -w /home/frappe/frappe-bench/sites backend \
  ../env/bin/python "$work/load_tracker.py" "$ERPNEXT_SITE" "$work/tasks.csv" "$owner"
