# Weyer – die App zum Eifelort

Alles aus [weyer-eifel.de](https://www.weyer-eifel.de) in der Hosentasche – für Einwohner:innen und Gäste.

- **Aktuelles**: die Meldungen der Internetseite, die nächsten Termine gleich obenauf
- **Termine**: der Veranstaltungskalender als Liste oder Monatsübersicht, mit Suche, nach Art gefiltert, mit Erinnerung und Übernahme in den eigenen Kalender
- **QR-Scanner**: Codes von Tafeln und Plakaten im Ort lesen – Seiten von Weyer erscheinen direkt in der App
- **Geschichtspfad**: alle Tafeln mit Lage auf der Karte, Abhaken des Besuchten
- **Karten ohne Netz**: Bänke und Rastplätze, Standkarte des Dorftrödels, eigener Standort auf Wunsch
- **Wanderwege**: die Wege rund um Weyer mit Länge und Gehzeit, eingezeichnet in der Karte
- **Sehenswertes und Geschichte**: Kakushöhle, Eifel-Blick, Kirche, Burg und Römerkanal mit Lage und Route; die Ortsgeschichte als Zeittafel
- **Anreise, Parken, Bus**: Wege nach Weyer, Parkplätze, Haltestellen in der Karte, TaxiBusPlus per Anruf
- **Vereine**: alle Vereine mit Bild, Seite und ihren Terminen
- **Abfallkalender**: die nächsten Abfuhrtermine in Weyer, auf Wunsch mit Erinnerung am Vorabend; nicht benötigte Abfallarten lassen sich ausblenden
- **Service**: Abfall, Bus, Bürgerhaus, Vereine, Firmen, Kontakt

| Aktuelles | Termine | Geschichtspfad | Karte |
|---|---|---|---|
| ![Aktuelles](docs/bilder/aktuelles.png) | ![Termine](docs/bilder/termine.png) | ![Geschichtspfad](docs/bilder/geschichtspfad.png) | ![Karte](docs/bilder/karte.png) |

Die Bilder zeigen erfundene Meldungen und Termine.

Auf Wunsch meldet die App neue Meldungen der Internetseite als Mitteilung (Android: über die Google-Dienste oder eine UnifiedPush-App wie Sunup oder ntfy; iPhone: über Apple).

Die App kommt ohne Konto, ohne Werbung und ohne Auswertung der Nutzung aus. Was einmal geladen wurde, bleibt auch ohne Netz lesbar.
Inhalte fremder Dienste (Karten, Videos, Wetter) lädt sie nie von selbst.

Für Android ab Version 12. Die APK gibt es unter [Releases](https://github.com/chstoltz/weyer-eifel/releases/latest); installiert wird sie von Hand
(Side-Loading). Danach hält sich die App selbst aktuell: Sie fragt einmal am Tag nach einer neuen Fassung und installiert sie auf Wunsch.

Die Fassung für iPhone und iPad liegt im Ordner `ios/` (gleicher Umfang); sie wird zunächst über TestFlight verteilt.

Wie die App aufgebaut ist und wie sie gebaut wird, steht in [docs/TECHNIK.md](docs/TECHNIK.md).

Lizenz: AGPL-3.0-or-later mit zusätzlicher Bedingung nach Abschnitt 7(b) (Urheberhinweis bleibt erhalten), siehe [LICENSE](LICENSE) und [NOTICE.md](NOTICE.md).

Based on Weyer-Eifel App by Christoph Stoltz, kontakt@stoltz-it.de, https://www.stoltz-it.de
