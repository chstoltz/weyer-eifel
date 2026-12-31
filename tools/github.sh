#!/usr/bin/env bash
# Stand und fertige APK nach GitHub bringen: tools/github.sh [Fassung]
# Läuft auf dem Entwicklungsrechner (gh ist dort angemeldet), nachdem der Forgejo-Runner die Marke v<RELEASE> gebaut hat.
# Die Veröffentlichung bei GitHub ist bewusst keine Vorabversion: Die App fragt dort „latest“ ab, und das liefert nur reguläre.
set -euo pipefail
cd "$(dirname "$0")/.."
repo=chstoltz/weyer-eifel
version=${1:-$(head -1 RELEASE | tr -d '[:space:]')}
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
apk="$tmp/weyer-$version.apk"
curl -fsSL -o "$apk" "https://dev.nw20.de/chrsto/weyer-eifel/releases/download/v$version/weyer-$version.apk" || { echo "In Forgejo gibt es zu v$version noch keine APK."; exit 1; }
unzip -tq "$apk" >/dev/null
git push -q origin main "v$version"
gh release view "v$version" -R "$repo" >/dev/null 2>&1 || gh release create "v$version" -R "$repo" --verify-tag --title "Weyer $version" --notes "$(git show "v$version:NEUERUNGEN.md")" --latest
gh release upload "v$version" "$apk" -R "$repo" --clobber
echo "Bei GitHub: https://github.com/$repo/releases/tag/v$version"
echo "Die App findet die Fassung nach dem nächsten Lauf von cron.php auf api.eifel.cloud; sofort: php cron.php app"
