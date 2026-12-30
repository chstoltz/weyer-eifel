# Hinweise zu Lizenzen

Die App „Weyer“ ist freie Software unter der GNU Affero General Public License, Version 3 oder (nach Ihrer Wahl) jeder späteren Version
(AGPL-3.0-or-later), siehe [LICENSE](LICENSE). Sie wird ohne jede Gewährleistung bereitgestellt.

Wer die App weitergibt, muss den Empfänger:innen den Quelltext dieser Fassung zugänglich machen.
Quelltext: <https://dev.nw20.de/chrsto/weyer-eifel> und <https://github.com/chstoltz/weyer-eifel>

## Zusätzliche Bedingung nach Abschnitt 7(b) der AGPL

Additional term under section 7(b) of the GNU Affero General Public License, version 3: The following author attribution must be
preserved in every copy and in every work based on this program – in the Appropriate Legal Notices that the work displays to its
users (in this app: the screen “Über die App”) and in the material accompanying it:

    Based on Weyer-Eifel App by Christoph Stoltz, kontakt@stoltz-it.de, https://www.stoltz-it.de

Auf Deutsch: Jede Kopie und jede abgeleitete Fassung muss diesen Urheberhinweis behalten – in den rechtlichen Hinweisen, die das
Programm anzeigt (hier: „Über die App“), und in den Begleitunterlagen.

## Inhalte

Texte, Bilder und Termine stammen von [weyer-eifel.de](https://www.weyer-eifel.de) und werden zur Laufzeit von dort geladen; sie gehören
nicht zu diesem Projekt und stehen nicht unter der AGPL. Das Wappen von Weyer (App-Zeichen, `ic_foreground.png`, `ic_mono.png`) gehört
dem Ort und steht ebenfalls nicht unter der AGPL.

## Mitgelieferte Daten

- `app/src/main/assets/karte.json`: Auszug aus OpenStreetMap, © OpenStreetMap-Mitwirkende, Open Database License (ODbL);
  erzeugt mit `tools/karte.py`.
- `app/src/main/assets/orte.json`: Lage der Tafeln des Geschichtspfads und der Stände des Dorftrödels, abgeleitet aus den auf
  weyer-eifel.de veröffentlichten Karten (Genauigkeit etwa 20 m, Stände ohne Namen).

## Bibliotheken

Siehe `app/src/main/assets/lizenzen.txt` (Apache License 2.0: AndroidX, Material Icons, Kotlin, OkHttp, Coil, ZXing, UnifiedPush, Firebase Cloud Messaging; MIT: jsoup).

iOS: siehe `ios/App/Resources/lizenzen.txt` (MIT: SwiftSoup).
