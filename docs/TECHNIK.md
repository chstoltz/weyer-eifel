# Technik

Android-App in Kotlin mit Jetpack Compose, ein Modul (`app`), Paket `de.weyer_eifel.app`, ab Android 12 (API 31). Ohne Google-Play-Dienste.

## Woher die Inhalte kommen

Die App hat keinen eigenen Server. Sie liest die öffentliche Internetseite:

| Inhalt | Quelle | Code |
|---|---|---|
| Aktuelles | RSS-Feed `index.php?format=feed&type=rss` | `data/Feed.kt` |
| Termine | Liste des Joomla Event Managers unter `index.php/termine` (schema.org-Angaben) | `data/Events.kt` |
| Seiten | Inhalt aus `#sp-component` bzw. `articleBody`, bereinigt | `data/Page.kt` |
| Bereiche | Hauptmenü `#sp-menu` der Startseite | `data/Menu.kt` |
| Abfallkalender | `https://api.eifel.cloud/api.php?was=abfall` (siehe unten) | `data/Waste.kt` |

`data/Store.kt` ruft nur Adressen von weyer-eifel.de und den Abfallkalender ab und legt jede Antwort auf dem Gerät ab: Die App zeigt sofort den letzten Stand
und holt danach den neuen. Ändert die Internetseite ihren Aufbau, sind die vier Dateien oben anzupassen; die Tests in
`app/src/test` bilden den Aufbau mit erfundenen Beispielen nach.

**Abfallkalender:** Die einzige Quelle außerhalb von weyer-eifel.de. Abfall+ (Abfallkalender des Kreises) hat keine dokumentierte
Schnittstelle, und nicht jedes Gerät soll dort einzeln anfragen. Deshalb holt ein kleiner eigener Dienst (`cron.php`, einmal am Tag) die
Termine für Weyer und reicht sie als JSON weiter (`api.php`): `{"stand": …, "termine": [{"datum": "2027-01-07", "art": "Restabfall"}]}`.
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

    tools/karte.py        # Karte neu aus OpenStreetMap holen

## Aktualisierung

`work/Updater.kt` fragt höchstens einmal am Tag `releases/latest` des GitHub-Repositorys ab, vergleicht den Versionscode, lädt die APK,
prüft Prüfsumme, Paketname und Signatur und übergibt sie dem Paketinstaller von Android. Geladen wird nur aus dem eigenen Repository.
Bei GitHub darf die Veröffentlichung deshalb keine Vorabversion sein (`tools/github.sh`).

## Mitteilungen (vorbereitet)

`work/Push.kt` empfängt über UnifiedPush: eine Push-App wie Sunup oder ntfy oder – eingebaut – die Google-Dienste (FCM ohne
Firebase-Projekt). Eine Mitteilung ist JSON mit `title`, `body` und `url` (nur Seiten von weyer-eifel.de). Es fehlt der Versender:
Er liefert den öffentlichen VAPID-Schlüssel (`Push.VAPID`) und nimmt die Empfangsadressen entgegen (`Push.SERVER`). Bis dahin lässt
sich der Empfang mit ntfy und der „Testadresse“ unter „Über die App“ ausprobieren:

    curl -d '{"title":"Test","body":"Hallo Weyer"}' <Testadresse>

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
