# arzttermin.help – lokales MVP

Vaadin-Portal zur Vermittlung kurzfristig frei gewordener Arzttermine. Das MVP bildet den kompletten Weg von der einmaligen Patientensuche über die Auswahl durch eine Praxis bis zur verbindlichen Buchung und Portalgebühr ab.

> **Pilotbetrieb:** Demo-Zugänge, Praxen, Termine und Zahlungen sind synthetisch. Selbst erstellte Patientenkonten speichern die eingegebenen Konto- und Suchdaten; der Demo-Kalender hat keine Verbindung zu einer Praxissoftware.

Die lokale Radiusberechnung verwendet für den Pilotbetrieb ausschließlich synthetische Berliner Koordinaten (PLZ 10115, 10117, 10119, 10178, 10247, 10435, 10437, 10961 und 10999). Eine spätere Geocoding-Anbindung ist hinter dem Ortsdienst austauschbar.

## Voraussetzungen und Start

- Java 21
- Docker mit Docker Compose

```bash
docker compose up -d
./mvnw spring-boot:run
```

Danach ist die Anwendung unter [http://localhost:8080](http://localhost:8080) erreichbar. Spring verwendet standardmäßig das Profil `local` mit PostgreSQL auf `127.0.0.1:5433`, der Datenbank `arzttermin` und den lokalen Docker-Zugangsdaten aus `compose.yaml`. Für eine andere lokale Datenbank lassen sich `DB_URL`, `DB_USER` und `DB_PASSWORD` überschreiben. Flyway aktualisiert das Schema beim App-Start.

## Produktionskonfiguration

Das Maven-Profil `production` baut die Vaadin-Anwendung. Das Spring-Profil `prod` lädt beim Start die Produktionskonfiguration.

```bash
./mvnw -Pproduction -DskipTests package
SPRING_PROFILES_ACTIVE=prod java -jar target/arzttermin-0.0.1-SNAPSHOT.jar
```

Vor dem Start `DB_URL` (JDBC-URL), `DB_USER`, `DB_PASSWORD`, `PRACTICE_LINK_BASE_URL` (öffentliche HTTPS-Adresse), `PRACTICE_MAIL_FROM` und `MAIL_HOST` über die Laufzeitumgebung setzen. SMTP verwendet standardmäßig Port 587, Authentifizierung und verpflichtendes STARTTLS. Zugangsdaten kommen über `MAIL_USERNAME` und `MAIL_PASSWORD`. Demodaten und Demo-Logins sind im Profil `prod` standardmäßig deaktiviert.

## Patienten-Self-Signup

Neue Patient:innen finden die Registrierung als primäre Aktion im sticky Header und Hero der Landingpage sowie direkt unter dem Loginformular. Die kanonische Route ist `/registrieren`; `/signup` funktioniert als Alias.

Bei der Registrierung werden Anzeigename, E-Mail-Adresse, PLZ, Ort und ein eigenes Passwort erfasst. Account und Patientenprofil entstehen atomar in einer Transaktion. Die E-Mail-Adresse wird normalisiert und eindeutig gespeichert, das Passwort ausschließlich als BCrypt-Hash. Neue Konten erhalten fest die Rolle `PATIENT`; die bestätigte Kenntnisnahme der verlinkten Datenschutzerklärung wird mit Zeitpunkt und Version protokolliert. Nach erfolgreicher Registrierung führt der Flow zurück zum Login und übernimmt die E-Mail-Adresse innerhalb der bestehenden Session, ohne sie in der URL zu veröffentlichen.

Für den Pilot ist das Konto sofort nutzbar. Vor einer öffentlichen Liveschaltung sollten zusätzlich E-Mail-Verifikation, Passwort-zurücksetzen, Rate Limiting und gegebenenfalls Bot-Schutz ergänzt werden.

## Praxisregistrierung und Einladungen

Für einen lokalen Durchlauf mit synthetischen Adressen:

```bash
docker compose --profile practice-signup up -d
./mvnw spring-boot:run
```

1. Unter [Praxis registrieren](http://localhost:8080/praxis/registrieren) eine Testpraxis und eine E-Mail-Adresse wie `praxisleitung@example.test` angeben. Die Bestätigungsmail liegt in [Mailpit](http://localhost:8025).
2. Als Portalteam anmelden und im Menü **Praxisfreigaben** öffnen. Im echten Betrieb bestätigt das Portalteam den Rückruf über eine unabhängig ermittelte Praxisnummer und die Berechtigung der Ansprechperson. Im lokalen Test genügen synthetische Angaben.
3. Den Aktivierungslink aus der nächsten Mail öffnen, ein Passwort setzen und mit der Praxis-E-Mail anmelden. Im Bereich **Praxis** Behandlungssprachen wählen und den ersten freien Termin manuell freigeben.
4. Unter **Praxisteam** eine weitere E-Mail-Adresse einladen. Das Teammitglied aktiviert sein eigenes Konto per Einmal-Link aus Mailpit. Beide Konten gehören zur selben Praxis. Der Praxisadmin kann Einladungen erneut senden oder zurückziehen und den Zugriff eines Teammitglieds entziehen. Unter **Passwort ändern** können angemeldete Teammitglieder ihr eigenes Passwort ändern.

Ein Praxiskonto gehört im Pilot zu genau einer Praxis. Für zusätzliche Mitarbeiterkonten jeweils eine eigene E-Mail-Adresse verwenden.

Die Mailpit-Ports sind auf den lokalen Rechner beschränkt. Für echten Mailversand das Profil `prod` verwenden. Abweichende SMTP-Einstellungen lassen sich über `MAIL_PORT`, `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS_ENABLE` und `MAIL_SMTP_STARTTLS_REQUIRED` setzen. Für echte Anträge ein Portalkonto über `PORTAL_REVIEWER_EMAIL` und `PORTAL_REVIEWER_PASSWORD_HASH` (BCrypt) konfigurieren.

## Rechtsseiten und Betreiberangaben

Die öffentlichen Routen `/impressum`, `/datenschutz` und `/barrierefreiheit` sind vor und nach der Anmeldung erreichbar. Das Impressum bezieht sich auf § 5 DDG, der seit 2024 die frühere Anbieterkennzeichnung des Telemediengesetzes ersetzt. Die Barrierefreiheitsinformation beschreibt Dienstleistung und aktuellen Prüfstand nach Anlage 3 BFSG, ohne eine noch nicht auditierte Vollkonformität zu behaupten.

Rechtlich relevante Betreiberangaben werden niemals aus synthetischen Demodaten erzeugt. Ohne echte Deployment-Konfiguration zeigen die Seiten deshalb sichtbar einen Entwurfsstatus. Vor einer öffentlichen Liveschaltung müssen mindestens folgende Variablen mit geprüften Angaben gesetzt werden:

```bash
LEGAL_OPERATOR_TYPE=NOT_CONFIGURED
LEGAL_OPERATOR_NAME=
LEGAL_STREET=
LEGAL_POSTAL_CODE=
LEGAL_CITY=
LEGAL_COUNTRY=
LEGAL_EMAIL=
LEGAL_PHONE=
LEGAL_PRIVACY_CONTACT=
LEGAL_ACCESSIBILITY_CONTACT=
LEGAL_HOSTING_PROVIDER=
LEGAL_DISPUTE_RESOLUTION_STATUS=NOT_CONFIGURED
```

`LEGAL_OPERATOR_TYPE` muss nach Prüfung auf `NATURAL_PERSON` oder `LEGAL_ENTITY` gesetzt werden. Für `LEGAL_ENTITY` sind zusätzlich `LEGAL_LEGAL_FORM` und `LEGAL_REPRESENTED_BY` erforderlich. Soweit einschlägig stehen außerdem `LEGAL_REGISTER_COURT`, `LEGAL_REGISTER_NUMBER`, `LEGAL_VAT_ID`, `LEGAL_ECONOMIC_ID` und `LEGAL_SUPERVISORY_AUTHORITY` bereit. Der Streitbeilegungsstatus muss nach tatsächlicher Prüfung auf `PARTICIPATES` oder `DOES_NOT_PARTICIPATE` gesetzt werden; bei Teilnahme ist außerdem `LEGAL_DISPUTE_RESOLUTION_BODY` erforderlich.

Die Seiten sind technische, an den aktuellen MVP angepasste Entwürfe. Insbesondere Rechtsgrundlage und Nachweisprozess für gesundheitsbezogene Suchdaten, konkrete Löschfristen, Auftragsverarbeiter, mögliche Drittlandtransfers sowie AGB und Widerrufsbelehrung müssen vor einem echten B2C-Betrieb durch den Betreiber rechtlich finalisiert werden.

## Demo-Zugänge

Das Passwort lautet für alle Konten `ronnykraemer`.

| Rolle | Benutzername | Demo-Fall |
| --- | --- | --- |
| Patientin | `patient.anna` | automatische Suche, 5 € |
| Patient | `patient.ben` | persönliche Suche, 25 € |
| Patientin | `patient.clara` | Selbstzahlersuche |
| Praxis | `praxis.haut` | Hautarztpraxis |
| Portalteam | `portal.mia` | Arbeitsliste persönlicher Suchen |

Beim ersten Start werden **15 synthetische Praxen und 348 freie Termine** angelegt. Die wöchentlichen Terminmuster verteilen sich über alle Fachrichtungen und Wochentage; der Horizont reicht von morgen bis zum 90. Tag ab heute. Ein Hautkrebs-Screening **morgen 10:30** sowie passende Suchanfragen bleiben als geführter Demo-Fall bestehen; Anna ist die älteste passende Anfrage und steht deshalb standardmäßig oben. Der Tarif ist für die Praxis nicht sichtbar und beeinflusst die Reihenfolge nicht. Ein erneuter Start am selben Tag erzeugt keine Duplikate.

## Ablauf selbst testen

### Einzelne Tage oder Zeitraum suchen

1. Als Patient:in anmelden und eine neue Terminsuche öffnen.
2. Unter **Wann können Sie?** entweder bis zu drei **bestimmte Tage** mit Uhrzeiten angeben oder **Zeitraum** wählen.
3. Für einen Zeitraum Start- und Enddatum, die gewünschten Wochentage sowie eine täglich gültige Von-/Bis-Uhrzeit festlegen.
4. Die Suche starten. Ein Termin passt nur, wenn sein Datum und Wochentag gewählt sind und er mit seiner vollständigen Dauer in das tägliche Zeitfenster fällt.

Ein Zeitraum ist inklusive Start- und Enddatum und auf maximal 90 Kalendertage begrenzt.

### Bestandstermine und Ausfälle

1. Als `praxis.haut` anmelden und die Praxisansicht öffnen.
2. Unter **Bestandstermine** einen bereits vereinbarten Termin mit einem internen Patientenkürzel anlegen.
3. Den Termin öffnen und bei Bedarf bearbeiten oder als abgesagt markieren.
4. Alternativ **Ausfall als freien Termin freigeben** wählen und Abrechnungsarten sowie Neupatientenregel festlegen.
5. Der Ausfall erscheint danach unveränderlich mit Status **Freigegeben**; der erzeugte freie Termin lässt sich direkt öffnen und über den bestehenden Vergabeprozess anbieten.

Bestandstermine und freigegebene Portal-Termine bleiben fachlich getrennt. Es werden keine medizinischen Notizen gespeichert, und die lokale Demo synchronisiert weiterhin keine echte Praxissoftware.

### Freie Termine aus einer CSV freigeben

1. Als Praxis anmelden und im Bereich **Freigegebene Termine** den **CSV-Import** öffnen.
2. Die Excel-kompatible CSV-Vorlage herunterladen, eigene freie Termine ab der zweiten Zeile eintragen und die Datei in Excel als **CSV UTF-8** speichern.
3. Standort, Arzt und Raum für diese Datei auswählen und die CSV hochladen. Die Vorschau kennzeichnet gültige Zeilen, Duplikate, Terminkonflikte und Eingabefehler.
4. **Gültige Termine freigeben** wählen. Das Portal prüft die Zeilen erneut und zeigt, welche tatsächlich freigegeben wurden.

Die Vorlage enthält `Start`, `Dauer_Minuten`, `Fachrichtung`, `Terminart`, `Abrechnungsarten`, `Neupatienten` und optional `Behandlungskosten`. Startzeiten sind Berliner Ortszeit. Eine Beispielzeile mit zwei Abrechnungsarten lautet `2030-06-07 10:30;20;Dermatologie;Hautkrebs-Screening;Kassentermin|Privattermin;Ja;`. Der Import ist auf 200 Zeilen und 256 KiB pro Datei begrenzt und benötigt keine Patientendaten.

### Praxisschulung

Im Praxismenü **Schulung** öffnen (`/practice/schulung`). Die erste Lektion zeigt den CSV-Import in einem Bildschirmvideo aus der Demo-App. Dazu gibt es deutsche Untertitel, eine Kurzanleitung, eine Übungs-CSV und einen Link zum Import.

Die Übungsdatei enthält vier synthetische Zeilen. Bei freien Ressourcen sind zwei Termine gültig, eine Zeile ist ein Duplikat und eine hat eine ungültige Dauer. Falls die Beispieldaten inzwischen in der Vergangenheit liegen, ersetzen Sie das Datum in allen Zeilen durch dasselbe künftige Datum. Im laufenden Praxisbetrieb die Übung nach der Vorschau beenden. Die Freigabe lässt sich mit einem Konto in der lokalen Demo durchspielen.

Lektion und Reihenfolge werden in `PracticeTrainingView` im Quellcode gepflegt. Lektionstexte (`messages*.properties`), Video (`video.mp4`), Vorschaubild (`poster.jpg`), Untertitel (`untertitel-de.vtt`) und Übungsdatei (`uebung.csv`) liegen unter `src/main/resources/training/csv-import/`. Für Aktualisierungen die Dateien in der IDE ersetzen und die App neu bauen. Beim Austausch des Videos auch die Zeitmarken der Untertitel prüfen.

### Angebot und Buchung

1. Als `praxis.haut` anmelden und die Praxisansicht öffnen.
2. Den Termin morgen 10:30 auswählen. Anna und Ben erscheinen als passende Kassenanfragen; Claras Selbstzahleranfrage erscheint nicht.
3. Einer Person den Termin anbieten und danach abmelden.
4. Als ausgewählter Patient anmelden. Das Angebot zeigt Praxis, Zeitpunkt, Portalgebühr und Behandlungskosten getrennt.
5. Angebot annehmen. Der Termin ist danach gebucht und es existiert genau eine simulierte Gebühr von 5 € beziehungsweise 25 €.

### Ablehnung und Neuvergabe

1. Als Praxis den Termin zunächst Anna anbieten.
2. Als `patient.anna` das Angebot ablehnen.
3. Wieder als Praxis anmelden und denselben freigegebenen Termin Ben anbieten.
4. Als `patient.ben` annehmen. Erst diese Annahme erzeugt Buchung und Gebühr.

Die beiden Varianten verwenden denselben Demo-Termin und sind daher am einfachsten jeweils mit einer frischen lokalen Demo-Datenbank durchspielbar.

### Arbeitsliste des Portalteams

1. Als `portal.mia` anmelden und die Arbeitsliste öffnen.
2. Bens persönliche Suche auswählen.
3. Eine kontaktierte Praxis, Kontaktweg, Rückmeldung und Notiz erfassen.

### PVS-Schnittstelle beantragen und freischalten

1. Als Praxis anmelden und unter **PVS-Schnittstelle** `medatixx HealthHub` oder `tomedo.pro` auswählen.
2. **Freischaltung beantragen** wählen. Der Anbieter ist danach für diesen Antrag festgelegt; ein Sync ist noch nicht möglich.
3. Als `portal.mia` im Reiter **PVS-Schnittstellen** den Antrag prüfen und einmalig freischalten.
4. Nach der Freischaltung kann die Praxis oder das Portalteam einen manuellen Sync für den Zeitraum von jetzt bis drei Monate im Voraus starten.

Standardmäßig läuft die Anbindung im Modus **Simulation**. Dabei wird der komplette Freischaltungs-, Import- und Audit-Flow mit synthetischen PVS-Terminen durchlaufen, aber kein externes PVS verändert. Die normalisierten Terminsnapshots werden idempotent in die Bestandstermine der richtigen Praxis übernommen; erneute Läufe aktualisieren oder stornieren ausschließlich PVS-eigene Termine. Manuell erfasste und bereits freigegebene Termine werden nicht überschrieben. Jeder Lauf wird mit Auslöser, Zeitraum, Status sowie Import-, Update-, Skip- und Konfliktzählern in `pvs_sync_run` protokolliert; der letzte Status steht zusätzlich an der Praxisintegration.

Für den Live-Rollout werden die Schalter vor dem Onboarding der ersten Praxis gesetzt:

```bash
PVS_LIVE_ENABLED=true
PVS_MEDATIXX_HEALTHHUB_ENABLED=true
PVS_TOMEDO_PRO_ENABLED=false
PVS_REQUEST_TIMEOUT_SECONDS=30
PVS_SYNC_TIMEOUT_MINUTES=10
```

`PVS_LIVE_ENABLED` aktiviert den Live-Modus global, die beiden Anbieter-Schalter dienen als getrennte Rollout-Gates. Bereits freigeschaltete Simulationen können danach im Admin-Reiter kontrolliert auf Live umgestellt werden, ohne die ursprüngliche Freischaltung zu überschreiben. Im Live-Modus trägt das Portalteam nur die nicht-geheime externe Praxis-/Mandantenreferenz ein. Zugangsdaten, Tokens und Client-Secrets gehören ausschließlich in den Secret Store des Deployments und werden weder über die Oberfläche angenommen noch in der Datenbank gespeichert. Das Gateway muss den Request-Timeout einhalten; ein nach dem Sync-Timeout verwaister Lauf wird beim nächsten Versuch automatisch als fehlgeschlagen abgeschlossen.

Die Live-Connectoren besitzen absichtlich sichere, unkonfigurierte Fallbacks. Für den Produktivstart muss das Deployment die vertraglich freigegebene Implementierung von `MedatixxHealthHubGateway` beziehungsweise `TomedoProGateway` bereitstellen und die Anbieterdaten auf das providerneutrale Terminformat abbilden. Fehlt sie, bleibt die Freischaltung erhalten, der Sync wird jedoch kontrolliert als **fehlgeschlagen** protokolliert und es werden keine externen Daten verändert.

## Tests

```bash
./mvnw test
```

Die Integrationstests verwenden PostgreSQL per Testcontainers und benötigen deshalb ebenfalls Docker. Sie prüfen unter anderem Ablehnung und Neuvergabe, den Ausschluss reiner Selbstzahlertermine bei einer Kassensuche und parallele Annahmeversuche.

## Architektur in Kürze

- Java 21, Spring Boot, Vaadin und Spring Security
- PostgreSQL mit versioniertem Schema durch Flyway; Hibernate validiert das Schema
- rollen- und eigentümerbezogene Serviceabfragen für Patient, Praxis und Portalteam
- Kalender- und Zahlungsanbieter hinter kleinen Interfaces; lokal laufen ausschließlich Demo-Adapter
- atomare Buchungstransaktion mit pessimistischen Datenbanksperren, optimistischen Versionsfeldern und Unique Constraints

Damit bleiben Annahmen bei Doppelklicks idempotent und parallele Versuche können weder denselben Termin doppelt buchen noch eine zweite Gebühr erzeugen.
