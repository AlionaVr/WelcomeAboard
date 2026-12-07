#!/usr/bin/env bash
# Apply tracker changes (status, Assign To, comment) as the owner's ERPNext user, over the REST API. Idempotent.
#   tracker/update.sh changes.json        (format: tracker/src/main/java/welcomeaboard/tracker/Update.java)
# Site, user and token: TRACKER_URL, TRACKER_OWNER and TRACKER_API_TOKEN in the secrets file (.env.example).
set -euo pipefail

# shellcheck source-path=SCRIPTDIR source=lib.sh
. "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

[[ $# -eq 1 && -f $1 ]] || die "usage: tracker/update.sh <changes.json>"
tracker_client update "$1"
