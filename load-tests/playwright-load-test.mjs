#!/usr/bin/env node

import { chromium } from 'playwright-core';
import { mkdir, writeFile } from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import process from 'node:process';

const PATIENT_ACCOUNTS = ['patient.anna', 'patient.ben', 'patient.clara'];
const PRACTICE_ACCOUNTS = [
  'praxis.haut',
  'praxis.derma.friedrich',
  'praxis.derma.invaliden',
  'praxis.derma.goerlitzer',
  'praxis.ortho.spreebogen',
  'praxis.gyn.kreuzberg',
  'praxis.augen.mitte',
  'praxis.hno.prenzlauer',
  'praxis.hausarzt.friedrich',
  'praxis.hausarzt.kreuzberg',
  'praxis.ortho.prenzlauer',
  'praxis.gyn.mitte',
  'praxis.augen.kreuzberg',
  'praxis.hno.friedrich',
  'praxis.derma.prenzlauer'
];

const ROLE_DETAILS = {
  patient: {
    route: 'patient',
    navLabel: 'Meine Terminsuche',
    heading: 'Meine Terminsuche',
    accounts: PATIENT_ACCOUNTS
  },
  practice: {
    route: 'practice',
    navLabel: 'Praxis-Termine',
    heading: 'Termine verwalten und Ausfälle neu vergeben',
    accounts: PRACTICE_ACCOUNTS
  },
  staff: {
    route: 'staff',
    navLabel: 'Persönliche Suche',
    heading: 'Persönliche Suchen begleiten',
    accounts: ['portal.mia']
  }
};

const DEFAULT_CHROME_PATH = '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';
const args = parseArgs(process.argv.slice(2));
const config = buildConfig(args);
const startedAt = new Date();
const globalStartMs = Date.now();

const state = {
  aborted: false,
  activeVus: 0,
  readyVus: 0,
  failedSetupVus: 0,
  steadyStartMs: null,
  steadyEndMs: null,
  events: [],
  uidlEvents: [],
  httpErrors: [],
  requestFailures: [],
  pageErrors: [],
  vaadinErrors: [],
  concurrency: [],
  browsers: []
};

const assignments = createAssignments(config.vus, config.writePercent);

process.on('SIGINT', () => requestAbort('SIGINT'));
process.on('SIGTERM', () => requestAbort('SIGTERM'));

let progressTimer;
let concurrencyTimer;
let exitCode = 0;

try {
  console.log(`[load-test] Ziel: ${config.vus} VUs, ${config.rampSeconds}s Ramp-up, ${config.holdSeconds}s Hold`);
  console.log(`[load-test] Rollen: ${formatRoleCounts(assignments)}; Browser-Prozesse: ${config.workers}`);
  console.log(`[load-test] Basis-URL: ${config.baseUrl}`);

  state.browsers = await Promise.all(
    Array.from({ length: config.workers }, () => chromium.launch({
      executablePath: config.chromePath,
      headless: config.headless,
      args: [
        '--disable-background-timer-throttling',
        '--disable-backgrounding-occluded-windows',
        '--disable-renderer-backgrounding',
        '--disable-dev-shm-usage',
        '--no-first-run',
        '--no-default-browser-check'
      ]
    }))
  );

  progressTimer = setInterval(printProgress, 10_000);
  concurrencyTimer = setInterval(() => {
    state.concurrency.push({
      offsetMs: Date.now() - globalStartMs,
      activeVus: state.activeVus,
      readyVus: state.readyVus
    });
  }, 1_000);

  const vuRuns = assignments.map((assignment, index) => {
    const scheduledDelayMs = config.rampSeconds === 0
      ? 0
      : Math.round((index / Math.max(1, config.vus - 1)) * config.rampSeconds * 1_000);
    return createVuRun(assignment, index, scheduledDelayMs, state.browsers[index % state.browsers.length]);
  });

  const readiness = await Promise.all(vuRuns.map(run => run.ready));
  if (state.aborted) {
    state.steadyStartMs = Date.now();
    state.steadyEndMs = Date.now();
  } else {
    state.steadyStartMs = Date.now();
    state.steadyEndMs = state.steadyStartMs + config.holdSeconds * 1_000;
    console.log(`[load-test] Hold gestartet: ${state.readyVus}/${config.vus} VUs aktiv`);
  }
  if (readiness.some(ready => !ready)) {
    console.warn(`[load-test] WARNUNG: ${readiness.filter(ready => !ready).length} VUs erreichten den Hold nicht.`);
  }

  await Promise.all(vuRuns.map(run => run.done));
} catch (error) {
  exitCode = 1;
  state.pageErrors.push({
    vu: null,
    role: 'runner',
    at: new Date().toISOString(),
    message: errorMessage(error)
  });
  console.error('[load-test] Abbruch:', error);
} finally {
  clearInterval(progressTimer);
  clearInterval(concurrencyTimer);
  await Promise.allSettled(state.browsers.map(browser => browser.close()));
}

const endedAt = new Date();
const report = buildReport();
const outputFiles = await writeReports(report);
printSummary(report, outputFiles);

if (!report.acceptance.passed) {
  exitCode = Math.max(exitCode, 2);
}
process.exitCode = exitCode;

function parseArgs(argv) {
  const parsed = {};
  for (let index = 0; index < argv.length; index += 1) {
    const token = argv[index];
    if (!token.startsWith('--')) {
      throw new Error(`Unbekanntes Argument: ${token}`);
    }
    const [rawKey, inlineValue] = token.slice(2).split('=', 2);
    if (rawKey === 'headed') {
      parsed.headed = true;
      continue;
    }
    if (rawKey === 'help') {
      printHelp();
      process.exit(0);
    }
    const value = inlineValue ?? argv[++index];
    if (value === undefined || value.startsWith('--')) {
      throw new Error(`Wert für --${rawKey} fehlt.`);
    }
    parsed[rawKey] = value;
  }
  return parsed;
}

function buildConfig(parsed) {
  const vus = positiveInteger(parsed.vus ?? '20', 'vus');
  const rampSeconds = nonNegativeNumber(parsed['ramp-seconds'] ?? '60', 'ramp-seconds');
  const holdSeconds = positiveNumber(parsed['hold-seconds'] ?? '300', 'hold-seconds');
  const thinkMinMs = nonNegativeInteger(parsed['think-min-ms'] ?? '5000', 'think-min-ms');
  const thinkMaxMs = nonNegativeInteger(parsed['think-max-ms'] ?? '15000', 'think-max-ms');
  if (thinkMaxMs < thinkMinMs) {
    throw new Error('--think-max-ms muss mindestens --think-min-ms entsprechen.');
  }
  const workers = Math.min(
    vus,
    positiveInteger(parsed.workers ?? String(Math.min(4, Math.max(1, Math.ceil(vus / 25)))), 'workers')
  );
  const writePercent = boundedNumber(parsed['write-percent'] ?? '5', 'write-percent', 0, 100);
  const baseUrl = String(parsed['base-url'] ?? process.env.LOAD_TEST_BASE_URL ?? 'http://127.0.0.1:8080')
    .replace(/\/$/, '');
  // Throws early for malformed URLs, before any browsers are started.
  new URL(baseUrl);

  return {
    vus,
    rampSeconds,
    holdSeconds,
    thinkMinMs,
    thinkMaxMs,
    workers,
    writePercent,
    baseUrl,
    outputDir: path.resolve(parsed['output-dir'] ?? 'load-tests/results'),
    label: sanitizeLabel(parsed.label ?? `${vus}-users`),
    seed: nonNegativeInteger(parsed.seed ?? '20261202', 'seed'),
    timeoutMs: positiveInteger(parsed['timeout-ms'] ?? '30000', 'timeout-ms'),
    headless: !parsed.headed,
    chromePath: parsed['chrome-path'] ?? process.env.CHROME_PATH ?? DEFAULT_CHROME_PATH,
    password: process.env.LOAD_TEST_PASSWORD ?? 'ronnykraemer'
  };
}

function createAssignments(vus, writePercent) {
  const patientCount = Math.round(vus * 0.55);
  const staffCount = Math.min(vus - patientCount, Math.max(1, Math.round(vus * 0.10)));
  const practiceCount = vus - patientCount - staffCount;
  const writeCount = Math.min(patientCount, Math.ceil(vus * writePercent / 100));
  const result = [];
  let id = 1;
  for (let index = 0; index < patientCount; index += 1) {
    result.push({
      id: id++,
      role: 'patient',
      username: PATIENT_ACCOUNTS[index % PATIENT_ACCOUNTS.length],
      performsWrite: index < writeCount
    });
  }
  for (let index = 0; index < practiceCount; index += 1) {
    result.push({
      id: id++,
      role: 'practice',
      username: PRACTICE_ACCOUNTS[index % PRACTICE_ACCOUNTS.length],
      performsWrite: false
    });
  }
  for (let index = 0; index < staffCount; index += 1) {
    result.push({ id: id++, role: 'staff', username: 'portal.mia', performsWrite: false });
  }
  return result;
}

function createVuRun(assignment, zeroBasedIndex, scheduledDelayMs, browser) {
  let settleReady;
  const ready = new Promise(resolve => {
    settleReady = resolve;
  });
  let readySettled = false;
  const markReady = success => {
    if (!readySettled) {
      readySettled = true;
      state.readyVus += success ? 1 : 0;
      state.failedSetupVus += success ? 0 : 1;
      settleReady(success);
    }
  };

  const done = (async () => {
    let context;
    let page;
    let active = false;
    const random = seededRandom(config.seed + assignment.id * 10_007);
    try {
      await sleep(scheduledDelayMs);
      if (state.aborted) {
        markReady(false);
        return;
      }

      context = await browser.newContext({
        locale: 'de-DE',
        timezoneId: 'Europe/Zurich',
        viewport: { width: 1440, height: 900 },
        reducedMotion: 'reduce',
        serviceWorkers: 'block'
      });
      page = await context.newPage();
      page.setDefaultTimeout(config.timeoutMs);
      page.setDefaultNavigationTimeout(config.timeoutMs);
      attachPageTelemetry(page, assignment);

      const loggedIn = await measureAction(assignment, 'login', async () => {
        try {
          await page.goto(`${config.baseUrl}/login`, { waitUntil: 'domcontentloaded' });
          await page.getByLabel('E-Mail oder Benutzername', { exact: true }).fill(assignment.username);
          await page.getByLabel('Passwort', { exact: true }).fill(config.password);
          await Promise.all([
            page.waitForURL(url => url.pathname !== '/login', { timeout: config.timeoutMs }),
            page.getByRole('button', { name: 'Sicher anmelden', exact: true }).click()
          ]);
          await page.getByRole('heading', { name: 'Guten Tag!', exact: true, level: 1 }).waitFor();
        } catch (error) {
          throw new Error(`${errorMessage(error)}; aktuelle URL: ${page.url()}`);
        }
      });
      if (!loggedIn) {
        await mkdir(config.outputDir, { recursive: true });
        await page.screenshot({
          path: path.join(config.outputDir, `vu-${assignment.id}-login-failure.png`),
          fullPage: true
        }).catch(() => {});
        markReady(false);
        return;
      }

      state.activeVus += 1;
      active = true;
      markReady(true);

      let consecutiveErrors = 0;
      let writeDone = false;
      while (!state.aborted && (state.steadyEndMs === null || Date.now() < state.steadyEndMs)) {
        const roleResult = await performRoleCycle(page, assignment, random, writeDone);
        writeDone ||= roleResult.writeDone;
        if (roleResult.success) {
          consecutiveErrors = 0;
        } else {
          consecutiveErrors += 1;
          if (consecutiveErrors >= 3) {
            const recovered = await recoverRolePage(page, assignment);
            if (!recovered) {
              break;
            }
            consecutiveErrors = 0;
          }
        }
        await think(random);
      }
    } catch (error) {
      recordPageError(assignment, `VU abgebrochen: ${errorMessage(error)}`);
      markReady(false);
    } finally {
      markReady(false);
      if (active) {
        state.activeVus -= 1;
      }
      await context?.close().catch(() => {});
    }
  })();

  return { ready, done };
}

async function performRoleCycle(page, assignment, random, writeDone) {
  const detail = ROLE_DETAILS[assignment.role];
  let success = true;

  if (!page.url().endsWith(`/${detail.route}`)) {
    success &&= await measureAction(assignment, `navigate-${detail.route}`, () =>
      navigateViaUi(page, detail.navLabel, detail.route, detail.heading));
    await think(random);
  }

  if (assignment.role === 'patient') {
    if (assignment.performsWrite && !writeDone && phaseNow() === 'steady') {
      const wrote = await measureAction(assignment, 'patient-create-search', () => createPatientSearch(page));
      writeDone = wrote;
      success &&= wrote;
      await think(random);
    }
    success &&= await measureAction(assignment, 'patient-refresh', () =>
      clickForUidl(page, page.getByRole('button', { name: 'Aktualisieren', exact: true })));
  } else if (assignment.role === 'practice') {
    if (random() < 0.35) {
      const openButtons = page.locator('.practice-slot-grid').getByRole('button', { name: 'Öffnen', exact: true });
      if (await openButtons.count() > 0 && await openButtons.first().isVisible()) {
        success &&= await measureAction(assignment, 'practice-open-slot', () =>
          clickForUidl(page, openButtons.first()));
      }
    }
  } else {
    success &&= await measureAction(assignment, 'staff-open-sessions', async () => {
      await clickForUidl(page, page.getByRole('tab', { name: 'Session-Protokolle', exact: true }));
      await page.getByRole('heading', { name: 'Session-Protokolle', exact: true, level: 2 }).waitFor();
    });
    await think(random);
    const refresh = await firstVisible(page.getByRole('button', { name: 'Aktualisieren', exact: true }));
    if (refresh) {
      success &&= await measureAction(assignment, 'staff-refresh-sessions', () => clickForUidl(page, refresh));
      await think(random);
    }
    success &&= await measureAction(assignment, 'staff-open-searches', () =>
      clickForUidl(page, page.getByRole('tab', { name: 'Persönliche Suchen', exact: true })));
  }

  await think(random);
  success &&= await measureAction(assignment, 'navigate-overview', () =>
    navigateViaUi(page, 'Übersicht', 'overview', 'Guten Tag!'));
  await think(random);
  success &&= await measureAction(assignment, `navigate-${detail.route}`, () =>
    navigateViaUi(page, detail.navLabel, detail.route, detail.heading));
  return { success, writeDone };
}

async function createPatientSearch(page) {
  await page.getByLabel('Fachrichtung', { exact: true }).click();
  await page.getByRole('option', { name: 'Hautarzt / Dermatologie', exact: true }).click();
  await page.getByLabel('Terminart', { exact: true }).click();
  await page.getByRole('option', { name: 'Hautkrebs-Screening', exact: true }).click();
  await page.getByLabel('Kassentermin', { exact: true }).click();
  await page.waitForTimeout(150);
  await clickForUidl(
    page,
    page.getByRole('button', { name: 'Suche verbindlich starten', exact: true })
  );
  await page.getByText(
    'Ihre Suchanfrage wurde gestartet. Eine Gebühr entsteht erst bei bestätigter Buchung.',
    { exact: true }
  ).waitFor();
}

async function navigateViaUi(page, label, route, heading) {
  if (new URL(page.url()).pathname === `/${route}`) {
    await page.getByRole('heading', { name: heading, exact: true, level: 1 }).waitFor();
    return;
  }
  await Promise.all([
    page.waitForURL(url => url.pathname === `/${route}`, { timeout: config.timeoutMs }),
    page.getByRole('link', { name: label, exact: true }).click()
  ]);
  await page.getByRole('heading', { name: heading, exact: true, level: 1 }).waitFor();
  await assertNoErrorNotification(page);
}

async function clickForUidl(page, locator) {
  const responsePromise = page.waitForResponse(
    response => isUidl(response.url()) && response.request().method() === 'POST',
    { timeout: config.timeoutMs }
  );
  const [response] = await Promise.all([responsePromise, locator.click()]);
  if (response.status() >= 400) {
    throw new Error(`UIDL antwortete mit HTTP ${response.status()}`);
  }
  await assertNoErrorNotification(page);
}

async function assertNoErrorNotification(page) {
  const notification = page.locator('vaadin-notification-card[theme~="error"]');
  if (await notification.count() > 0 && await notification.first().isVisible()) {
    const text = (await notification.first().innerText()).trim();
    throw new Error(`Fehlernotification: ${text || 'ohne Text'}`);
  }
}

async function firstVisible(locator) {
  const count = await locator.count();
  for (let index = 0; index < count; index += 1) {
    if (await locator.nth(index).isVisible()) {
      return locator.nth(index);
    }
  }
  return null;
}

async function recoverRolePage(page, assignment) {
  const detail = ROLE_DETAILS[assignment.role];
  return measureAction(assignment, 'recovery-navigation', async () => {
    await page.goto(`${config.baseUrl}/${detail.route}`, { waitUntil: 'domcontentloaded' });
    if (new URL(page.url()).pathname === '/login') {
      throw new Error('Session verloren; Weiterleitung zum Login');
    }
    await page.getByRole('heading', { name: detail.heading, exact: true, level: 1 }).waitFor();
  });
}

async function measureAction(assignment, name, operation) {
  const actionStart = performance.now();
  const wallClockStart = Date.now();
  const event = {
    vu: assignment.id,
    role: assignment.role,
    username: assignment.username,
    name,
    phase: phaseAt(wallClockStart),
    startedAt: new Date(wallClockStart).toISOString(),
    durationMs: null,
    success: false,
    error: null
  };
  try {
    await operation();
    event.success = true;
    return true;
  } catch (error) {
    event.error = errorMessage(error);
    return false;
  } finally {
    event.durationMs = round(performance.now() - actionStart);
    state.events.push(event);
  }
}

function attachPageTelemetry(page, assignment) {
  const requestStarts = new WeakMap();
  page.on('request', request => {
    if (isUidl(request.url())) {
      requestStarts.set(request, { started: performance.now(), phase: phaseNow() });
    }
  });
  page.on('requestfinished', async request => {
    const timing = requestStarts.get(request);
    if (!timing) return;
    const response = await request.response().catch(() => null);
    state.uidlEvents.push({
      vu: assignment.id,
      role: assignment.role,
      phase: timing.phase,
      durationMs: round(performance.now() - timing.started),
      status: response?.status() ?? null
    });
  });
  page.on('response', response => {
    if (response.status() < 400 || !isSameOrigin(response.url())) return;
    state.httpErrors.push({
      vu: assignment.id,
      role: assignment.role,
      at: new Date().toISOString(),
      status: response.status(),
      method: response.request().method(),
      url: compactUrl(response.url())
    });
  });
  page.on('requestfailed', request => {
    if (!isSameOrigin(request.url())) return;
    const failure = request.failure()?.errorText ?? 'unknown';
    if (failure.includes('ERR_ABORTED')) return;
    state.requestFailures.push({
      vu: assignment.id,
      role: assignment.role,
      at: new Date().toISOString(),
      method: request.method(),
      url: compactUrl(request.url()),
      error: failure
    });
  });
  page.on('pageerror', error => recordPageError(assignment, errorMessage(error)));
  page.on('console', message => {
    if (message.type() !== 'error') return;
    const text = message.text();
    if (!/(vaadin|uidl|syncid|server response)/i.test(text)) return;
    state.vaadinErrors.push({
      vu: assignment.id,
      role: assignment.role,
      at: new Date().toISOString(),
      message: text.slice(0, 1_000)
    });
  });
}

function buildReport() {
  const roleCounts = assignments.reduce((counts, assignment) => {
    counts[assignment.role] = (counts[assignment.role] ?? 0) + 1;
    return counts;
  }, {});
  const steadyEvents = state.events.filter(event => event.phase === 'steady');
  const steadyUidl = state.uidlEvents.filter(event => event.phase === 'steady');
  const actionMetrics = summarizeBy(steadyEvents, event => event.name);
  const roleMetrics = summarizeBy(steadyEvents, event => event.role);
  const login = summarizeEvents(state.events.filter(event => event.name === 'login'));
  const navigation = summarizeEvents(steadyEvents.filter(event => event.name.startsWith('navigate-')));
  const domainActions = summarizeEvents(steadyEvents.filter(event => !event.name.startsWith('navigate-')));
  const overall = summarizeEvents(steadyEvents);
  const uidl = summarizeDurations(steadyUidl.map(event => event.durationMs));
  const http5xx = state.httpErrors.filter(error => error.status >= 500);
  const acceptanceChecks = [
    check('Ziel-Concurrency erreicht', state.readyVus === config.vus, `${state.readyVus}/${config.vus} VUs`),
    check('Unerwartete Aktionsfehler < 0,5 %', overall.errorRate < 0.005,
      formatPercent(overall.errorRate)),
    check('Keine HTTP-5xx', http5xx.length === 0, String(http5xx.length)),
    check('Keine fehlgeschlagenen Requests', state.requestFailures.length === 0,
      String(state.requestFailures.length)),
    check('Keine Browser-/Vaadin-Fehler', state.pageErrors.length + state.vaadinErrors.length === 0,
      String(state.pageErrors.length + state.vaadinErrors.length)),
    check('Login p95 ≤ 1.500 ms', login.count > 0 && login.errors === 0 && login.p95Ms <= 1_500,
      login.count === 0 ? 'keine Messung' : `${login.p95Ms} ms; Fehler: ${login.errors}`),
    check('Navigation p95 ≤ 1.500 ms', navigation.count === 0 || navigation.p95Ms <= 1_500,
      navigation.count === 0 ? 'keine Messung' : `${navigation.p95Ms} ms`),
    check('Fachaktionen p95 ≤ 2.000 ms', domainActions.count === 0 || domainActions.p95Ms <= 2_000,
      domainActions.count === 0 ? 'keine Messung' : `${domainActions.p95Ms} ms`),
    check('Fachaktionen p99 ≤ 4.000 ms', domainActions.count === 0 || domainActions.p99Ms <= 4_000,
      domainActions.count === 0 ? 'keine Messung' : `${domainActions.p99Ms} ms`)
  ];

  return {
    schemaVersion: 1,
    metadata: {
      label: config.label,
      startedAt: startedAt.toISOString(),
      endedAt: endedAt.toISOString(),
      durationSeconds: round((endedAt.getTime() - startedAt.getTime()) / 1_000),
      actualRampSeconds: state.steadyStartMs === null
        ? null
        : round((state.steadyStartMs - globalStartMs) / 1_000),
      actualHoldSeconds: state.steadyStartMs === null || state.steadyEndMs === null
        ? null
        : round((Math.min(endedAt.getTime(), state.steadyEndMs) - state.steadyStartMs) / 1_000),
      baseUrl: config.baseUrl,
      node: process.version,
      platform: `${process.platform} ${os.release()} ${os.arch()}`,
      chromePath: config.chromePath
    },
    config: {
      vus: config.vus,
      rampSeconds: config.rampSeconds,
      holdSeconds: config.holdSeconds,
      thinkTimeMs: { min: config.thinkMinMs, max: config.thinkMaxMs },
      workers: config.workers,
      writePercent: config.writePercent,
      seed: config.seed,
      timeoutMs: config.timeoutMs,
      roleCounts
    },
    concurrency: {
      readyVus: state.readyVus,
      failedSetupVus: state.failedSetupVus,
      maxActiveVus: Math.max(0, ...state.concurrency.map(sample => sample.activeVus)),
      samples: state.concurrency
    },
    summary: {
      login,
      steadyActions: overall,
      navigation,
      domainActions,
      uidl: { ...uidl, count: steadyUidl.length },
      httpErrors: state.httpErrors.length,
      http5xx: http5xx.length,
      requestFailures: state.requestFailures.length,
      pageErrors: state.pageErrors.length,
      vaadinErrors: state.vaadinErrors.length
    },
    metrics: {
      actions: actionMetrics,
      roles: roleMetrics
    },
    acceptance: {
      passed: acceptanceChecks.every(item => item.passed),
      checks: acceptanceChecks
    },
    errors: {
      actions: state.events.filter(event => !event.success),
      http: state.httpErrors,
      requests: state.requestFailures,
      pages: state.pageErrors,
      vaadin: state.vaadinErrors
    },
    raw: {
      actions: state.events,
      uidl: state.uidlEvents
    }
  };
}

function summarizeBy(events, keyFunction) {
  const groups = new Map();
  for (const event of events) {
    const key = keyFunction(event);
    if (!groups.has(key)) groups.set(key, []);
    groups.get(key).push(event);
  }
  return Object.fromEntries(
    [...groups.entries()].sort(([left], [right]) => left.localeCompare(right))
      .map(([key, values]) => [key, summarizeEvents(values)])
  );
}

function summarizeEvents(events) {
  const successful = events.filter(event => event.success);
  const durations = successful.map(event => event.durationMs);
  const errors = events.length - successful.length;
  return {
    count: events.length,
    successes: successful.length,
    errors,
    errorRate: events.length === 0 ? 0 : errors / events.length,
    ...summarizeDurations(durations)
  };
}

function summarizeDurations(durations) {
  const sorted = durations.filter(Number.isFinite).sort((left, right) => left - right);
  if (sorted.length === 0) {
    return { minMs: null, p50Ms: null, p95Ms: null, p99Ms: null, maxMs: null, meanMs: null };
  }
  return {
    minMs: round(sorted[0]),
    p50Ms: percentile(sorted, 0.50),
    p95Ms: percentile(sorted, 0.95),
    p99Ms: percentile(sorted, 0.99),
    maxMs: round(sorted.at(-1)),
    meanMs: round(sorted.reduce((sum, value) => sum + value, 0) / sorted.length)
  };
}

async function writeReports(report) {
  await mkdir(config.outputDir, { recursive: true });
  const jsonPath = path.join(config.outputDir, `${config.label}.json`);
  const markdownPath = path.join(config.outputDir, `${config.label}.md`);
  await writeFile(jsonPath, `${JSON.stringify(report, null, 2)}\n`, 'utf8');
  await writeFile(markdownPath, renderMarkdown(report), 'utf8');
  return { jsonPath, markdownPath };
}

function renderMarkdown(report) {
  const lines = [
    `# Lasttestergebnis: ${report.metadata.label}`,
    '',
    `- Zeitraum: ${report.metadata.startedAt} bis ${report.metadata.endedAt}`,
    `- Ziel: ${report.config.vus} gleichzeitig aktive Nutzer; erreicht: ${report.concurrency.readyVus}`,
    `- Rollenmix: ${Object.entries(report.config.roleCounts).map(([role, count]) => `${role} ${count}`).join(', ')}`,
    `- Ramp-up: ${report.metadata.actualRampSeconds} s; Hold: ${report.metadata.actualHoldSeconds} s`,
    `- Denkzeit: ${report.config.thinkTimeMs.min}–${report.config.thinkTimeMs.max} ms`,
    `- Ergebnis: **${report.acceptance.passed ? 'BESTANDEN' : 'NICHT BESTANDEN'}**`,
    '',
    '## Messwerte im Hold',
    '',
    '| Aktion | Anzahl | Fehler | Fehlerquote | p50 | p95 | p99 | Max |',
    '|---|---:|---:|---:|---:|---:|---:|---:|'
  ];
  for (const [name, metric] of Object.entries(report.metrics.actions)) {
    lines.push(metricRow(name, metric));
  }
  lines.push(
    '',
    '## Zusammenfassung',
    '',
    '| Kategorie | Anzahl | Fehlerquote | p50 | p95 | p99 | Max |',
    '|---|---:|---:|---:|---:|---:|---:|',
    summaryRow('Login (Ramp-up)', report.summary.login),
    summaryRow('Alle UI-Aktionen', report.summary.steadyActions),
    summaryRow('Navigation', report.summary.navigation),
    summaryRow('Fachaktionen', report.summary.domainActions),
    `| Vaadin UIDL | ${report.summary.uidl.count} | – | ${ms(report.summary.uidl.p50Ms)} | ${ms(report.summary.uidl.p95Ms)} | ${ms(report.summary.uidl.p99Ms)} | ${ms(report.summary.uidl.maxMs)} |`,
    '',
    `HTTP-Fehler: ${report.summary.httpErrors} (davon 5xx: ${report.summary.http5xx}); `
      + `Request-Abbrüche: ${report.summary.requestFailures}; Browser-/Vaadin-Fehler: `
      + `${report.summary.pageErrors + report.summary.vaadinErrors}.`,
    '',
    '## Abnahmekriterien',
    '',
    '| Kriterium | Status | Messwert |',
    '|---|---|---:|'
  );
  for (const item of report.acceptance.checks) {
    lines.push(`| ${item.name} | ${item.passed ? '✅' : '❌'} | ${item.actual} |`);
  }
  lines.push(
    '',
    '## Einordnung',
    '',
    'Der Test steuert echte Chrome-Kontexte durch die Vaadin-Oberfläche. Er misst die lokale Testumgebung, nicht automatisch eine Produktions-SLA. Hardware, JVM-Grenzen, Datenbankzustand und gemeinsamer bzw. getrennter Lastgenerator müssen zusammen mit diesem Ergebnis dokumentiert werden.',
    ''
  );
  return lines.join('\n');
}

function metricRow(name, metric) {
  return `| ${name} | ${metric.count} | ${metric.errors} | ${formatPercent(metric.errorRate)} | ${ms(metric.p50Ms)} | ${ms(metric.p95Ms)} | ${ms(metric.p99Ms)} | ${ms(metric.maxMs)} |`;
}

function summaryRow(name, metric) {
  return `| ${name} | ${metric.count} | ${formatPercent(metric.errorRate)} | ${ms(metric.p50Ms)} | ${ms(metric.p95Ms)} | ${ms(metric.p99Ms)} | ${ms(metric.maxMs)} |`;
}

function printSummary(report, outputFiles) {
  const summary = report.summary.steadyActions;
  console.log('');
  console.log(`[load-test] Ergebnis: ${report.acceptance.passed ? 'BESTANDEN' : 'NICHT BESTANDEN'}`);
  console.log(`[load-test] Hold-Aktionen: ${summary.count}, Fehler: ${summary.errors} (${formatPercent(summary.errorRate)})`);
  console.log(`[load-test] UI-Latenz p50/p95/p99: ${ms(summary.p50Ms)} / ${ms(summary.p95Ms)} / ${ms(summary.p99Ms)}`);
  console.log(`[load-test] Report: ${outputFiles.markdownPath}`);
  console.log(`[load-test] Rohdaten: ${outputFiles.jsonPath}`);
}

function printProgress() {
  const steady = state.events.filter(event => event.phase === 'steady');
  const errors = steady.filter(event => !event.success).length;
  console.log(`[load-test] aktiv=${state.activeVus}/${config.vus} bereit=${state.readyVus} `
    + `hold-aktionen=${steady.length} fehler=${errors}`);
}

function requestAbort(signal) {
  if (state.aborted) return;
  console.warn(`[load-test] ${signal} empfangen; Test wird sauber beendet.`);
  state.aborted = true;
  state.steadyEndMs = Date.now();
}

async function think(random) {
  const remaining = state.steadyEndMs === null ? Infinity : state.steadyEndMs - Date.now();
  if (remaining <= 0 || state.aborted) return;
  const duration = Math.round(config.thinkMinMs + random() * (config.thinkMaxMs - config.thinkMinMs));
  await sleep(Math.min(duration, remaining));
}

function phaseNow() {
  return phaseAt(Date.now());
}

function phaseAt(timestamp) {
  if (state.steadyStartMs !== null && timestamp >= state.steadyStartMs) return 'steady';
  return 'ramp';
}

function isUidl(url) {
  return url.includes('v-r=uidl');
}

function isSameOrigin(rawUrl) {
  try {
    return new URL(rawUrl).origin === new URL(config.baseUrl).origin;
  } catch {
    return false;
  }
}

function compactUrl(rawUrl) {
  try {
    const url = new URL(rawUrl);
    return `${url.pathname}${url.search}`.slice(0, 1_000);
  } catch {
    return String(rawUrl).slice(0, 1_000);
  }
}

function recordPageError(assignment, message) {
  state.pageErrors.push({
    vu: assignment.id,
    role: assignment.role,
    at: new Date().toISOString(),
    message: String(message).slice(0, 1_000)
  });
}

function seededRandom(seed) {
  let stateValue = seed >>> 0;
  return () => {
    stateValue = (Math.imul(1_664_525, stateValue) + 1_013_904_223) >>> 0;
    return stateValue / 0x1_0000_0000;
  };
}

function percentile(sorted, fraction) {
  if (sorted.length === 0) return null;
  const rank = Math.ceil(fraction * sorted.length) - 1;
  return round(sorted[Math.max(0, rank)]);
}

function check(name, passed, actual) {
  return { name, passed, actual };
}

function round(value) {
  return Math.round(value * 10) / 10;
}

function ms(value) {
  return value === null || value === undefined ? '–' : `${value} ms`;
}

function formatPercent(value) {
  return `${(value * 100).toFixed(2)} %`;
}

function formatRoleCounts(values) {
  const counts = values.reduce((result, item) => {
    result[item.role] = (result[item.role] ?? 0) + 1;
    return result;
  }, {});
  return Object.entries(counts).map(([role, count]) => `${role}=${count}`).join(', ');
}

function sanitizeLabel(value) {
  const sanitized = String(value).trim().replace(/[^a-zA-Z0-9._-]+/g, '-').replace(/^-+|-+$/g, '');
  if (!sanitized) throw new Error('--label darf nicht leer sein.');
  return sanitized;
}

function positiveInteger(value, name) {
  const parsed = Number(value);
  if (!Number.isInteger(parsed) || parsed <= 0) throw new Error(`--${name} muss eine positive Ganzzahl sein.`);
  return parsed;
}

function nonNegativeInteger(value, name) {
  const parsed = Number(value);
  if (!Number.isInteger(parsed) || parsed < 0) throw new Error(`--${name} muss eine nichtnegative Ganzzahl sein.`);
  return parsed;
}

function positiveNumber(value, name) {
  const parsed = Number(value);
  if (!Number.isFinite(parsed) || parsed <= 0) throw new Error(`--${name} muss positiv sein.`);
  return parsed;
}

function nonNegativeNumber(value, name) {
  const parsed = Number(value);
  if (!Number.isFinite(parsed) || parsed < 0) throw new Error(`--${name} muss nichtnegativ sein.`);
  return parsed;
}

function boundedNumber(value, name, min, max) {
  const parsed = Number(value);
  if (!Number.isFinite(parsed) || parsed < min || parsed > max) {
    throw new Error(`--${name} muss zwischen ${min} und ${max} liegen.`);
  }
  return parsed;
}

function errorMessage(error) {
  return error instanceof Error ? error.message : String(error);
}

function sleep(milliseconds) {
  return new Promise(resolve => setTimeout(resolve, milliseconds));
}

function printHelp() {
  console.log(`
Browsernaher Vaadin-Lasttest

  node load-tests/playwright-load-test.mjs [Optionen]

Optionen:
  --vus N                 Virtuelle Nutzer (Standard: 20)
  --ramp-seconds N        Zeitversetzter Login-Ramp-up (Standard: 60)
  --hold-seconds N        Messdauer mit allen VUs (Standard: 300)
  --base-url URL          Portal-URL (Standard: http://127.0.0.1:8080)
  --output-dir PFAD       Ziel für JSON/Markdown (Standard: load-tests/results)
  --label NAME            Dateiname/Versuchsname (Standard: N-users)
  --workers N             Chrome-Prozesse (Standard: bis zu 4)
  --think-min-ms N        Minimale Denkzeit (Standard: 5000)
  --think-max-ms N        Maximale Denkzeit (Standard: 15000)
  --write-percent N       Anteil einmaliger Patient-Schreibjourneys (Standard: 5)
  --timeout-ms N          UI-Timeout (Standard: 30000)
  --seed N                Zufalls-Seed (Standard: 20261202)
  --chrome-path PFAD      System-Chrome (alternativ CHROME_PATH)
  --headed                Chrome sichtbar starten

Passwort: LOAD_TEST_PASSWORD (Standard für lokale Demo: ronnykraemer)
`);
}
