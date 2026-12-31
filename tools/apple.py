#!/usr/bin/env python3
"""Bringt die iPhone-App zu Apple. Läuft nur im Forgejo-Runner (.forgejo/workflows/apple.yml), dort liegen die Zugänge als Secrets.

    tools/apple.py kennung      Kennung de.weyer-eifel.app und App-Store-Profil anlegen, falls sie fehlen
    tools/apple.py testflight   unsignierten Bau von GitHub holen, signieren, zu Apple hochladen, interne Testgruppe anlegen

Beliebig oft aufrufbar; Vorhandenes bleibt. Die App selbst lässt sich nur auf appstoreconnect.apple.com anlegen (docs/APPLE.md).
Erwartet APPLE_TEAM_ID, APPLE_CONNECT_P8, APPLE_CONNECT_KEY_ID, APPLE_CONNECT_ISSUER_ID, APPLE_DIST_KEY, APPLE_DIST_CER.
Benötigt pyjwt, cryptography, requests, openssl, unzip, zip und rcodesign.
"""
import base64
import hashlib
import os
import plistlib
import shutil
import subprocess
import sys
import tempfile
import time
import zipfile
from pathlib import Path

import jwt
import requests

API = "https://api.appstoreconnect.apple.com/v1"
BUNDLE = "de.weyer-eifel.app"
NAME = "Weyer"
QUELLE = "https://github.com/chstoltz/weyer-eifel/releases/download/ios-unsigniert/Weyer-unsigniert.zip"


def geheim(name):
    value = os.environ.get(name, "").strip()
    if not value:
        sys.exit(f"Secret {name} fehlt.")
    return value


class Asc:
    def __init__(self):
        self.key_id, self.issuer, self.key = geheim("APPLE_CONNECT_KEY_ID"), geheim("APPLE_CONNECT_ISSUER_ID"), geheim("APPLE_CONNECT_P8")
        self.token, self.until = "", 0.0

    def headers(self):
        now = time.time()
        if now > self.until:
            # Ausstellzeit etwas zurück: Apple wies Marken ab, deren Uhrzeit vor der eigenen lag
            self.token = jwt.encode(
                {"iss": self.issuer, "iat": int(now) - 30, "exp": int(now) + 1000, "aud": "appstoreconnect-v1"},
                self.key, algorithm="ES256", headers={"kid": self.key_id, "typ": "JWT"})
            self.until = now + 800
        return {"Authorization": f"Bearer {self.token}", "Content-Type": "application/json"}

    def call(self, method, path, body=None, soft=False, **params):
        r = requests.request(method, API + path, headers=self.headers(), json=body, params=params or None, timeout=60)
        if r.status_code >= 400:
            try:
                text = "; ".join(f"{e.get('title')}: {e.get('detail')}" for e in r.json().get("errors", [])) or r.text
            except ValueError:
                text = r.text
            if soft:
                return {"fehler": r.status_code, "text": text}
            sys.exit(f"{method} {path} → {r.status_code}: {text}")
        return r.json() if r.content else {}


def zertifikat():
    """Verteilungszertifikat aus dem Secret als DER."""
    raw = base64.b64decode(geheim("APPLE_DIST_CER"))
    if raw.lstrip().startswith(b"-----BEGIN"):
        raw = subprocess.run(["openssl", "x509", "-outform", "DER"], input=raw, capture_output=True, check=True).stdout
    return raw


def app_id(asc):
    apps = asc.call("GET", "/apps", **{"filter[bundleId]": BUNDLE})["data"]
    apps = [a for a in apps if a["attributes"].get("bundleId") == BUNDLE]     # Apple filtert auch nach Teiltreffern
    return apps[0]["id"] if apps else None


def profil(asc):
    """Kennung und App-Store-Profil anlegen, falls nötig; liefert das Profil (signierte Datei)."""
    found = [b for b in asc.call("GET", "/bundleIds", **{"filter[identifier]": BUNDLE})["data"] if b["attributes"]["identifier"] == BUNDLE]
    if found:
        bundle = found[0]["id"]
        print(f"Kennung {BUNDLE} gibt es schon.")
    else:
        bundle = asc.call("POST", "/bundleIds", {"data": {"type": "bundleIds", "attributes": {
            "identifier": BUNDLE, "name": NAME, "platform": "IOS"}}})["data"]["id"]
        print(f"Kennung {BUNDLE} angelegt.")

    # Mitteilungen (Push): Die Kennung braucht die Fähigkeit, sonst trägt das Profil die Berechtigung aps-environment nicht
    have = {c["attributes"]["capabilityType"] for c in asc.call("GET", f"/bundleIds/{bundle}/bundleIdCapabilities")["data"]}
    if "PUSH_NOTIFICATIONS" not in have:
        asc.call("POST", "/bundleIdCapabilities", {"data": {"type": "bundleIdCapabilities",
            "attributes": {"capabilityType": "PUSH_NOTIFICATIONS", "settings": []},
            "relationships": {"bundleId": {"data": {"type": "bundleIds", "id": bundle}}}}})
        print("Fähigkeit „Push Notifications“ eingeschaltet.")

    want = hashlib.sha1(zertifikat()).hexdigest()
    cert = None
    for c in asc.call("GET", "/certificates", limit=200)["data"]:
        content = c["attributes"].get("certificateContent")
        if content and hashlib.sha1(base64.b64decode(content)).hexdigest() == want:
            cert = c["id"]
    if cert is None:
        sys.exit("Das Verteilungszertifikat ist bei Apple nicht (mehr) bekannt.")

    for p in asc.call("GET", f"/bundleIds/{bundle}/profiles", limit=50)["data"]:
        a = p["attributes"]
        if a["profileType"] == "IOS_APP_STORE" and a["profileState"] == "ACTIVE":
            certs = {c["id"] for c in asc.call("GET", f"/profiles/{p['id']}/certificates")["data"]}
            content = base64.b64decode(a["profileContent"])
            if cert in certs and "aps-environment" in rechte_im_profil(content):
                print(f"Profil „{a['name']}“ gibt es schon.")
                return content
    content = asc.call("POST", "/profiles", {"data": {"type": "profiles",
        "attributes": {"name": f"{NAME} App Store {time.strftime('%Y%m%d%H%M')}", "profileType": "IOS_APP_STORE"},
        "relationships": {"bundleId": {"data": {"type": "bundleIds", "id": bundle}},
                          "certificates": {"data": [{"type": "certificates", "id": cert}]}}}})["data"]["attributes"]["profileContent"]
    print("Profil angelegt.")
    return base64.b64decode(content)


def rechte_im_profil(provision: bytes):
    return plistlib.loads(provision[provision.index(b"<?xml"):provision.index(b"</plist>") + 8])["Entitlements"]


def signieren(work: Path, provision: bytes):
    """Unsignierten Bau holen, signieren, als IPA packen."""
    team = geheim("APPLE_TEAM_ID")
    r = requests.get(QUELLE, timeout=300)
    if r.status_code != 200:
        sys.exit(f"Kein unsignierter Bau bei GitHub ({r.status_code}) – zuerst dort bauen: gh workflow run ios.yml")
    (work / "app.zip").write_bytes(r.content)
    with zipfile.ZipFile(work / "app.zip") as z:      # nur Inhalte unterhalb von Weyer.app annehmen
        bad = [n for n in z.namelist() if not n.startswith(f"{NAME}.app/") or ".." in n.split("/")]
        if bad:
            sys.exit(f"Unerwarteter Inhalt im Archiv: {bad[0]}")
    payload = work / "Payload"
    payload.mkdir()
    subprocess.run(["unzip", "-q", str(work / "app.zip"), "-d", str(payload)], check=True)   # unzip erhält die Ausführrechte
    app = payload / f"{NAME}.app"
    info = plistlib.loads((app / "Info.plist").read_bytes())
    if info.get("CFBundleIdentifier") != BUNDLE:
        sys.exit(f"Der Bau gehört zu {info.get('CFBundleIdentifier')}, erwartet {BUNDLE}")
    short, build = info["CFBundleShortVersionString"], info["CFBundleVersion"]
    print(f"Bau {short} ({build}), in der App angezeigt als {info.get('WeyerVersion')}")

    # Berechtigungen müssen zum Profil passen: Apple lehnt Programme ohne sie ab (Fehler 90166)
    erlaubt = rechte_im_profil(provision)
    if "aps-environment" not in erlaubt:
        sys.exit("Das Profil erlaubt keine Mitteilungen (aps-environment fehlt).")
    if erlaubt.get("application-identifier") != f"{team}.{BUNDLE}":
        sys.exit("Das Profil gehört nicht zu dieser App.")
    rechte = {k: erlaubt[k] for k in ("application-identifier", "com.apple.developer.team-identifier", "get-task-allow", "beta-reports-active", "aps-environment") if k in erlaubt}
    (work / "rechte.plist").write_bytes(plistlib.dumps(rechte))
    (app / "embedded.mobileprovision").write_bytes(provision)

    # Schlüssel nur für die Dauer des Signierens ablegen
    key = geheim("APPLE_DIST_KEY").encode()
    form = "PEM"
    if b"BEGIN" not in key:
        key = base64.b64decode(key)
        form = "PEM" if b"BEGIN" in key else "DER"
    pem = work / "signatur.pem"
    old = os.umask(0o077)
    try:
        cert = subprocess.run(["openssl", "x509", "-inform", "DER"], input=zertifikat(), capture_output=True, check=True).stdout
        pk = subprocess.run(["openssl", "pkcs8", "-topk8", "-nocrypt", "-inform", form], input=key, capture_output=True)
        if pk.returncode != 0:
            sys.exit("APPLE_DIST_KEY ist kein lesbarer Schlüssel.")
        pem.write_bytes(cert + pk.stdout)
        subprocess.run(["rcodesign", "sign", "--pem-file", str(pem), "--team-name", team,
                        "-e", f"{NAME}:{work / 'rechte.plist'}", str(app)], check=True)
    finally:
        pem.unlink(missing_ok=True)
        os.umask(old)
    shown = subprocess.run(["rcodesign", "print-signature-info", str(app / NAME)], capture_output=True, text=True).stdout
    if f"<string>{team}.{BUNDLE}</string>" not in shown or "aps-environment" not in shown:
        sys.exit("Berechtigungen fehlen in der Signatur.")
    ipa = work / f"Weyer-{short}-{build}.ipa"
    subprocess.run(["zip", "-qryX", str(ipa), "Payload"], cwd=work, check=True)
    print("Signiert und gepackt.")
    return ipa, short, build


def hochladen(asc, app, ipa: Path, short, build):
    data = ipa.read_bytes()
    print(f"{ipa.name}: {len(data) / 1e6:.1f} MB")
    upload = asc.call("POST", "/buildUploads", {"data": {
        "type": "buildUploads",
        "attributes": {"cfBundleShortVersionString": short, "cfBundleVersion": build, "platform": "IOS"},
        "relationships": {"app": {"data": {"type": "apps", "id": app}}},
    }})["data"]["id"]
    file = asc.call("POST", "/buildUploadFiles", {"data": {
        "type": "buildUploadFiles",
        "attributes": {"assetType": "ASSET", "fileName": ipa.name, "fileSize": len(data), "uti": "com.apple.ipa"},
        "relationships": {"buildUpload": {"data": {"type": "buildUploads", "id": upload}}},
    }})["data"]
    operations = file["attributes"].get("uploadOperations") or []
    for n, op in enumerate(operations, 1):
        part = data[op["offset"]:op["offset"] + op["length"]]
        head = {h["name"]: h["value"] for h in op.get("requestHeaders") or []}
        r = requests.request(op["method"], op["url"], headers=head, data=part, timeout=300)
        if r.status_code >= 300:
            sys.exit(f"Teil {n}/{len(operations)} abgelehnt: {r.status_code} {r.text[:300]}")
        print(f"  Teil {n}/{len(operations)} hochgeladen")
    asc.call("PATCH", f"/buildUploadFiles/{file['id']}", {"data": {
        "type": "buildUploadFiles", "id": file["id"],
        "attributes": {"uploaded": True,
                       "sourceFileChecksums": {"file": {"hash": hashlib.md5(data).hexdigest(), "algorithm": "MD5"}}},
    }})
    print("Hochgeladen, Apple prüft …")

    last, shown = None, set()
    for _ in range(160):                                # bis zu 40 Minuten
        state = asc.call("GET", f"/buildUploads/{upload}")["data"]["attributes"].get("state") or {}
        if state.get("state") != last:
            last = state.get("state")
            print(f"  Zustand: {last}")
        for kind in ("errors", "warnings", "infos"):
            for d in state.get(kind) or []:
                line = f"  {kind[:-1]}: {d.get('code', '')} {d.get('message') or d.get('description') or d}"
                if line not in shown:
                    shown.add(line)
                    print(line)
        if last in ("COMPLETE", "FAILED"):
            break
        time.sleep(15)
    if last != "COMPLETE":
        sys.exit("Apple hat den Bau nicht angenommen.")


def testgruppe(asc, app):
    """Interne Gruppe „Tester“, die jeden Bau bekommt; Inhaber:in und Verwaltende des Kontos kommen hinein. Scheitert etwas, bleibt der Bau trotzdem bei Apple."""
    groups = asc.call("GET", f"/apps/{app}/betaGroups", soft=True)
    if "fehler" in groups:
        print(f"Testgruppe nicht abfragbar: {groups['text']}")
        return
    group = next((g["id"] for g in groups["data"] if g["attributes"]["isInternalGroup"]), None)
    if group is None:
        made = asc.call("POST", "/betaGroups", {"data": {"type": "betaGroups", "attributes": {"name": "Tester", "isInternalGroup": True,
                        "hasAccessToAllBuilds": True}, "relationships": {"app": {"data": {"type": "apps", "id": app}}}}}, soft=True)
        if "fehler" in made:
            print(f"Testgruppe nicht angelegt: {made['text']}")
            return
        group = made["data"]["id"]
        print("Interne Testgruppe „Tester“ angelegt.")
    users = asc.call("GET", "/users", soft=True, limit=200)
    added = 0
    for u in users.get("data", []):
        a = u["attributes"]
        if not {"ACCOUNT_HOLDER", "ADMIN"} & set(a.get("roles") or []):
            continue
        r = asc.call("POST", "/betaTesters", {"data": {"type": "betaTesters",
                     "attributes": {"email": a["username"], "firstName": a.get("firstName"), "lastName": a.get("lastName")},
                     "relationships": {"betaGroups": {"data": [{"type": "betaGroups", "id": group}]}}}}, soft=True)
        added += "fehler" not in r or r["fehler"] == 409      # 409: ist schon dabei
    # Namen und Adressen nicht ins Protokoll
    print(f"Testgruppe: {added} Person(en) des Kontos eingetragen." if added else "Testgruppe: niemand eingetragen – in TestFlight unter „Interne Tests“ selbst hinzufügen.")


def main():
    if sys.argv[1:] not in (["kennung"], ["testflight"]):
        sys.exit(__doc__)
    asc = Asc()
    provision = profil(asc)
    app = app_id(asc)
    if sys.argv[1] == "kennung":
        print("App in App Store Connect: " + ("vorhanden." if app else "fehlt noch – auf appstoreconnect.apple.com anlegen (docs/APPLE.md, Abschnitt 3)."))
        return
    if app is None:
        sys.exit(f"In App Store Connect gibt es noch keine App mit {BUNDLE} (docs/APPLE.md, Abschnitt 3).")
    work = Path(tempfile.mkdtemp())
    try:
        ipa, short, build = signieren(work, provision)
        hochladen(asc, app, ipa, short, build)
    finally:
        shutil.rmtree(work, ignore_errors=True)
    testgruppe(asc, app)
    print("Fertig – der Bau erscheint nach Apples Verarbeitung in TestFlight.")


if __name__ == "__main__":
    main()
