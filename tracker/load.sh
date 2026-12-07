#!/usr/bin/env bash
# Load docs/tasks.csv into the ERPNext tracker (project "Welcome Aboard") over the REST API. Idempotent: a rerun
# changes nothing. After a change to the table in docs/PLAN.md section 8:
#   java tracker/PlanToCsv.java docs/PLAN.md docs/tasks.csv && tracker/load.sh
# Written as the owner's user, like tracker/update.sh (TRACKER_URL, TRACKER_OWNER, TRACKER_API_TOKEN).
set -euo pipefail

# shellcheck source-path=SCRIPTDIR source=lib.sh
. "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

[[ $# -eq 0 ]] || die "usage: tracker/load.sh"
tracker_client load "$repo/docs/tasks.csv"
