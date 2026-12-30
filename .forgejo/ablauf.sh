#!/bin/bash
# Ablauf im Forgejo-Runner: ablauf.sh pruefen|ios|veroeffentlichen (siehe .forgejo/workflows)
. /w/ERPel.Werkzeuge/runner/werkzeug.sh
cd "$(dirname "$0")/.."
case $1 in
pruefen)
  schritt "Android-SDK" android
  android_pruefen
  ;;
ios)
  # Die App selbst lässt sich nur mit Xcode bauen (GitHub); hier laufen die Logik und die Syntax der Oberfläche
  schritt "Oberfläche (Syntax)" bash -c 'swiftc -frontend -parse $(find ios/App -name "*.swift")'
  schritt "Logik (WeyerKit)" swift test --package-path ios/WeyerKit
  ;;
veroeffentlichen)
  marke_pruefen
  android_schluessel
  schritt "Signieren und veröffentlichen" tools/release.sh
  ;;
esac
