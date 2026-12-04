#!/usr/bin/env bash
# Build our ERPNext image: Frappe plus the apps in apps.json, with the frappe_docker v15 layered
# Containerfile (docs/02-setup/02-build-setup.md at the pinned recipe tag).
#   deploy/erpnext/build-image.sh            build CUSTOM_IMAGE:CUSTOM_TAG from deploy/stack.env
#   deploy/erpnext/build-image.sh --force    rebuild an existing tag
set -euo pipefail

# shellcheck source=../lib.sh
. "$(dirname "${BASH_SOURCE[0]}")/../lib.sh"

force=0
case ${1:-} in
  '') ;;
  --force) force=1 ;;
  *) die "usage: deploy/erpnext/build-image.sh [--force]" ;;
esac

image=$CUSTOM_IMAGE:$CUSTOM_TAG
apps_json=$DEPLOY_DIR/erpnext/apps.json

if docker image inspect "$image" >/dev/null 2>&1 && ((!force)); then
  die "$image exists: bump CUSTOM_TAG in deploy/stack.env, or pass --force"
fi

# One "url ref" line per app.
apps=$(python3 -c 'import json, sys
for app in json.load(open(sys.argv[1])):
    print(app["url"], app["branch"])' "$apps_json")

erpnext_ref=$(awk '$1 ~ /\/erpnext$/ {print $2}' <<<"$apps")
[[ $erpnext_ref == "$ERPNEXT_VERSION" ]] ||
  die "apps.json names erpnext $erpnext_ref, deploy/stack.env names $ERPNEXT_VERSION"

# apps.json names branches and tags, not commits: resolve them now. The commits go into image labels
# (what is inside) and into CACHE_BUST, because BuildKit does not see the apps.json secret: without it
# a rebuild after a new app commit would silently reuse the cached old one.
labels=()
commits=
while read -r url ref; do
  # An annotated tag lists its commit as "<tag>^{}"; prefer it over the tag object.
  commit=$(git ls-remote "$url" "$ref" | awk -v r="$ref" '
    $2 == "refs/tags/" r "^{}" {peeled = $1}
    $2 == "refs/heads/" r {head = $1}
    $2 == "refs/tags/" r {tag = $1}
    END {print peeled ? peeled : (head ? head : tag)}')
  [[ -n $commit ]] || die "$url has no branch or tag $ref"
  echo "$(basename "$url") $ref = $commit"
  labels+=(--label "welcome-aboard.app.$(basename "$url")=$ref@$commit")
  commits+="$commit "
done <<<"$apps"

ensure_frappe_docker
docker build \
  --build-arg FRAPPE_PATH=https://github.com/frappe/frappe \
  --build-arg FRAPPE_BRANCH="$FRAPPE_VERSION" \
  --build-arg CACHE_BUST="$commits" \
  --secret id=apps_json,src="$apps_json" \
  --label "welcome-aboard.frappe=$FRAPPE_VERSION" \
  --label "welcome-aboard.frappe_docker=$FRAPPE_DOCKER_REF" \
  "${labels[@]}" \
  --tag "$image" \
  --file "$FRAPPE_DOCKER_DIR/images/layered/Containerfile" \
  "$FRAPPE_DOCKER_DIR"
echo "built $image"
