#!/usr/bin/env bash
# Host backups (PLAN 7.5): ERPNext `bench backup --with-files` and the Activepieces database, one dated set per app
# and run in WA_BACKUP_DIR (default ~/wa-backups); the 7 newest complete sets of each app are kept. Run by the
# owner's crontab (runbook "Host: backups").
#   deploy/backup.sh [all|erpnext|activepieces]
# Sets hold secrets (site_config with the encryption key, the bot token in the Activepieces database): mode 700/600,
# outside every folder a web server serves. Cron needs no Docker variables: the CLI takes the rootless context from
# ~/.docker/config.json.
set -euo pipefail
umask 077

# shellcheck source=lib.sh
. "$(dirname "${BASH_SOURCE[0]}")/lib.sh"

KEEP=7
dest=${WA_BACKUP_DIR:-$HOME/wa-backups}
dc=$DEPLOY_DIR/dc.sh
# The backup run's folder inside the backend container, frappe's own; never in the sites volume.
run_dir=/tmp/wa-backup-run
stamp=$(date -u +%Y%m%dT%H%M%SZ)

log() { echo "$(date -u +%FT%TZ) $*"; }

backup_erpnext() {
  local part=$dest/erpnext/.$stamp.partial
  mkdir -p "$part"
  "$dc" erpnext exec -T backend rm -rf "$run_dir" </dev/null
  "$dc" erpnext exec -T backend bench --site all backup --with-files --backup-path "$run_dir" </dev/null >/dev/null
  "$dc" erpnext cp "backend:$run_dir/." "$part" >/dev/null
  "$dc" erpnext exec -T backend rm -rf "$run_dir" </dev/null
  chmod -R go= "$part"
  local db
  db=$(find "$part" -maxdepth 1 -name '*-database.sql.gz' | head -n 1)
  [[ -n $db ]] || die "erpnext: no database file in the backup"
  gzip -t "$db" || die "erpnext: $db is not a valid gzip file"
  mv "$part" "$dest/erpnext/$stamp"
  log "erpnext: $stamp, $(du -sh "$dest/erpnext/$stamp" | cut -f1), $(find "$dest/erpnext/$stamp" -type f | wc -l) files"
}

backup_activepieces() {
  local part=$dest/activepieces/.$stamp.dump.partial
  mkdir -p "$dest/activepieces"
  # The variables expand inside the container, so the names stay out of the host's process list.
  # shellcheck disable=SC2016
  "$dc" activepieces exec -T postgres sh -c 'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc' </dev/null >"$part"
  "$dc" activepieces exec -T postgres pg_restore --list <"$part" >/dev/null ||
    die "activepieces: the dump does not read back"
  mv "$part" "$dest/activepieces/$stamp.dump"
  log "activepieces: $stamp.dump, $(du -h "$dest/activepieces/$stamp.dump" | cut -f1)"
}

# prune DIR: keep the KEEP newest complete sets; only dated names count, so partial runs never push a good set out.
prune() {
  local sets=("$1"/2[0-9][0-9][0-9][01][0-9][0-3][0-9]T[0-9][0-9][0-9][0-9][0-9][0-9]Z*)
  [[ -e ${sets[0]} ]] || return 0
  local n=${#sets[@]} i
  for ((i = 0; i < n - KEEP; i++)); do
    rm -rf "${sets[i]}"
    log "pruned ${sets[i]#"$dest"/}"
  done
}

what=${1:-all}
case $what in
  all) apps=(erpnext activepieces) ;;
  erpnext | activepieces) apps=("$what") ;;
  *) die "usage: deploy/backup.sh [all|erpnext|activepieces]" ;;
esac

mkdir -p "$dest"
chmod 700 "$dest"
exec 9>"$dest/.lock"
flock -n 9 || die "another backup is running"
# A run that died part-way leaves a .partial; under the lock no other run is writing one.
find "$dest" -mindepth 2 -maxdepth 2 -name '.*.partial' -exec rm -rf {} +

failed=0
for app in "${apps[@]}"; do
  # Each app in its own subshell, so one failing does not skip the other. Not as an `if` or `||` operand: bash
  # ignores errexit inside those, and a failed step would run on.
  set +e
  (
    set -e
    case $app in
      erpnext) backup_erpnext ;;
      activepieces) backup_activepieces ;;
    esac
  )
  status=$?
  set -e
  if ((status == 0)); then
    prune "$dest/$app"
  else
    log "$app: FAILED"
    failed=1
  fi
done
exit "$failed"
