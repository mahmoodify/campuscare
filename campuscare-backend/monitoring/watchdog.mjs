#!/usr/bin/env node
// CampusCare external watchdog.
//
// Why it exists: the backend checks itself (see docs/MONITORING.md), but a backend that is completely down or frozen
// cannot send its own alert. This small script runs as a separate process, ideally on another machine, calls
// GET /actuator/health every few seconds and sends the same Telegram message when it fails 3 times in a row:
//   [ALERT] CampusCare Backend is down since 14:42 (checked from outside)
//
// Needs only Node 18 or newer (no packages). Settings come from environment variables:
//   WATCHDOG_URL               default http://localhost:8080/actuator/health
//   TELEGRAM_BOT_TOKEN         from @BotFather            (required)
//   TELEGRAM_CHAT_ID           group/channel id           (required)
//   WATCHDOG_INTERVAL_SECONDS  default 10
//   WATCHDOG_FAILURES          default 3  (failures in a row before the alert)
//   WATCHDOG_TIMEOUT_SECONDS   default 3  (one health check)
//   WATCHDOG_RENOTIFY_MINUTES  default 30 (repeat the alert while the backend stays down)
//   WATCHDOG_TIMEZONE          default Asia/Baku
//   TELEGRAM_API_URL           default https://api.telegram.org
// Run:   node monitoring/watchdog.mjs          (keeps running, stop with Ctrl+C)
// Test:  node monitoring/watchdog.mjs --test   (sends one test message and exits)

import { pathToFileURL } from 'node:url';

const TOKEN_FORMAT = /^\d+:[A-Za-z0-9_-]+$/;

/** The decision logic, without any network, so it can be tested with fakes. */
export function createWatchdog({ check, send, now = () => Date.now(), formatTime, failuresInARow = 3, renotifyMs = 30 * 60 * 1000 }) {
  let failures = 0;
  let downSince = null;
  let alerting = false;
  let lastAlertAt = 0;

  return {
    /** Runs one check. Returns 'up', 'down' (failing, not yet an alert), 'alert' or 'still-down'. */
    async tick() {
      let up = false;
      try {
        up = await check();
      } catch {
        up = false;
      }

      if (up) {
        if (alerting) {
          await send(`[RESOLVED] CampusCare Backend is back up (was down since ${formatTime(downSince)}) (checked from outside)`);
        }
        failures = 0;
        downSince = null;
        alerting = false;
        return 'up';
      }

      if (failures === 0) downSince = now();
      failures += 1;
      if (failures < failuresInARow) return 'down';

      if (!alerting || now() - lastAlertAt >= renotifyMs) {
        const first = !alerting;
        alerting = true;
        lastAlertAt = now();
        await send(`[ALERT] CampusCare Backend is down since ${formatTime(downSince)} (checked from outside)`);
        return first ? 'alert' : 'alert-again';
      }
      return 'still-down';
    },
  };
}

/** true only when the health endpoint answers HTTP 200 within the time limit. UP and DEGRADED answer 200, DOWN answers 503. */
export async function checkHealth(url, timeoutMs) {
  try {
    const response = await fetch(url, { signal: AbortSignal.timeout(timeoutMs) });
    await response.arrayBuffer().catch(() => {});
    return response.status === 200;
  } catch {
    return false;
  }
}

/** Sends a Telegram message. Returns true when Telegram answered ok. The bot token never appears in any output. */
export function telegramSender({ apiUrl, token, chatId, timeoutMs = 5000, log = console.error }) {
  const hide = (text) => String(text).split(token).join('***');
  return async function send(text) {
    try {
      const response = await fetch(`${apiUrl.replace(/\/+$/, '')}/bot${token}/sendMessage`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ chat_id: chatId, text: text.slice(0, 4096) }),
        signal: AbortSignal.timeout(timeoutMs),
      });
      const body = await response.json().catch(() => ({}));
      if (response.status === 200 && body.ok === true) return true;
      log(`Telegram did not accept the message: HTTP ${response.status} ${hide(body.description ?? '')}`.trim());
      return false;
    } catch (error) {
      log(`Telegram message not delivered: ${hide(error?.cause?.code ?? error?.name ?? 'error')}`);
      return false;
    }
  };
}

export function timeFormatter(timeZone) {
  const format = new Intl.DateTimeFormat('en-GB', { hour: '2-digit', minute: '2-digit', hour12: false, timeZone });
  return (ms) => format.format(new Date(ms));
}

function number(name, fallback) {
  const raw = process.env[name];
  if (raw === undefined || raw === '') return fallback;
  const value = Number(raw);
  if (!Number.isFinite(value) || value <= 0) throw new Error(`${name} must be a positive number, but it is "${raw}".`);
  return value;
}

async function main() {
  const token = (process.env.TELEGRAM_BOT_TOKEN ?? '').trim();
  const chatId = (process.env.TELEGRAM_CHAT_ID ?? '').trim();
  if (!TOKEN_FORMAT.test(token)) {
    console.error('TELEGRAM_BOT_TOKEN is missing or has the wrong format (expected digits, a colon and letters, like 123456789:AAH...).');
    process.exit(2);
  }
  if (!chatId) {
    console.error('TELEGRAM_CHAT_ID is missing.');
    process.exit(2);
  }

  const url = process.env.WATCHDOG_URL ?? 'http://localhost:8080/actuator/health';
  const timeZone = process.env.WATCHDOG_TIMEZONE ?? 'Asia/Baku';
  const formatTime = timeFormatter(timeZone);
  const send = telegramSender({ apiUrl: process.env.TELEGRAM_API_URL ?? 'https://api.telegram.org', token, chatId });

  if (process.argv.includes('--test')) {
    const ok = await send(`[TEST] CampusCare watchdog works (sent at ${formatTime(Date.now())})`);
    console.log(ok ? 'Test message sent.' : 'Test message NOT sent. See the line above.');
    process.exit(ok ? 0 : 1);
  }

  const intervalMs = number('WATCHDOG_INTERVAL_SECONDS', 10) * 1000;
  const timeoutMs = number('WATCHDOG_TIMEOUT_SECONDS', 3) * 1000;
  const watchdog = createWatchdog({
    check: () => checkHealth(url, timeoutMs),
    send,
    formatTime,
    failuresInARow: number('WATCHDOG_FAILURES', 3),
    renotifyMs: number('WATCHDOG_RENOTIFY_MINUTES', 30) * 60 * 1000,
  });

  console.log(`Watching ${url} every ${intervalMs / 1000} s. Alerts go to Telegram chat ${chatId}. Stop with Ctrl+C.`);
  for (;;) {
    const result = await watchdog.tick();
    if (result !== 'up') console.log(`${new Date().toISOString()} ${result}`);
    await new Promise((resolve) => setTimeout(resolve, intervalMs));
  }
}

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  main().catch((error) => {
    console.error(error.message);
    process.exit(1);
  });
}
