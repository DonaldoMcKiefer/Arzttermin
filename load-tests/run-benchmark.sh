#!/usr/bin/env bash
set -Eeuo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
LOAD_TEST_DIR="$PROJECT_DIR/load-tests"
SNAPSHOT_SQL="$LOAD_TEST_DIR/sql/snapshot.sql"

DB_HOST="${DB_HOST:-127.0.0.1}"
DB_PORT="${DB_PORT:-5432}"
DB_ADMIN_USER="${DB_ADMIN_USER:-$(id -un)}"
DB_ADMIN_PASSWORD="${DB_ADMIN_PASSWORD:-}"
DB_APP_USER="${DB_APP_USER:-$DB_ADMIN_USER}"
DB_APP_PASSWORD="${DB_APP_PASSWORD:-}"
APP_HOST="${APP_HOST:-127.0.0.1}"
APP_PORT="${APP_PORT:-18080}"
BASE_URL="http://$APP_HOST:$APP_PORT"
JAVA_BIN="${JAVA_BIN:-java}"
JSTAT_BIN="${JSTAT_BIN:-jstat}"
CHROME_PATH="${CHROME_PATH:-/Applications/Google Chrome.app/Contents/MacOS/Google Chrome}"
APP_JAR="${APP_JAR:-$PROJECT_DIR/target/arzttermin-0.0.1-SNAPSHOT.jar}"
RESULT_ROOT="${RESULT_ROOT:-$LOAD_TEST_DIR/results/$(date -u +%Y%m%dT%H%M%SZ)}"

RAMP_SECONDS="${RAMP_SECONDS:-60}"
HOLD_SECONDS="${HOLD_SECONDS:-300}"
WARMUP_VUS="${WARMUP_VUS:-2}"
WARMUP_RAMP_SECONDS="${WARMUP_RAMP_SECONDS:-5}"
WARMUP_HOLD_SECONDS="${WARMUP_HOLD_SECONDS:-15}"
THINK_MIN_MS="${THINK_MIN_MS:-5000}"
THINK_MAX_MS="${THINK_MAX_MS:-15000}"
ACTION_TIMEOUT_MS="${ACTION_TIMEOUT_MS:-20000}"
WRITE_PERCENT="${WRITE_PERCENT:-5}"
SEED="${SEED:-20261202}"
JVM_XMS="${JVM_XMS:-512m}"
JVM_XMX="${JVM_XMX:-1024m}"

APP_PID=""
SAMPLER_PID=""
CURRENT_STAGE=""

log() {
  printf '[%s] %s\n' "$(date -u +%H:%M:%S)" "$*"
}

fail() {
  printf 'ERROR: %s\n' "$*" >&2
  exit 1
}

validate_stage() {
  case "$1" in
    20|50|100|smoke) ;;
    *) fail "Ungültige Stufe '$1'. Erlaubt sind ausschließlich: 20, 50, 100, smoke." ;;
  esac
}

database_for_stage() {
  local stage="$1"
  validate_stage "$stage"
  printf 'arzttermin_loadtest_%s\n' "$stage"
}

vus_for_stage() {
  local stage="$1"
  if [[ "$stage" == "smoke" ]]; then
    printf '%s\n' "${SMOKE_VUS:-2}"
  else
    printf '%s\n' "$stage"
  fi
}

workers_for_vus() {
  local vus="$1"
  local workers=$(((vus + 24) / 25))
  if ((workers > 4)); then
    workers=4
  fi
  printf '%s\n' "$workers"
}

stop_processes() {
  if [[ -n "$SAMPLER_PID" ]] && kill -0 "$SAMPLER_PID" 2>/dev/null; then
    kill "$SAMPLER_PID" 2>/dev/null || true
    wait "$SAMPLER_PID" 2>/dev/null || true
  fi
  SAMPLER_PID=""

  if [[ -n "$APP_PID" ]] && kill -0 "$APP_PID" 2>/dev/null; then
    log "Stoppe Anwendung (PID $APP_PID)."
    kill -TERM "$APP_PID" 2>/dev/null || true
    local deadline=$((SECONDS + 30))
    while kill -0 "$APP_PID" 2>/dev/null && ((SECONDS < deadline)); do
      sleep 1
    done
    if kill -0 "$APP_PID" 2>/dev/null; then
      log "Anwendung reagiert nicht auf SIGTERM; sende SIGKILL."
      kill -KILL "$APP_PID" 2>/dev/null || true
    fi
    wait "$APP_PID" 2>/dev/null || true
  fi
  APP_PID=""
}

cleanup() {
  stop_processes
}
trap cleanup EXIT INT TERM

require_command() {
  command -v "$1" >/dev/null 2>&1 || fail "Benötigtes Kommando fehlt: $1"
}

check_prerequisites() {
  require_command node
  require_command npm
  require_command curl
  require_command psql
  require_command createdb
  require_command dropdb
  require_command "$JAVA_BIN"
  require_command "$JSTAT_BIN"
  [[ -r "$SNAPSHOT_SQL" ]] || fail "SQL-Snapshot fehlt: $SNAPSHOT_SQL"
  [[ -x "$CHROME_PATH" ]] || fail "Chrome wurde nicht gefunden: $CHROME_PATH"
  [[ -d "$LOAD_TEST_DIR/node_modules/playwright-core" ]] || fail \
    "Playwright fehlt. Einmalig ausführen: npm --prefix load-tests install"
}

write_environment() {
  mkdir -p "$RESULT_ROOT"
  {
    printf 'captured_at_utc=%s\n' "$(date -u +%Y-%m-%dT%H:%M:%SZ)"
    printf 'project_dir=%s\n' "$PROJECT_DIR"
    printf 'git_commit=%s\n' "$(git -C "$PROJECT_DIR" rev-parse HEAD 2>/dev/null || printf unknown)"
    printf 'git_dirty_files=%s\n' "$(git -C "$PROJECT_DIR" status --short 2>/dev/null | wc -l | tr -d ' ')"
    printf 'base_url=%s\n' "$BASE_URL"
    printf 'db_server=%s:%s\n' "$DB_HOST" "$DB_PORT"
    printf 'jvm_xms=%s\n' "$JVM_XMS"
    printf 'jvm_xmx=%s\n' "$JVM_XMX"
    printf 'ramp_seconds=%s\n' "$RAMP_SECONDS"
    printf 'hold_seconds=%s\n' "$HOLD_SECONDS"
    printf 'think_time_ms=%s-%s\n' "$THINK_MIN_MS" "$THINK_MAX_MS"
    printf 'write_percent=%s\n' "$WRITE_PERCENT"
    printf 'seed=%s\n' "$SEED"
    printf '\n[java]\n'
    "$JAVA_BIN" -version 2>&1 || true
    printf '\n[node]\n'
    node --version 2>&1 || true
    printf '\n[npm]\n'
    npm --version 2>&1 || true
    printf '\n[chrome]\n'
    "$CHROME_PATH" --version 2>&1 || true
    printf '\n[postgres-client]\n'
    psql --version 2>&1 || true
    printf '\n[operating-system]\n'
    sw_vers 2>&1 || uname -a
    printf '\n[hardware]\n'
    sysctl -n machdep.cpu.brand_string 2>/dev/null || true
    printf 'logical_cpus='
    sysctl -n hw.ncpu 2>/dev/null || true
    printf 'memory_bytes='
    sysctl -n hw.memsize 2>/dev/null || true
  } >"$RESULT_ROOT/environment.txt"
  git -C "$PROJECT_DIR" status --short >"$RESULT_ROOT/git-status.txt" 2>/dev/null || true
}

build_application() {
  if [[ "${SKIP_BUILD:-0}" == "1" ]]; then
    [[ -r "$APP_JAR" ]] || fail "Anwendungs-JAR fehlt: $APP_JAR"
    log "Überspringe Build (SKIP_BUILD=1)."
    return
  fi
  log "Erzeuge Production-Build."
  (cd "$PROJECT_DIR" && ./mvnw -Pproduction -DskipTests package)
  [[ -r "$APP_JAR" ]] || fail "Production-Build hat kein JAR erzeugt: $APP_JAR"
}

recreate_database() {
  local database="$1"
  case "$database" in
    arzttermin_loadtest_20|arzttermin_loadtest_50|arzttermin_loadtest_100|arzttermin_loadtest_smoke) ;;
    *) fail "Sicherheitsabbruch: Datenbankname ist nicht für Lasttests freigegeben: $database" ;;
  esac

  log "Erzeuge isolierte Datenbank $database neu."
  PGPASSWORD="$DB_ADMIN_PASSWORD" dropdb \
    --host "$DB_HOST" --port "$DB_PORT" --username "$DB_ADMIN_USER" \
    --if-exists --force "$database"
  PGPASSWORD="$DB_ADMIN_PASSWORD" createdb \
    --host "$DB_HOST" --port "$DB_PORT" --username "$DB_ADMIN_USER" \
    --owner "$DB_APP_USER" "$database"
}

snapshot_database() {
  local database="$1"
  local destination="$2"
  PGPASSWORD="$DB_APP_PASSWORD" psql \
    --host "$DB_HOST" --port "$DB_PORT" --username "$DB_APP_USER" \
    --dbname "$database" --set ON_ERROR_STOP=1 --file "$SNAPSHOT_SQL" \
    >"$destination" 2>&1
}

wait_for_application() {
  local deadline=$((SECONDS + 120))
  until curl --fail --silent --show-error "$BASE_URL/login" >/dev/null 2>&1; do
    if ! kill -0 "$APP_PID" 2>/dev/null; then
      return 1
    fi
    if ((SECONDS >= deadline)); then
      return 1
    fi
    sleep 1
  done
}

wait_for_demo_data() {
  local database="$1"
  local deadline=$((SECONDS + 120))
  local expected="3|15|348"
  local actual=""
  until [[ "$actual" == "$expected" ]]; do
    if ! kill -0 "$APP_PID" 2>/dev/null; then
      return 1
    fi
    if ((SECONDS >= deadline)); then
      return 1
    fi
    actual="$(PGPASSWORD="$DB_APP_PASSWORD" psql \
      --host "$DB_HOST" --port "$DB_PORT" --username "$DB_APP_USER" \
      --dbname "$database" --tuples-only --no-align \
      --command "SELECT (SELECT count(*) FROM patient_profile) || '|' || (SELECT count(*) FROM practice) || '|' || (SELECT count(*) FROM appointment_slot);" \
      2>/dev/null || true)"
    sleep 1
  done
}

sample_application() {
  local pid="$1"
  local destination="$2"
  printf 'timestamp_utc,cpu_percent,rss_kb,threads\n' >"$destination/process.csv"
  printf 'timestamp_utc jstat_gcutil\n' >"$destination/jstat-gcutil.log"
  while kill -0 "$pid" 2>/dev/null; do
    local timestamp
    timestamp="$(date -u +%Y-%m-%dT%H:%M:%SZ)"
    local process_values
    process_values="$(ps -p "$pid" -o %cpu= -o rss= -o thcount= 2>/dev/null | xargs || true)"
    if [[ -n "$process_values" ]]; then
      printf '%s,%s\n' "$timestamp" "$(printf '%s' "$process_values" | tr ' ' ',')" \
        >>"$destination/process.csv"
    fi
    printf '%s ' "$timestamp" >>"$destination/jstat-gcutil.log"
    "$JSTAT_BIN" -gcutil "$pid" 2>/dev/null | tail -n 1 >>"$destination/jstat-gcutil.log" || true
    sleep 1
  done
}

start_application() {
  local database="$1"
  local stage_dir="$2"
  local jdbc_url="jdbc:postgresql://$DB_HOST:$DB_PORT/$database"

  if curl --silent --max-time 1 "$BASE_URL/login" >/dev/null 2>&1; then
    fail "Port $APP_PORT ist bereits durch einen HTTP-Dienst belegt."
  fi

  log "Starte Anwendung auf $BASE_URL mit maximal $JVM_XMX Heap."
  DB_URL="$jdbc_url" \
  DB_USER="$DB_APP_USER" \
  DB_PASSWORD="$DB_APP_PASSWORD" \
  DEMO_DATA_ENABLED=true \
  "$JAVA_BIN" \
    "-Xms$JVM_XMS" \
    "-Xmx$JVM_XMX" \
    "-XX:StartFlightRecording=filename=$stage_dir/application.jfr,settings=profile,dumponexit=true" \
    -jar "$APP_JAR" \
    "--server.address=$APP_HOST" \
    "--server.port=$APP_PORT" \
    >"$stage_dir/application.log" 2>&1 &
  APP_PID=$!
  printf '%s\n' "$APP_PID" >"$stage_dir/application.pid"

  if ! wait_for_application; then
    tail -n 120 "$stage_dir/application.log" >&2 || true
    fail "Anwendung wurde nicht innerhalb von 120 Sekunden bereit."
  fi
  if ! wait_for_demo_data "$database"; then
    tail -n 120 "$stage_dir/application.log" >&2 || true
    fail "Synthetische Ausgangsdaten wurden nicht innerhalb von 120 Sekunden vollständig initialisiert."
  fi

  sample_application "$APP_PID" "$stage_dir" &
  SAMPLER_PID=$!
}

run_browser_load() {
  local vus="$1"
  local ramp="$2"
  local hold="$3"
  local output_dir="$4"
  local label="$5"
  local write_percent="$6"
  local workers
  workers="$(workers_for_vus "$vus")"

  mkdir -p "$output_dir"
  CHROME_PATH="$CHROME_PATH" node "$LOAD_TEST_DIR/playwright-load-test.mjs" \
    --vus "$vus" \
    --ramp-seconds "$ramp" \
    --hold-seconds "$hold" \
    --base-url "$BASE_URL" \
    --output-dir "$output_dir" \
    --label "$label" \
    --seed "$SEED" \
    --workers "$workers" \
    --think-min-ms "$THINK_MIN_MS" \
    --think-max-ms "$THINK_MAX_MS" \
    --timeout-ms "$ACTION_TIMEOUT_MS" \
    --write-percent "$write_percent"
}

run_stage() {
  local stage="$1"
  validate_stage "$stage"
  CURRENT_STAGE="$stage"
  local database
  local vus
  database="$(database_for_stage "$stage")"
  vus="$(vus_for_stage "$stage")"
  local stage_dir="$RESULT_ROOT/$stage-users"
  mkdir -p "$stage_dir"

  {
    printf 'stage=%s\n' "$stage"
    printf 'virtual_users=%s\n' "$vus"
    printf 'database=%s\n' "$database"
    printf 'started_at_utc=%s\n' "$(date -u +%Y-%m-%dT%H:%M:%SZ)"
  } >"$stage_dir/stage.properties"

  recreate_database "$database"
  start_application "$database" "$stage_dir"
  snapshot_database "$database" "$stage_dir/database-before.txt"

  log "Warm-up für Stufe $stage ($WARMUP_VUS VUs)."
  local warmup_status=0
  set +e
  run_browser_load \
    "$WARMUP_VUS" "$WARMUP_RAMP_SECONDS" "$WARMUP_HOLD_SECONDS" \
    "$stage_dir/warmup" "warmup-$stage" 0
  warmup_status=$?
  set -e
  if ((warmup_status != 0)); then
    log "WARNUNG: Warm-up für Stufe $stage meldet Exit-Code $warmup_status; Hauptlauf wird dennoch ausgeführt."
  fi

  log "Hauptlauf: $vus gleichzeitig aktive Nutzer, ${RAMP_SECONDS}s Ramp-up, ${HOLD_SECONDS}s Hold."
  local load_status=0
  set +e
  run_browser_load \
    "$vus" "$RAMP_SECONDS" "$HOLD_SECONDS" \
    "$stage_dir/load" "$stage-users" "$WRITE_PERCENT"
  load_status=$?
  set -e

  snapshot_database "$database" "$stage_dir/database-after.txt" || load_status=1
  grep -E 'ERROR|OutOfMemoryError|HikariPool.*(timeout|exhausted)|Connection is not available' \
    "$stage_dir/application.log" >"$stage_dir/application-errors.log" || true

  {
    printf 'finished_at_utc=%s\n' "$(date -u +%Y-%m-%dT%H:%M:%SZ)"
    printf 'runner_exit_code=%s\n' "$load_status"
  } >>"$stage_dir/stage.properties"

  stop_processes
  CURRENT_STAGE=""
  if ((load_status != 0)); then
    log "WARNUNG: Lasttest-Stufe $stage ist mit Exit-Code $load_status fehlgeschlagen. Artefakte: $stage_dir"
    return "$load_status"
  fi
  log "Stufe $stage abgeschlossen: $stage_dir"
}

main() {
  check_prerequisites
  mkdir -p "$RESULT_ROOT"
  write_environment
  build_application

  local stages=("$@")
  if ((${#stages[@]} == 0)); then
    stages=(20 50 100)
  fi
  local stage
  local failed_stages=()
  for stage in "${stages[@]}"; do
    if ! run_stage "$stage"; then
      failed_stages+=("$stage")
    fi
  done
  log "Alle Lasttest-Stufen abgeschlossen. Ergebnisse: $RESULT_ROOT"
  if ((${#failed_stages[@]} > 0)); then
    log "Nicht bestandene oder technisch fehlgeschlagene Stufen: ${failed_stages[*]}"
    return 1
  fi
}

main "$@"
