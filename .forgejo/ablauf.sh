#!/bin/bash
# Ablauf im Forgejo-Runner: ablauf.sh pruefen|veroeffentlichen (siehe .forgejo/workflows)
. /w/ERPel.Werkzeuge/runner/werkzeug.sh
cd "$(dirname "$0")/.."
case $1 in
pruefen)
  schritt "Android-SDK" android
  android_pruefen
  ;;
veroeffentlichen)
  marke_pruefen
  android_schluessel
  schritt "Signieren und veröffentlichen" tools/release.sh
  ;;
esac
