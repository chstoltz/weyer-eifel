# Checkliste: Weyer-App bei Apple

Was im Apple-Entwicklerkonto und in App Store Connect zu tun ist, bevor die iPhone-App (Ordner `ios/`) gebaut und verteilt werden kann.
Gebaut wird bei GitHub (kostenlos, weil das Repository öffentlich ist), signiert und hochgeladen im Forgejo-Runner (Ablauf „Apple“,
`tools/apple.py`). Reihenfolge einhalten – jeder Schritt braucht den davor.

## 1. Vorab klären

- [ ] **Wer ist Herausgeber?** Die App erscheint unter dem Namen des Entwicklerkontos. Das Konto muss zu der Person oder Organisation
      passen, die im Impressum der App steht.
- [ ] **Erlaubnis des Ortes.** Apple verlangt bei Apps, die für eine Gemeinde, einen Verein oder mit deren Wappen auftreten, auf
      Nachfrage einen Nachweis, dass man dazu berechtigt ist. Ein kurzes Schreiben des Vereinskartells Weyer (Name der App, Nutzung
      von Inhalten und Wappen erlaubt) genügt; als PDF bereithalten.
- [ ] **Datenschutzerklärung der App** als eigene Seite im Netz (Pflichtfeld). Inhalt: siehe „Über die App“ → Datenschutz.
- [ ] **Support-Adresse** im Netz (Pflichtfeld), zum Beispiel die Kontaktseite.

## 2. Apple Developer (developer.apple.com → Certificates, Identifiers & Profiles)

- [x] **Identifier anlegen:** erledigt der Forgejo-Runner (Ablauf „Apple“, Schritt `kennung`): Bundle ID `de.weyer-eifel.app`
      (Unterstriche sind bei Apple nicht erlaubt, daher der Bindestrich) samt Bereitstellungsprofil.
- [ ] **Fähigkeiten:** vorerst keine ankreuzen. „Push Notifications“ erst, wenn die Internetseite Neuigkeiten versendet.
- [ ] Das vorhandene Verteilungszertifikat (Apple Distribution) gilt für alle Apps des Kontos; ein neues ist nicht nötig.
      Das Bereitstellungsprofil erzeugt der Bau selbst über den vorhandenen App-Store-Connect-Schlüssel.

## 3. App Store Connect (appstoreconnect.apple.com → Apps)

- [ ] **Neue App:** „+“ → Neue App. Plattform iOS, Name „Weyer“ (ist er vergeben: „Weyer Eifel“), Hauptsprache Deutsch,
      Bundle-ID die aus Schritt 2, SKU `weyer-eifel`, Zugriff: voller Zugriff.
- [ ] **App-Informationen:** Kategorie „Reisen“, zweite Kategorie „Lifestyle“. Inhaltsrechte: „enthält Inhalte Dritter“ → Ja,
      mit Erlaubnis (Schreiben aus Schritt 1).
- [ ] **Altersfreigabe:** Fragebogen durchgehend „Nein/Keine“. Uneingeschränkter Internetzugriff: Nein (der Leser zeigt nur
      Seiten von weyer-eifel.de).
- [ ] **Datenschutz der App** („App-Datenschutz“): „Es werden keine Daten erfasst“. Standort und Kamera bleiben auf dem Gerät und
      zählen nicht als Erfassung. Adresse der Datenschutzerklärung eintragen.
- [ ] **Preis und Verfügbarkeit:** kostenlos; Länder nach Wunsch (mindestens Deutschland).
- [ ] **Verschlüsselung (Exportbestimmungen):** Die App nutzt nur die Verschlüsselung des Systems (HTTPS). Das ist in der App
      bereits hinterlegt (`ITSAppUsesNonExemptEncryption = NO`); Apple fragt dann nicht mehr nach.

## 4. TestFlight (erst nach dem ersten Bau)

- [ ] **Testinformationen:** Beschreibung für Tester:innen, Feedback-Adresse.
- [ ] **Interne Tester:innen** (bis 100, ohne Prüfung): unter „Benutzer und Zugriff“ anlegen, in TestFlight einer Gruppe zuordnen.
- [ ] **Externe Tester:innen** (z. B. das Vereinskartell): Gruppe anlegen; der erste Bau geht dafür durch eine kurze Prüfung.

## 5. Für die Veröffentlichung im App Store

- [ ] **Bildschirmfotos:** iPhone 6,9 Zoll (Pflicht). Entstehen aus dem ersten Bau.
- [ ] **Texte:** Untertitel (30 Zeichen), Beschreibung, Schlüsselwörter (100 Zeichen), Werbetext. Entwurf liefert das README.
- [ ] **Hinweise für die Prüfung:** kein Konto nötig; kurz nennen, was die App über die Internetseite hinaus kann (Karten ohne
      Netz, QR-Scanner, Geschichtspfad, Erinnerungen). Das beugt einer Ablehnung als „bloße Internetseite“ (Richtlinie 4.2) vor.
      Schreiben aus Schritt 1 als Anhang.
- [ ] **Kontaktdaten für die Prüfung:** Name, Telefon, E-Mail.

## Was schon erledigt ist

- Entwicklerkonto, Verteilungszertifikat und App-Store-Connect-Schlüssel liegen vor (als Secrets im Forgejo-Konto).
- Die App fragt Kamera und Standort mit verständlicher Begründung an und kommt ohne Konto, Werbung und Auswertung aus.
