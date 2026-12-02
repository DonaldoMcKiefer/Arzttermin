# Browsernaher Lasttest

Dieser Ordner enthält den reproduzierbaren Kapazitätstest für 20, 50 und 100 gleichzeitig aktive Nutzer:innen. Der Test steuert die reale Vaadin-Oberfläche mit Playwright und dem lokal installierten Google Chrome. Dadurch umfasst die Messung Anmeldung, HTTP-Session, Vaadin-Bootstrap, UIDL-Kommunikation, serverseitigen UI-Zustand und die fachlichen Datenbankabfragen.

Die Ergebnisse sind ein Benchmark der dokumentierten Testumgebung. Sie sind keine allgemeine Produktions-SLA und lassen sich nicht ohne Weiteres auf eine andere JVM-, Datenbank- oder Hosting-Größe übertragen.

## Lastprofil

Jeder virtuelle Nutzer erhält einen eigenen, isolierten Browser-Kontext und meldet sich einmal über die echte Login-Maske an. Danach werden rollenabhängige Aktionen mit einer deterministisch zufälligen Denkzeit von 5 bis 15 Sekunden ausgeführt.

| Rolle | Anteil | Typische Aktionen |
|---|---:|---|
| Patient:in | 55 % | Übersicht und Terminsuche öffnen, Ergebnisse aktualisieren |
| Praxis | 35 % | Übersicht und Praxis-Termine öffnen, Nachfrage und Terminlisten laden |
| Portalteam | 10 % | Arbeitsliste, Nachfrage-Cockpit und Session-Protokolle öffnen und aktualisieren |

Fünf Prozent der Patient:innen legen während eines Laufes genau einmal eine valide Suchanfrage an. Dieser kleine Schreibanteil bildet typische Nutzung ab, ohne den Datenbestand während des Tests unkontrolliert wachsen zu lassen. Die übrigen Aktionen sind lesend.

Die Standardstufen sind:

| Stufe | Ramp-up | Konstante Last | Einordnung |
|---:|---:|---:|---|
| 20 Nutzer:innen | 60 Sekunden | 5 Minuten | Pilot-Abnahme |
| 50 Nutzer:innen | 60 Sekunden | 5 Minuten | nächste Kapazitätsstufe |
| 100 Nutzer:innen | 60 Sekunden | 5 Minuten | Stretch-/Breakpoint-Test |

Vor der Messung erfolgt ein kurzer Warm-up. Für eine formelle Kapazitätsfreigabe sollte jede Stufe mindestens dreimal ausgeführt und der Median zusammen mit dem schlechtesten Lauf berichtet werden. Zusätzlich empfiehlt sich für die freigegebene Stufe ein 60-minütiger Soak-Test.

## Abnahmekriterien

Eine Stufe gilt nur dann als bestanden, wenn alle folgenden Kriterien erfüllt sind:

- unerwartete Fehlerquote unter 0,5 %;
- keine HTTP-5xx-, Pool-, Session- oder Vaadin-UIDL-Timeouts;
- Login und normale Navigation mit p95 höchstens 1,5 Sekunden;
- Suche, Cockpit und Schreibaktionen mit p95 höchstens 2 Sekunden und p99 höchstens 4 Sekunden;
- keine Doppelbuchungen, Deadlocks oder fachlich inkonsistenten Statuswerte;
- JVM-Heap nach Garbage Collection unter 75 % der festgelegten Obergrenze und kein monotones Wachstum;
- Garbage-Collection-Zeit unter 5 % der Laufzeit;
- App-CPU ohne anhaltende Sättigung und Datenbankverbindungen ohne dauerhafte Vollauslastung.

Der 100-Nutzer-Test darf als Stretch-Test Grenzen sichtbar machen. In diesem Fall werden die erste verletzte Bedingung und die höchste vollständig bestandene Stufe dokumentiert.

## Voraussetzungen

- Java 21 oder neuer;
- Node.js und npm;
- Google Chrome;
- PostgreSQL 16 oder kompatibel;
- ein mit dem Maven-Profil `production` gebautes Anwendungs-JAR;
- `ps`, `jstat`, `jcmd`, `pg_isready`, `psql`, `createdb` und `dropdb` im `PATH`.

Playwright lädt keinen eigenen Browser herunter. `playwright-core` verwendet den vorhandenen System-Chrome. Die Node-Abhängigkeiten werden einmalig installiert:

```bash
cd load-tests
npm ci
```

Der Produktionsbuild wird im Projektverzeichnis erzeugt:

```bash
./mvnw -Pproduction clean package -DskipTests
```

## Ausführung

Der Orchestrator startet für jede gewählte Stufe eine frische Anwendung mit festem Heap (`-Xms512m -Xmx1g`), sammelt Prozess-, JVM- und PostgreSQL-Metriken und beendet alle von ihm gestarteten Prozesse wieder:

```bash
./load-tests/run-benchmark.sh 20 50 100
```

Für einen kurzen Infrastrukturtest kann die Smoke-Stufe verwendet werden:

```bash
./load-tests/run-benchmark.sh smoke
```

Der Datenbankhost, Benutzer, Port, die Basis-URL, Laufzeiten und der Ergebnisordner sind über die im Skript beschriebenen Umgebungsvariablen konfigurierbar. Der Orchestrator akzeptiert ausschließlich die isolierten Datenbanknamen `arzttermin_loadtest_20`, `arzttermin_loadtest_50`, `arzttermin_loadtest_100` und `arzttermin_loadtest_smoke`. Bestehende Anwendungs- oder Entwicklungsdatenbanken werden nicht verwendet.

Wer nur den Browser-Lastgenerator gegen eine bereits laufende Instanz ausführen möchte, kann den Runner direkt aufrufen. Alle Optionen zeigt:

```bash
node load-tests/playwright-load-test.mjs --help
```

## Erfasste Messwerte

Der Runner schreibt Rohdaten und eine Zusammenfassung in den Ergebnisordner. Erfasst werden:

- End-to-End-Latenzen je UI-Aktion mit p50, p95, p99 und Maximum;
- Ramp-up und konstante Last getrennt;
- erfolgreiche und fehlgeschlagene Aktionen;
- HTTP-Status ab 400, insbesondere 5xx;
- Browser-, JavaScript-, Seiten- und Vaadin-Fehler;
- tatsächlich gestartete und gleichzeitig aktive virtuelle Nutzer:innen;
- JVM-CPU, RSS, Threads, Heap und Garbage Collection;
- PostgreSQL-Verbindungen, Transaktionen, Rollbacks, Deadlocks und Tabellenbestände;
- Startparameter, Softwareversionen, Git-Stand und Dirty-Worktree-Status.

Login-Latenzen entstehen naturgemäß während des Ramp-ups. Für die Kapazitätsbewertung der laufenden Bedienung sind primär die als `steady` markierten Messwerte relevant.

## Ergebnisinterpretation

Die höchste bestandene Stufe ist diejenige, für die sowohl die technischen Grenzwerte als auch die fachlichen Konsistenzprüfungen erfüllt sind. Ein niedriger HTTP-Fehleranteil allein genügt nicht: stark steigende p95-/p99-Latenzen, dauerhaft wachsender Heap oder eine gesättigte Datenbank machen eine Stufe ebenfalls nicht freigabefähig.

Beim Vergleich der Stufen müssen Ausgangsdaten, JVM-Parameter, Anwendungsversion, Chrome-Version, Rollenmix und Laufdauer identisch sein. Der Orchestrator verwendet deshalb je Stufe eine eigene, frisch migrierte Datenbank mit demselben Demo-Datenbestand.

## Grenzen des lokalen Benchmarks

Anwendung, PostgreSQL und Lastgenerator laufen bei einer lokalen Ausführung auf demselben Rechner. Chrome konkurriert dabei mit der Anwendung um CPU und Arbeitsspeicher; gleichzeitig fehlen Netzwerklatenz und Infrastrukturgrenzen einer echten Produktionsumgebung. Das Ergebnis ist daher eine Entwicklungsreferenz, keine Hosting-Zusage.

Für eine Produktionsfreigabe sind die bestandenen Stufen auf der vorgesehenen Infrastruktur mit derselben JVM-Obergrenze, realistischen Netzwerkwegen, produktionsnaher Datenmenge und externer Lastgenerierung zu wiederholen. Horizontale Skalierung muss zusätzlich mit der vorgesehenen Session- und Sticky-Session-Strategie geprüft werden.
