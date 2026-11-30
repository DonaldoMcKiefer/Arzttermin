# arzttermin.help – lokales MVP

Vaadin-Portal zur Vermittlung kurzfristig frei gewordener Arzttermine. Das MVP bildet den kompletten Weg von der einmaligen Patientensuche über die Auswahl durch eine Praxis bis zur verbindlichen Buchung und Portalgebühr ab.

> **Nur Demo:** Alle Personen, Praxen und Termine sind synthetisch. Zahlungen werden simuliert und der klar gekennzeichnete lokale Demo-Kalender hat keine Verbindung zu einer Praxissoftware.

Die lokale Radiusberechnung verwendet für den Pilotbetrieb ausschließlich synthetische Berliner Koordinaten (PLZ 10115, 10117, 10119, 10178, 10247, 10435, 10437, 10961 und 10999). Eine spätere Geocoding-Anbindung ist hinter dem Ortsdienst austauschbar.

## Voraussetzungen und Start

- Java 21
- Docker mit Docker Compose

```bash
docker compose up -d
./mvnw spring-boot:run
```

Danach ist die Anwendung unter [http://localhost:8080](http://localhost:8080) erreichbar.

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
