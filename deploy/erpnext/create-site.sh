#!/usr/bin/env bash
# Create the ERPNext site with erpnext and welcome_aboard, or bring an existing one in line. Idempotent.
# Needs the erpnext stack running: deploy/dc.sh erpnext up -d
#   deploy/erpnext/create-site.sh
set -euo pipefail

# shellcheck source=../lib.sh
. "$(dirname "${BASH_SOURCE[0]}")/../lib.sh"
load_secrets

site=$ERPNEXT_SITE
bench() {
  "$DEPLOY_DIR/dc.sh" erpnext exec -T backend bench "$@"
}

[[ -n ${DB_PASSWORD:-} && -n ${ERPNEXT_ADMIN_PASSWORD:-} ]] ||
  die "set DB_PASSWORD and ERPNEXT_ADMIN_PASSWORD in $ENV_FILE (see .env.example)"

# new-site exits 1 when the site exists, so check first.
if "$DEPLOY_DIR/dc.sh" erpnext exec -T backend test -d "sites/$site"; then
  echo "site $site exists"
else
  # Login scope %: the database user connects from other containers, not from localhost.
  bench new-site --mariadb-user-host-login-scope=% --db-root-password "$DB_PASSWORD" \
    --admin-password "$ERPNEXT_ADMIN_PASSWORD" --install-app erpnext --install-app welcome_aboard "$site"
fi

# No-op for an app that is already installed.
bench --site "$site" install-app erpnext welcome_aboard
# Absolute links (Telegram's "Open in ERPNext") point at the local frontend.
bench --site "$site" set-config host_name "http://localhost:${ERPNEXT_PORT:-8000}"
# A new site starts with the scheduler off; expiry and the outbox pass need it (PLAN 2.10).
bench --site "$site" enable-scheduler
# Developer mode writes DocTypes created in the UI into the bind-mounted app (PLAN 7.2 step 5).
if [[ -n ${ERPNEXT_APP_SRC:-} ]]; then
  bench --site "$site" set-config -p developer_mode 1
else
  bench --site "$site" set-config -p developer_mode 0
fi
bench use "$site"
bench --site "$site" list-apps
