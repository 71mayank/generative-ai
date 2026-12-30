'use strict';

const assert = require('node:assert/strict');
const fs = require('node:fs/promises');
const path = require('node:path');
const { afterEach, beforeEach, test } = require('node:test');
const vm = require('node:vm');
const { createServer } = require('./server');

let server;
let base;
let providerCalls;

beforeEach(async () => {
  providerCalls = [];
  server = createServer({
    openaiKey: 'test-key',
    fetch: async (url, options) => {
      providerCalls.push({ url, options, body: JSON.parse(options.body) });
      if (url.includes('11434')) {
        return new Response(JSON.stringify({ response: 'Local answer' }));
      }
      return new Response(JSON.stringify({ choices: [{ message: { content: 'Cloud answer' } }] }));
    },
  });
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  base = `http://127.0.0.1:${server.address().port}`;
});

afterEach(async () => {
  await new Promise((resolve, reject) => server.close(error => error ? reject(error) : resolve()));
});

async function post(route, body) {
  const response = await fetch(base + route, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  });
  return { status: response.status, body: await response.json() };
}

test('health, presets and demo expose the complete API', async () => {
  const health = await (await fetch(base + '/health')).json();
  for (const endpoint of ['/rag', '/codegen', '/bug', '/nl2sql', '/logs', '/openai', '/health', '/presets', '/train', '/test']) {
    assert.ok(health.endpoints.includes(endpoint));
  }
  const presets = await (await fetch(base + '/presets')).json();
  assert.ok(presets.presets.some(preset => preset.endpoint === 'train'));
  const html = await (await fetch(base)).text();
  assert.match(html, /Local Ollama/);
  assert.match(html, /Mock \(sample responses\)/);
});

test('demo displays a useful error when health returns non-JSON', async () => {
  const html = await fs.readFile(path.join(__dirname, 'index.html'), 'utf8');
  const script = html.match(/<script>([\s\S]*?)<\/script>/)[1];
  const elements = Object.fromEntries(
    ['endpoint', 'mode', 'request', 'result', 'send', 'sample'].map(id => [
      id, { value: '', disabled: false, textContent: '', addEventListener(event, callback) { this[event] = callback; } },
    ]),
  );
  elements.endpoint.value = '/health';
  elements.mode.value = 'mock';
  const context = {
    document: { getElementById: id => elements[id] },
    fetch: async () => new Response('404 Not Found', {
      status: 404, headers: { 'Content-Type': 'text/plain' },
    }),
  };
  vm.runInNewContext(script, context);
  await elements.send.click();
  assert.match(elements.result.textContent, /non-JSON data \(HTTP 404, text\/plain\)/);
  assert.match(elements.result.textContent, /Start the Node\.js server/);
  assert.equal(elements.send.disabled, false);
});

test('mock mode covers all model routes without contacting a provider', async () => {
  for (const route of ['/rag', '/codegen', '/bug', '/nl2sql', '/logs', '/openai']) {
    const result = await post(route, { input: 'sample', mode: 'mock' });
    assert.equal(result.status, 200);
    assert.match(result.body.response, /Mock/);
  }
  assert.match((await post('/rag', { input: 'sample' })).body.response, /Mock/);
  assert.equal(providerCalls.length, 0);
});

test('Ollama mode forwards the input and model, while OpenAI uses its own endpoint', async () => {
  const local = await post('/rag', { input: 'Hello "world"\nnext line', mode: 'ollama' });
  assert.deepEqual(local, { status: 200, body: { response: '[rag] Local answer' } });
  assert.deepEqual(providerCalls[0].body, {
    model: 'llama2', prompt: 'Hello "world"\nnext line', stream: false,
  });
  const cloud = await post('/openai', { input: 'Hello', mode: 'openai' });
  assert.deepEqual(cloud, { status: 200, body: { response: 'Cloud answer' } });
  assert.equal(providerCalls[1].options.headers.Authorization, 'Bearer test-key');
  assert.deepEqual(providerCalls[1].body.messages, [{ role: 'user', content: 'Hello' }]);
});

test('train and test retain data by ID and validate missing datasets', async () => {
  assert.equal((await post('/test', { id: 'faq', input: 'hours?' })).status, 404);
  assert.equal((await post('/train', { id: '', data: 'hours' })).status, 400);
  assert.deepEqual(await post('/train', { id: 'faq', data: '9–6' }), {
    status: 200, body: { status: 'trained', id: 'faq' },
  });
  assert.deepEqual(await post('/test', { id: 'faq', input: 'hours?' }), {
    status: 200, body: { response: 'Based on training (faq):\n9–6\n\nYour input: hours?' },
  });
});

test('invalid input, methods, modes, and cross-origin requests are rejected', async () => {
  assert.equal((await post('/rag', { input: 'hello', mode: 'openai' })).status, 400);
  assert.equal((await post('/openai', { input: 'hello', mode: 'ollama' })).status, 400);
  assert.equal((await post('/rag', { input: '' })).status, 400);
  assert.equal((await fetch(base + '/rag')).status, 405);
  assert.equal((await fetch(base + '/missing')).status, 404);
  assert.equal((await fetch(base + '/health', { headers: { Origin: 'https://example.com' } })).status, 403);
  const invalid = await fetch(base + '/train', { method: 'POST', body: 'not json' });
  assert.equal(invalid.status, 400);
});

test('provider failures are surfaced instead of falling back to mock', async () => {
  await new Promise(resolve => server.close(resolve));
  server = createServer({ openaiKey: '', fetch: async () => new Response('unavailable', { status: 503 }) });
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve));
  base = `http://127.0.0.1:${server.address().port}`;
  assert.deepEqual(await post('/codegen', { input: 'hello', mode: 'ollama' }), {
    status: 502, body: { error: 'Ollama returned HTTP 503' },
  });
  assert.deepEqual(await post('/openai', { input: 'hello' }), {
    status: 503, body: { error: 'OPENAI_API_KEY not configured' },
  });
});
