# Technik

Android-App in Kotlin mit Jetpack Compose, ein Modul (`app`), Paket `de.weyer_eifel.app`, ab Android 12 (API 31). Ohne Google-Play-Dienste.

## Woher die Inhalte kommen

Die App zeigt die öffentliche Internetseite. Alles kommt über die eigene Schnittstelle (siehe unten); nur was dort fehlt, holt sie direkt:

| Inhalt | Quelle | Code |
|---|---|---|
| Aktuelles | RSS-Feed `index.php?format=feed&type=rss` | `data/Feed.kt` |
| Termine | `https://api.eifel.cloud/api.php?was=termine` (siehe unten) | `data/Events.kt` |
| Seiten | Inhalt aus `#sp-component` bzw. `articleBody`, bereinigt | `data/Page.kt` |
| Bereiche | Hauptmenü der Startseite: `https://api.eifel.cloud/api.php?was=menue` (siehe unten) | `data/Menu.kt` |
| Abfallkalender | `https://api.eifel.cloud/api.php?was=abfall` (siehe unten) | `data/Waste.kt` |
| Tafeln, Trödelstände, Führer | `https://api.eifel.cloud/api.php?was=orte` (siehe unten), sonst die mitgelieferte `orte.json` | `data/Store.kt`, `data/Guide.kt` |
| Vereine | `https://api.eifel.cloud/api.php?was=vereine` (siehe unten) | `data/Guide.kt` |
| Neue Fassung der App | `https://api.eifel.cloud/api.php?was=app` (siehe unten) | `work/Updater.kt` |

`data/Store.kt` ruft nur Adressen von weyer-eifel.de und die eigene Schnittstelle ab und legt jede Antwort auf dem Gerät ab: Die App zeigt sofort den letzten Stand
und holt danach den neuen. Ändert die Internetseite ihren Aufbau, sind `data/Feed.kt` und `data/Page.kt` anzupassen, für Termine und Menü `cron.php` (siehe unten); die Tests in
`app/src/test` bilden den Aufbau mit erfundenen Beispielen nach.

**Eigene Schnittstelle (api.eifel.cloud):** Ein kleiner eigener Dienst holt einmal am Tag (`cron.php`), was sich nicht jedes Gerät einzeln
holen soll, und reicht es als JSON weiter (`api.php`); `stand` sagt jeweils, wann geholt wurde. Neues erscheint dadurch spätestens am Folgetag.

- `was=termine`: Terminliste des Joomla Event Managers (`index.php/termine`, schema.org-Angaben), aufbereitet zu
  `{"stand": …, "termine": [{"id", "titel", "beginn", "ende", "ort", "adresse", "art", "link", "bild", "vorschau"}]}`; Zeiten sind Ortszeit
  (`2027-01-08T19:00`, ganztägig nur der Tag).
- `was=menue`: Hauptmenü `#sp-menu` der Startseite als Baum `{"stand": …, "menue": [{"titel", "url", "unter": […]}]}`.
- `was=orte`: Inhalt von `app/src/main/assets/orte.json` aus diesem Repository (Zweig `main`), dazu `stand`. Die Apps sehen höchstens einmal am
  Tag nach und zeigen den neuen Stand ab dem nächsten Start; bis dahin und ohne Netz gilt die mitgelieferte Datei. Neue Trödelstände
  brauchen so keine neue App-Fassung: Datei ändern und nach `main` bringen.
- `was=vereine`: Vereinsliste der Internetseite: `{"stand": …, "vereine": [{"titel", "link", "bild", "termine"}]}`; `termine` nennt die
  passende Art in der Terminliste oder ist leer.
- `was=app`: die neueste Veröffentlichung bei GitHub (`tag_name`, `body`, `assets`), damit nicht jedes Gerät GitHub selbst fragt
  (dort gilt eine Grenze je Internetanschluss). Nach einer Veröffentlichung auf dem Server `php cron.php app` ausführen.
- `was=seite&url=…` und `was=bild&url=…`: Zwischenspeicher für weyer-eifel.de. Der Dienst holt Seiten (stündlich), den Feed
  (alle 10 Minuten) und die Bilder (verkleinert auf höchstens 1600 Pixel, als WebP) und reicht sie weiter – schneller als die
  Internetseite selbst. `Site.cached()` bildet die Adresse; `Store.fresh()` fragt zuerst dort und holt nur, was dort (noch) fehlt, von
  der Internetseite. Was eine App anfragt und fehlt, merkt der Dienst vor und holt es im nächsten Lauf. Die Apps bereiten die Seiten
  weiter selbst auf (`data/Page.kt`); Bilder im Text lädt `Pages.cachedImages()` über den Zwischenspeicher.
- `was=abfall`: Abfall+ (Abfallkalender des Kreises) hat keine dokumentierte Schnittstelle. Der Dienst holt die Termine für Weyer:
  `{"stand": …, "termine": [{"datum": "2027-01-07", "art": "Restabfall"}]}`.

Die beiden Dateien liegen nicht in diesem Repository. Welche Abfallarten jemand ausblendet, bleibt auf dem Gerät.

Mit Zugang zur Joomla-Verwaltung lassen sich Push-Mitteilungen und eine feste Termin-Schnittstelle ergänzen.

## Seitenanzeige

Seiten erscheinen im Leser (`ui/Reader.kt`): ein WebView ohne JavaScript mit strenger Content-Security-Policy, der nur Bilder über
HTTPS lädt. Skripte, Formulare und Einbettungen werden entfernt; an Stelle fremder Einbettungen steht ein Verweis, den erst nach
Rückfrage der Browser öffnet. Verweise auf weyer-eifel.de bleiben in der App, Bilder öffnen die Bildansicht.

## QR-Codes

`ui/Scanner.kt` liest Codes mit CameraX und ZXing auf dem Gerät. `data/Site.kt` entscheidet: Seite von Weyer → Leser; Startseite
(dieser Code steht auf allen Tafeln des Geschichtspfads) → Übersicht des Geschichtspfads; fremde Adresse → Rückfrage; sonst Text.

## Karte

`app/src/main/assets/karte.json` ist ein Auszug aus OpenStreetMap, erzeugt mit `tools/karte.py` (Lagen in Metern um die Ortsmitte).
`ui/Map.kt` zeichnet ihn selbst; es werden keine Kacheln geladen. `orte.json` enthält die Tafeln des Geschichtspfads und die Stände des
Dorftrödels; beide Lagen sind aus den veröffentlichten Karten der Internetseite abgeleitet (etwa 20 m genau).

`karte.json` enthält unter `routen` auch die Wanderwege aus OpenStreetMap (Name, Länge, die Stücke im Kartenausschnitt). `orte.json`
enthält unter `fuehrer` die zusammengestellten Hinweise „Sehenswertes“, „Geschichte“, „Anreise und Parken“ und „Bus“; ein Eintrag kann
eine Lage, eine Kartenebene (`karte`), eine Seite (`link`), eine Rufnummer (`tel`) oder einen anderen Führer (`fuehrer`) nennen. Die Karte
zeigt Sehenswertes, Wanderwege und Bushaltestellen als eigene Ebenen.

Die Erinnerung an die Abfuhr (am Vorabend, 18 Uhr) entsteht auf dem Gerät aus dem abgelegten Abfallkalender: unter Android prüft
`work/WasteReminder.kt` einmal täglich, unter iOS plant `Work/Reminders.swift` die nächsten Termine vor.

    tools/karte.py        # Karte neu aus OpenStreetMap holen

## Aktualisierung

`work/Updater.kt` fragt höchstens einmal am Tag `https://api.eifel.cloud/api.php?was=app` ab (dieselben Felder wie `releases/latest` des GitHub-Repositorys, vom Dienst einmal am Tag dort abgeholt; GitHub selbst erlaubt ohne Anmeldung nur 60 Abfragen je Stunde und Anschluss), vergleicht den Versionscode, lädt die APK,
prüft Prüfsumme, Paketname und Signatur und übergibt sie dem Paketinstaller von Android. Geladen wird nur aus dem eigenen Repository.
Bei GitHub darf die Veröffentlichung deshalb keine Vorabversion sein (`tools/github.sh`). Nach einer Veröffentlichung findet die App die neue Fassung nach dem nächsten Lauf von `cron.php`, sofort mit `php cron.php app` auf dem Server.

## Mitteilungen über neue Meldungen

Versender ist die eigene Schnittstelle (api.eifel.cloud). Sie ist für mehrere Apps gebaut: Jede App hat dort einen Namen (hier `weyer`)
und Kanäle (hier `meldungen`); die Schlüssel liegen einmal auf dem Server.

- `cron.php` läuft jede Minute, liest nach Zeitplan (`../conf/config.php`) den RSS-Feed der Internetseite und verschickt je neuem
  Eintrag eine Mitteilung mit Überschrift, Textanfang und Adresse (`{"title", "body", "url"}`).
- Anmelden: `POST api.php?was=push` mit `{"app", "kanal", "art", "adresse", …}`; Abmelden mit `"an": false`. Gespeichert wird nur
  die Adresse des Geräts (mit ihren Schlüsseln).
- **Android** (`work/Push.kt`): Web Push über UnifiedPush – eingebaut über die Google-Dienste (FCM ohne Firebase-Projekt) oder über
  eine Push-App wie Sunup oder ntfy. Den öffentlichen Schlüssel des Versenders (VAPID) holt die App bei der Anmeldung
  (`GET api.php?was=push&app=weyer`); angezeigt wird nur, was für das Gerät verschlüsselt ankam, geöffnet nur Seiten von weyer-eifel.de.
- **iOS** (`Work/Push.swift`): Zustellung über Apple (APNs). Die Berechtigung `aps-environment` kommt beim Signieren aus dem Profil
  (`tools/apple.py` schaltet die Fähigkeit „Push Notifications“ der Kennung ein).

Von Hand senden (auf dem Server): `php cron.php senden weyer meldungen "Titel" "Text" [Adresse]`; Zustand: `php cron.php pruefen`.

## Bauen und veröffentlichen

Geprüft und gebaut wird bei GitHub (das Repository ist öffentlich, die Rechner kosten dafür nichts): Jeder Push auf `main` läuft durch
Tests, Lint und den Release-Bau (`.github/workflows/android.yml`) und baut die iOS-App (`ios.yml`). Signiert wird im Forgejo-Runner
(`.forgejo/workflows/ablauf.yml`, `.forgejo/ablauf.sh`), weil die Schlüssel nur dort liegen: Eine Marke `v<RELEASE>` signiert die APK mit
dem Schlüssel aus den Secrets und legt sie in Forgejo als Veröffentlichung ab (`tools/release.sh`). Danach bringt `tools/github.sh` Stand und APK nach GitHub. Die Fassung steht in `RELEASE` (`JJJJ.MM.X.Y`, X Funktionen, Y Fehlerbehebungen); daraus entsteht der Versionscode.

## iPhone und iPad (`ios/`)

Gleicher Umfang wie die Android-App, in Swift und SwiftUI. Es fehlen bewusst: Mitteilungen über Neuigkeiten und die eigene Aktualisierung
(die übernimmt der App Store bzw. TestFlight).

- `ios/WeyerKit`: alles ohne Oberfläche – Adressen, Meldungen, Termine, Menü, Seitenaufbereitung (SwiftSoup statt jsoup), Kartendaten,
  Kartenausschnitt, Erinnerungszeitpunkt. Die Tests entsprechen denen der Android-App und laufen unter Linux.
- `ios/App`: die Oberfläche. Leser: WKWebView ohne JavaScript; QR-Scanner: Kamera des Systems (AVFoundation); Karte: eigene Zeichnung aus
  denselben Dateien `karte.json` und `orte.json` wie unter Android; Erinnerung: Mitteilung auf dem Gerät; Kalender: Fenster des Systems,
  die App liest den Kalender nicht.
- `ios/project.yml`: daraus erzeugt XcodeGen das Xcode-Projekt (liegt nicht im Git). Kennung `de.weyer-eifel.app`.

Geprüft wird ohne eigenen Mac: GitHub lässt bei jedem Push auf `main` die Tests von WeyerKit laufen, übersetzt die App mit Xcode und
legt den unsignierten Bau an die Vorabversion `ios-unsigniert` (`.github/workflows/ios.yml`). Der Ablauf „Apple“ im Forgejo-Runner (`tools/apple.py testflight`) holt ihn, signiert mit den Secrets `APPLE_*` und lädt zu TestFlight hoch.
Die Schritte bei Apple stehen in [APPLE.md](APPLE.md).
