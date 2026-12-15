// Tests for watchdog.mjs. Run: node --test monitoring/
import assert from 'node:assert/strict';
import { spawn } from 'node:child_process';
import { createServer } from 'node:http';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';
import { checkHealth, createWatchdog, telegramSender, timeFormatter } from './watchdog.mjs';

const WATCHDOG = fileURLToPath(new URL('./watchdog.mjs', import.meta.url));
const TOKEN = '123456:TEST-token_abc';

function listen(handler) {
  return new Promise((resolve) => {
    const server = createServer(handler);
    server.listen(0, '127.0.0.1', () => resolve({ server, url: `http://127.0.0.1:${server.address().port}` }));
  });
}

function logic(overrides = {}) {
  const sent = [];
  let up = true;
  let time = Date.parse('2026-12-04T10:42:00Z');
  const watchdog = createWatchdog({
    check: async () => up,
    send: async (text) => { sent.push(text); return true; },
    now: () => time,
    formatTime: timeFormatter('Asia/Baku'),
    ...overrides,
  });
  return { watchdog, sent, setUp: (value) => { up = value; }, advance: (ms) => { time += ms; } };
}

test('three failures in a row raise one alert with the time of the first failure', async () => {
  const t = logic();
  t.setUp(false);
  assert.equal(await t.watchdog.tick(), 'down');
  t.advance(10_000);
  assert.equal(await t.watchdog.tick(), 'down');
  t.advance(10_000);
  assert.equal(await t.watchdog.tick(), 'alert');
  assert.deepEqual(t.sent, ['[ALERT] CampusCare Backend is down since 14:42 (checked from outside)']);
});

test('failures that are not in a row do not alert', async () => {
  const t = logic();
  t.setUp(false);
  await t.watchdog.tick();
  await t.watchdog.tick();
  t.setUp(true);
  await t.watchdog.tick();
  t.setUp(false);
  await t.watchdog.tick();
  await t.watchdog.tick();
  assert.deepEqual(t.sent, []);
});

test('a long outage sends one message, then a repeat after the renotify time, then one resolved message', async () => {
  const t = logic({ renotifyMs: 30 * 60 * 1000 });
  t.setUp(false);
  for (let i = 0; i < 3; i += 1) await t.watchdog.tick();
  assert.equal(t.sent.length, 1);
  t.advance(10 * 60 * 1000);
  assert.equal(await t.watchdog.tick(), 'still-down');
  t.advance(21 * 60 * 1000);
  assert.equal(await t.watchdog.tick(), 'alert-again');
  assert.equal(t.sent.length, 2);
  t.setUp(true);
  assert.equal(await t.watchdog.tick(), 'up');
  assert.equal(await t.watchdog.tick(), 'up');
  assert.equal(t.sent.length, 3);
  assert.match(t.sent[2], /^\[RESOLVED\] CampusCare Backend is back up \(was down since 14:42\)/);
});

test('a check that throws counts as a failure', async () => {
  const t = logic({ check: async () => { throw new Error('boom'); } });
  for (let i = 0; i < 3; i += 1) await t.watchdog.tick();
  assert.equal(t.sent.length, 1);
});

test('checkHealth: 200 is healthy, 503 is not, a closed port is not, a slow answer is not', async () => {
  const ok = await listen((req, res) => { res.statusCode = 200; res.end('{"status":"UP"}'); });
  const down = await listen((req, res) => { res.statusCode = 503; res.end('{"status":"DOWN"}'); });
  const slow = await listen((req, res) => { setTimeout(() => { res.statusCode = 200; res.end('{}'); }, 1500); });
  try {
    assert.equal(await checkHealth(ok.url, 1000), true);
    assert.equal(await checkHealth(down.url, 1000), false);
    assert.equal(await checkHealth(slow.url, 200), false);
    assert.equal(await checkHealth('http://127.0.0.1:1/', 500), false);
  } finally {
    ok.server.close(); down.server.close(); slow.server.closeAllConnections(); slow.server.close();
  }
});

test('telegramSender sends chat_id and text, and reports success', async () => {
  const requests = [];
  const telegram = await listen((req, res) => {
    let body = '';
    req.on('data', (chunk) => { body += chunk; });
    req.on('end', () => {
      requests.push({ url: req.url, type: req.headers['content-type'], body: JSON.parse(body) });
      res.setHeader('Content-Type', 'application/json');
      res.end('{"ok":true,"result":{}}');
    });
  });
  try {
    const send = telegramSender({ apiUrl: telegram.url, token: TOKEN, chatId: '-1001234' });
    assert.equal(await send('[ALERT] hello'), true);
    assert.equal(requests[0].url, `/bot${TOKEN}/sendMessage`);
    assert.equal(requests[0].type, 'application/json');
    assert.deepEqual(requests[0].body, { chat_id: '-1001234', text: '[ALERT] hello' });
  } finally {
    telegram.server.close();
  }
});

test('telegramSender reports failure and never prints the token', async () => {
  const lines = [];
  const telegram = await listen((req, res) => {
    res.statusCode = 401;
    res.setHeader('Content-Type', 'application/json');
    res.end(`{"ok":false,"error_code":401,"description":"Unauthorized ${TOKEN}"}`);
  });
  try {
    const send = telegramSender({ apiUrl: telegram.url, token: TOKEN, chatId: '-1', log: (line) => lines.push(line) });
    assert.equal(await send('x'), false);
    const unreachable = telegramSender({ apiUrl: 'http://127.0.0.1:1', token: TOKEN, chatId: '-1', log: (line) => lines.push(line) });
    assert.equal(await unreachable('x'), false);
    assert.equal(lines.length, 2);
    for (const line of lines) assert.ok(!line.includes('TEST-token_abc'), line);
  } finally {
    telegram.server.close();
  }
});

test('timeFormatter shows hours and minutes in the chosen zone', () => {
  assert.equal(timeFormatter('Asia/Baku')(Date.parse('2026-12-04T10:42:30Z')), '14:42');
  assert.equal(timeFormatter('UTC')(Date.parse('2026-12-04T10:42:30Z')), '10:42');
});

function run(args, env) {
  return spawn(process.execPath, [WATCHDOG, ...args], { env: { ...process.env, ...env }, stdio: ['ignore', 'pipe', 'pipe'] });
}

test('the script as a whole: a failing health endpoint produces a Telegram alert', async () => {
  const messages = [];
  const telegram = await listen((req, res) => {
    let body = '';
    req.on('data', (chunk) => { body += chunk; });
    req.on('end', () => { messages.push(JSON.parse(body).text); res.setHeader('Content-Type', 'application/json'); res.end('{"ok":true}'); });
  });
  const health = await listen((req, res) => { res.statusCode = 503; res.end('{"status":"DOWN"}'); });
  const child = run([], {
    WATCHDOG_URL: `${health.url}/actuator/health`, TELEGRAM_BOT_TOKEN: TOKEN, TELEGRAM_CHAT_ID: '-1001234',
    TELEGRAM_API_URL: telegram.url, WATCHDOG_INTERVAL_SECONDS: '0.2', WATCHDOG_FAILURES: '3', WATCHDOG_TIMEOUT_SECONDS: '1',
  });
  try {
    const deadline = Date.now() + 8000;
    while (messages.length === 0 && Date.now() < deadline) await new Promise((resolve) => setTimeout(resolve, 100));
    assert.equal(messages.length, 1);
    assert.match(messages[0], /^\[ALERT\] CampusCare Backend is down since \d\d:\d\d \(checked from outside\)$/);
  } finally {
    child.kill();
    telegram.server.close();
    health.server.close();
  }
});

test('--test sends one test message and exits with 0', async () => {
  const messages = [];
  const telegram = await listen((req, res) => {
    let body = '';
    req.on('data', (chunk) => { body += chunk; });
    req.on('end', () => { messages.push(JSON.parse(body).text); res.setHeader('Content-Type', 'application/json'); res.end('{"ok":true}'); });
  });
  const child = run(['--test'], { TELEGRAM_BOT_TOKEN: TOKEN, TELEGRAM_CHAT_ID: '-1', TELEGRAM_API_URL: telegram.url });
  const code = await new Promise((resolve) => child.on('exit', resolve));
  telegram.server.close();
  assert.equal(code, 0);
  assert.match(messages[0], /^\[TEST\] CampusCare watchdog works/);
});

test('a missing or malformed token stops the script at once, without printing the value', async () => {
  const child = run([], { TELEGRAM_BOT_TOKEN: 'bot123456:SECRET-abc', TELEGRAM_CHAT_ID: '-1' });
  let output = '';
  child.stderr.on('data', (chunk) => { output += chunk; });
  const code = await new Promise((resolve) => child.on('exit', resolve));
  assert.equal(code, 2);
  assert.match(output, /wrong format/);
  assert.ok(!output.includes('SECRET'));
});
