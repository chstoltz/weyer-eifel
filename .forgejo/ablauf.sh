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
apple)
  # Von Hand gestartet (.forgejo/workflows/apple.yml): Kennung anlegen oder den Bau von GitHub signieren und zu TestFlight bringen
  [[ ${2:-} == kennung || ${2:-} == testflight ]] || { echo "Schritt muss kennung oder testflight heißen"; exit 1; }
  schritt "Werkzeuge" pakete ca-certificates curl unzip zip openssl python3 python3-jwt python3-cryptography python3-requests
  if [[ $2 == testflight ]]; then
    schritt "rcodesign" bash -c '. /w/ERPel.Werkzeuge/runner/werkzeug.sh
      holen https://github.com/indygreg/apple-platform-rs/releases/download/apple-codesign%2F0.29.0/apple-codesign-0.29.0-x86_64-unknown-linux-musl.tar.gz \
        dbe85cedd8ee4217b64e9a0e4c2aef92ab8bcaaa41f20bde99781ff02e600002 /tmp/rcodesign.tar.gz
      tar -xzf /tmp/rcodesign.tar.gz -C /usr/local/bin --strip-components=1 --wildcards "*/rcodesign"; rcodesign --version'
  fi
  schritt "Apple: $2" python3 -I tools/apple.py "$2"
  ;;
veroeffentlichen)
  marke_pruefen
  android_schluessel
  schritt "Signieren und veröffentlichen" tools/release.sh
  ;;
esac
