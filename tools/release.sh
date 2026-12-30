#!/usr/bin/env bash
# Signiert die fertig gebaute App und legt sie in Forgejo als Veröffentlichung zur Marke ab. Läuft im Forgejo-Runner
# (.forgejo/ablauf.sh); der Schlüssel kommt dort aus den Secrets und liegt nie im Repository.
# Die APK wird von Hand aufs Gerät gebracht (Side-Loading); ältere Fassungen bleiben in Forgejo liegen.
set -euo pipefail
cd "$(dirname "$0")/.."
dir="${ERPEL_KEY_DIR:-$HOME/.config/erpel-droid}"
key="$dir/signatur.p12"
[ -f "$key" ] && [ -f "$dir/passwort" ] || { echo "Kein Signaturschlüssel unter $dir."; exit 1; }
version=$(head -1 RELEASE | tr -d '[:space:]')
apk=app/build/outputs/apk/release/app-release-unsigned.apk
[ -f "$apk" ] || gradle --no-daemon --console=plain --warning-mode=none -q assembleRelease

mkdir -p dist
out="dist/weyer-$version.apk"
apksigner sign --ks "$key" --ks-pass "file:$dir/passwort" --ks-key-alias erpel --min-sdk-version 31 --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true --out "$out" "$apk"
apksigner verify --min-sdk-version 31 --print-certs "$out" | grep 'SHA-256' || true
rm -f "$out.idsig"
echo "Signiert: $out ($(stat -c %s "$out") Bytes)"

[ -n "${FORGEJO_TOKEN:-}" ] && [ -n "${GITHUB_REPOSITORY:-}" ] || { echo "Nicht veröffentlicht: außerhalb des Runners."; exit 0; }
api="$GITHUB_SERVER_URL/api/v1/repos/$GITHUB_REPOSITORY"
kopf() { printf 'Authorization: token %s\n' "$FORGEJO_TOKEN"; }          # nie auf der Befehlszeile
nummer() { python3 -I -c 'import json,sys; print(json.load(sys.stdin)["id"])'; }
id=$(curl -fsS -H @<(kopf) "$api/releases/tags/v$version" 2>/dev/null | nummer || true)
if [ -z "$id" ]; then
  python3 -I -c 'import json,sys; v=sys.argv[1]; print(json.dumps({"tag_name": "v"+v, "name": "Weyer "+v, "body": open("NEUERUNGEN.md", encoding="utf-8").read(), "prerelease": v.endswith("-beta")}))' "$version" >/tmp/veroeffentlichung.json
  id=$(curl -fsS -H @<(kopf) -H 'Content-Type: application/json' -d @/tmp/veroeffentlichung.json "$api/releases" | nummer)
fi
curl -fsS -H @<(kopf) -F "attachment=@$out" "$api/releases/$id/assets?name=$(basename "$out")" >/dev/null
echo "Veröffentlicht: $GITHUB_SERVER_URL/$GITHUB_REPOSITORY/releases/tag/v$version"
