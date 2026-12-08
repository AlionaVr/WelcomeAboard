#!/usr/bin/env bash
# Create the ERPNext site with erpnext and welcome_aboard, or bring an existing one in line. Idempotent.
# Needs the erpnext stack running: deploy/dc.sh erpnext up -d
#   deploy/erpnext/create-site.sh
set -euo pipefail

# shellcheck source=../lib.sh
. "$(dirname "${BASH_SOURCE[0]}")/../lib.sh"
load_secrets

site=$ERPNEXT_SITE
app_dir=/home/frappe/frappe-bench/apps/welcome_aboard
exec_backend() {
  "$DEPLOY_DIR/dc.sh" erpnext exec -T backend "$@"
}
bench() {
  exec_backend bench "$@"
}

[[ -n ${DB_PASSWORD:-} && -n ${ERPNEXT_ADMIN_PASSWORD:-} ]] ||
  die "set DB_PASSWORD and ERPNEXT_ADMIN_PASSWORD in $ENV_FILE (see .env.example)"

# Developer mode writes DocTypes edited in the desk into the app, so it needs the clone mounted (compose.dev.yaml).
if exec_backend grep -q " $app_dir " /proc/self/mountinfo; then dev_mode=1; else dev_mode=0; fi
[[ $dev_mode == 1 || -z ${ERPNEXT_APP_SRC:-} ]] ||
  die "ERPNEXT_APP_SRC is set but the clone is not mounted: run deploy/dc.sh erpnext up -d first"

# new-site exits 1 when the site exists, so check first.
if exec_backend test -d "sites/$site"; then
  echo "site $site exists"
else
  # bench logs its command line (logs/bench.log), so getpass reads the passwords from stdin: root, then admin twice.
  # Login scope %: the database user connects from other containers, not from localhost.
  printf '%s\n%s\n%s\n' "$DB_PASSWORD" "$ERPNEXT_ADMIN_PASSWORD" "$ERPNEXT_ADMIN_PASSWORD" |
    bench new-site --mariadb-user-host-login-scope=% --install-app erpnext --install-app welcome_aboard "$site"
fi

# No-op for an app that is already installed.
bench --site "$site" install-app erpnext welcome_aboard
# The browser URL: realtime accepts only a host equal to the site name, and absolute links use it.
if [[ -n $PUBLIC_DOMAIN ]]; then
  host_name=https://$site
else
  host_name=http://$site:${ERPNEXT_PORT:-8000}
fi
bench --site "$site" set-config host_name "$host_name"
# The websocket checks sessions with the backend directly; the browser's origin does not resolve in a container.
bench set-config -g webserver_host backend
bench set-config -g -p webserver_port 8000
# Frappe v15 get_url appends webserver_port to a host_name without a port unless this flag is set (utils/data.py,
# its only reader), so "Open in ERPNext" would point to https://<site>:8000. Behind Caddy the public URL has none.
if [[ -n $PUBLIC_DOMAIN ]]; then
  bench --site "$site" set-config -p restart_supervisor_on_update 1
fi
# A new site starts with the scheduler off; expiry and the outbox pass need it (PLAN 2.10).
bench --site "$site" enable-scheduler
bench --site "$site" set-config -p developer_mode "$dev_mode"
bench use "$site"
# The websocket reads the config only when it starts.
"$DEPLOY_DIR/dc.sh" erpnext restart websocket
bench --site "$site" list-apps
