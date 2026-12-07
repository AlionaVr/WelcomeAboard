#!/usr/bin/env bash
# Host only: a throwaway proxy for the first Activepieces sign-up, which our Caddy refuses (AP5).
#   deploy/activepieces/signup-tunnel.sh up     start it and print the SSH command to run in WSL
#   deploy/activepieces/signup-tunnel.sh down   stop it right after the sign-up
# It listens on a unix socket in the owner's home, not on a port: the owner's user cannot open TCP
# connections to the host's loopback, but sshd forwards to a socket it can open (runbook, step 3).
set -euo pipefail

# shellcheck source=../lib.sh
. "$(dirname "${BASH_SOURCE[0]}")/../lib.sh"
require_env_file

name=wa-signup
dir=$HOME/.wa-signup

case ${1:-} in
  up)
    [[ -n $PUBLIC_DOMAIN ]] || die "host only: set PUBLIC_DOMAIN in $ENV_FILE"
    mkdir -p "$dir"
    chmod 700 "$dir"
    rm -f "$dir/signup.sock"
    # Rootless Docker maps the container's root to the owner's user, who then owns the socket.
    docker run --rm -d --name "$name" --network "$PROXY_NETWORK" -v "$dir:/sock" "caddy:$CADDY_TAG" sh -c \
      'printf "{\n\tadmin off\n}\nhttp:// {\n\tbind unix//sock/signup.sock\n\treverse_proxy activepieces:80\n}\n" >/tmp/Caddyfile &&
       exec caddy run --adapter caddyfile --config /tmp/Caddyfile' >/dev/null
    for _ in {1..20}; do
      [[ -S $dir/signup.sock ]] && break
      sleep 0.5
    done
    [[ -S $dir/signup.sock ]] || { docker logs "$name" 2>&1 | tail -5; die "the sign-up proxy did not start"; }
    echo "in WSL: ssh -N -L 8081:$dir/signup.sock $(id -un)@<host>, then open http://localhost:8081"
    ;;
  down)
    docker rm -f "$name" >/dev/null 2>&1 || true
    rm -rf "$dir"
    echo "sign-up proxy stopped: the app is reachable only through Caddy again"
    ;;
  *) die "usage: deploy/activepieces/signup-tunnel.sh up|down" ;;
esac
