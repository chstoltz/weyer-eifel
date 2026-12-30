# Hinweise zu Lizenzen

Die App „Weyer“ ist freie Software unter der GNU Affero General Public License, Version 3 oder (nach Ihrer Wahl) jeder späteren Version
(AGPL-3.0-or-later), siehe [LICENSE](LICENSE). Sie wird ohne jede Gewährleistung bereitgestellt.

Wer die App weitergibt, muss den Empfänger:innen den Quelltext dieser Fassung zugänglich machen.

## Inhalte

Texte, Bilder und Termine stammen von [weyer-eifel.de](https://www.weyer-eifel.de) und werden zur Laufzeit von dort geladen; sie gehören
nicht zu diesem Projekt und stehen nicht unter der AGPL. Das Ortswappen wird nicht verwendet.

## Mitgelieferte Daten

- `app/src/main/assets/karte.json`: Auszug aus OpenStreetMap, © OpenStreetMap-Mitwirkende, Open Database License (ODbL);
  erzeugt mit `tools/karte.py`.
- `app/src/main/assets/orte.json`: Lage der Tafeln des Geschichtspfads und der Stände des Dorftrödels, abgeleitet aus den auf
  weyer-eifel.de veröffentlichten Karten (Genauigkeit etwa 20 m, Stände ohne Namen).

## Bibliotheken

Siehe `app/src/main/assets/lizenzen.txt` (Apache License 2.0: AndroidX, Material Icons, Kotlin, OkHttp, Coil, ZXing; MIT: jsoup).
