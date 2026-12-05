#!/usr/bin/env bash
# Copy a flow exported from the Activepieces UI (flow menu > Export) into git without secrets.
#   deploy/activepieces/save-flow-export.sh <downloaded.json> activepieces/flows/<name>.json
# The Telegram piece caches its base URL, bot token included, in each Custom API Call step's form
# (propertySettings), so every export carries the token. Every value of 8+ characters from .env and
# anything shaped like a secret is replaced with <KEY>; the script refuses to write if one is left.
# After a clean write it deletes the downloaded file, which still holds the token.
set -euo pipefail

# shellcheck source=../lib.sh
. "$(dirname "${BASH_SOURCE[0]}")/../lib.sh"
require_env_file

(($# == 2)) || die "usage: deploy/activepieces/save-flow-export.sh <downloaded.json> activepieces/flows/<name>.json"
# WA_ENV_FILE may name the main checkout's .env (from a worktree), never a file of dummy values.
[[ ${ENV_FILE##*/} == .env ]] || die "$ENV_FILE is not a .env file: the export must be checked against the real secrets"

# The values come from bash sourcing the file, as lib.sh loads it, so quotes, `export` and comments
# give the same value the scripts use. Only the file's own keys and PATH are in Python's environment.
env -i PATH="$PATH" bash -c 'set -a; . "$1"; exec python3 -I - "$@"' _ "$ENV_FILE" "$1" "$2" <<'PY'
import json, os, re, sys

env_file, src, dst = sys.argv[1:4]
if os.path.realpath(src) == os.path.realpath(dst):
    sys.exit("ERROR: the downloaded file and the target are the same file")
keys = re.findall(r"^\s*(?:export\s+)?([A-Za-z_]\w*)=", open(env_file, encoding="utf-8").read(), re.M)
# Shorter values (ports, empty keys) would match ordinary text. Longest first, so a value that
# contains another one is replaced whole.
secrets = sorted({(k, os.environ[k]) for k in keys if len(os.environ.get(k, "")) >= 8},
                 key=lambda kv: -len(kv[1]))
# Secrets that may not be in .env: a bot token (also URL-encoded), an ERPNext API token, generated hex.
shapes = {
    "TELEGRAM_BOT_TOKEN": re.compile(r"\d{6,}(?::|%3[Aa])[A-Za-z0-9_-]{30,}"),
    "ERPNEXT_API_TOKEN": re.compile(r"\b[0-9a-f]{15}:[0-9a-f]{15}\b"),
    "HEX_SECRET": re.compile(r"\b[0-9a-fA-F]{32,}\b"),
}
counts = {}


def count(name, n):
    if n:
        counts[name] = counts.get(name, 0) + n


def clean(text):
    for key, value in secrets:
        count(key, text.count(value))
        text = text.replace(value, f"<{key}>")
    for name, shape in shapes.items():
        text, n = shape.subn(f"<{name}>", text)
        count(f"{name} shape", n)
    return text


def walk(node):
    if isinstance(node, dict):
        return {key: walk(value) for key, value in node.items()}
    if isinstance(node, list):
        return [walk(value) for value in node]
    return clean(node) if isinstance(node, str) else node


data = walk(json.load(open(src, encoding="utf-8-sig")))  # the UI writes a BOM
text = json.dumps(data, indent=2, ensure_ascii=False) + "\n"
left = [key for key, value in secrets if value in text] + [f"{name} shape" for name, shape in shapes.items()
                                                          if shape.search(text)]
if left:
    sys.exit(f"ERROR: still in the output: {', '.join(left)}; nothing written")
with open(dst, "w", encoding="utf-8") as out:
    out.write(text)
os.remove(src)
print(f"{dst}: replaced " + (", ".join(f"{key} x{n}" for key, n in counts.items()) or "nothing"))
print(f"deleted {src}")
PY
