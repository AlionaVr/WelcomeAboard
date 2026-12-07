# Runs the tracker client (tracker/src, Maven) as the owner's ERPNext user. Sourced by update.sh and load.sh.
# shellcheck shell=bash

repo=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
# shellcheck source-path=SCRIPTDIR source=../deploy/lib.sh
. "$repo/deploy/lib.sh"

# tracker_client update|load <file>: builds the jar when a source changed, then runs it.
# The token goes to Java in its environment only, never in argv or output.
tracker_client() {
  local dir=$repo/tracker jar=$repo/tracker/target/tracker.jar
  if ! command -v java >/dev/null || ! command -v mvn >/dev/null; then
    die "tracker/update.sh and load.sh need JDK 21 and Maven 3.9"
  fi
  if [[ ! -f $jar || -n $(find "$dir/pom.xml" "$dir/src/main" -newer "$jar" -print -quit) ]]; then
    mvn -q -B -f "$dir/pom.xml" -DskipTests package
  fi

  local url owner token
  url=${TRACKER_URL:-$(env_value TRACKER_URL)}
  owner=${TRACKER_OWNER:-$(env_value TRACKER_OWNER)}
  token=$(env_value TRACKER_API_TOKEN)
  [[ -n $url && -n $owner && -n $token ]] ||
    die "set TRACKER_URL, TRACKER_OWNER and TRACKER_API_TOKEN in $ENV_FILE (see .env.example)"
  TRACKER_URL=$url TRACKER_OWNER=$owner TRACKER_API_TOKEN=$token java -jar "$jar" "$@"
}
