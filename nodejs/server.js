'use strict';

const http = require('node:http');
const fs = require('node:fs/promises');
const path = require('node:path');

const llmRoutes = ['/rag', '/codegen', '/bug', '/nl2sql', '/logs'];
const endpoints = [...llmRoutes, '/openai', '/health', '/presets', '/train', '/test'];
const presets = [
  { name: 'Bug Explain', endpoint: 'bug', prompt: 'Explain this bug in detail' },
  { name: 'NL2SQL', endpoint: 'nl2sql', prompt: 'Generate SQL for employee salaries' },
  { name: 'Logs', endpoint: 'logs', prompt: 'Summarize these logs' },
  { name: 'RAG', endpoint: 'rag', prompt: 'Retrieve info about AI models' },
  { name: 'CodeGen', endpoint: 'codegen', prompt: 'Generate a Java function for sorting' },
  { name: 'Train Dataset', endpoint: 'train', prompt: 'Train Example Dataset' },
  { name: 'Test Dataset', endpoint: 'test', prompt: 'Test Trained Dataset' },
];
const mockResponses = {
  '/rag': 'Mock answer: RAG combines a user question with retrieved context before generation.',
  '/codegen': 'Mock code: const sortNumbers = values => [...values].sort((a, b) => a - b);',
  '/bug': 'Mock analysis: inspect the failing line and validate values before use.',
  '/nl2sql': 'Mock SQL: SELECT department, AVG(salary) FROM employees GROUP BY department;',
  '/logs': 'Mock summary: review errors and warnings in the supplied logs.',
  '/openai': 'Mock OpenAI response: this is sample data, not a model response.',
};

function createServer(options = {}) {
  const datasets = new Map();
  const fetchProvider = options.fetch || globalThis.fetch;
  const openaiKey = options.openaiKey ?? process.env.OPENAI_API_KEY;
  const ollamaModel = options.ollamaModel || process.env.OLLAMA_MODEL || 'llama2';
  const ollamaUrl = options.ollamaUrl || 'http://127.0.0.1:11434/api/generate';
  const openaiUrl = options.openaiUrl || 'https://api.openai.com/v1/chat/completions';

  function send(res, status, value) {
    const body = JSON.stringify(value);
    res.writeHead(status, {
      'Content-Type': 'application/json; charset=utf-8',
      'Content-Length': Buffer.byteLength(body),
      'Cache-Control': 'no-store',
    });
    res.end(body);
  }

  async function readBody(req) {
    let size = 0;
    const chunks = [];
    for await (const chunk of req) {
      size += chunk.length;
      if (size > 1024 * 1024) throw new Error('Request body exceeds 1 MiB');
      chunks.push(chunk);
    }
    const body = Buffer.concat(chunks).toString('utf8');
    try {
      const value = JSON.parse(body);
      if (!value || Array.isArray(value) || typeof value !== 'object') throw new Error();
      return value;
    } catch {
      throw new Error('Request body must be a JSON object');
    }
  }

  async function callProvider(url, headers, body, provider) {
    let response;
    try {
      response = await fetchProvider(url, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', ...headers },
        body: JSON.stringify(body),
        signal: AbortSignal.timeout(120000),
      });
    } catch (error) {
      throw new Error(`${provider} request failed: ${error.message}`);
    }
    if (!response.ok) throw new Error(`${provider} returned HTTP ${response.status}`);
    let data;
    try {
      data = await response.json();
    } catch {
      throw new Error(`${provider} returned invalid JSON`);
    }
    const content = provider === 'Ollama'
      ? data?.response
      : data?.choices?.[0]?.message?.content;
    if (typeof content !== 'string') throw new Error(`${provider} returned no text response`);
    return content;
  }

  return http.createServer(async (req, res) => {
    const host = req.headers.host;
    const address = req.socket.localAddress;
    const port = req.socket.localPort;
    const allowedHosts = [`localhost:${port}`, `127.0.0.1:${port}`, `[::1]:${port}`];
    if (!allowedHosts.includes(host) || (address !== '127.0.0.1' && address !== '::1' && address !== '::ffff:127.0.0.1')) {
      send(res, 403, { error: 'Only local requests are allowed' });
      return;
    }
    if (req.headers.origin && req.headers.origin !== `http://${host}`) {
      send(res, 403, { error: 'Cross-origin requests are not allowed' });
      return;
    }
    const route = new URL(req.url, `http://${host}`).pathname;
    if (req.method === 'OPTIONS' && endpoints.includes(route)) {
      res.writeHead(204, { Allow: 'GET, POST, OPTIONS' });
      res.end();
      return;
    }
    if (req.method === 'GET' && route === '/') {
      try {
        const html = await fs.readFile(path.join(__dirname, 'index.html'));
        res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8', 'Content-Length': html.length });
        res.end(html);
      } catch (error) {
        console.error('Unable to serve the demo page:', error);
        send(res, 500, { error: 'Unable to load demo page' });
      }
      return;
    }
    if (req.method === 'GET' && route === '/health') {
      send(res, 200, { status: 'ok', server: 'GenAILab', endpoints });
      return;
    }
    if (req.method === 'GET' && route === '/presets') {
      send(res, 200, { presets });
      return;
    }
    if (!endpoints.includes(route)) {
      send(res, 404, { error: 'Not found' });
      return;
    }
    if (req.method !== 'POST' || route === '/health' || route === '/presets') {
      send(res, 405, { error: 'Method not allowed' });
      return;
    }

    let body;
    try {
      body = await readBody(req);
    } catch (error) {
      send(res, 400, { error: error.message });
      return;
    }

    if (route === '/train' || route === '/test') {
      const field = route === '/train' ? 'data' : 'input';
      if (typeof body.id !== 'string' || !body.id || typeof body[field] !== 'string' || !body[field]) {
        send(res, 400, { error: `Missing id or ${field}` });
        return;
      }
      if (route === '/train') {
        datasets.set(body.id, body.data);
        send(res, 200, { status: 'trained', id: body.id });
      } else if (!datasets.has(body.id)) {
        send(res, 404, { error: `No training found for id: ${body.id}` });
      } else {
        send(res, 200, { response: `Based on training (${body.id}):\n${datasets.get(body.id)}\n\nYour input: ${body.input}` });
      }
      return;
    }

    if (typeof body.input !== 'string' || !body.input.trim()) {
      send(res, 400, { error: 'Missing input' });
      return;
    }
    const mode = body.mode ?? (route === '/openai' ? 'openai' : 'mock');
    if (!(mode === 'mock' || (mode === 'ollama' && route !== '/openai') || (mode === 'openai' && route === '/openai'))) {
      send(res, 400, { error: 'Unsupported mode for this endpoint' });
      return;
    }
    if (mode === 'mock') {
      const prefix = route === '/openai' ? '' : `[${route.slice(1)}] `;
      send(res, 200, { response: prefix + mockResponses[route] });
      return;
    }
    if (mode === 'openai' && !openaiKey) {
      send(res, 503, { error: 'OPENAI_API_KEY not configured' });
      return;
    }
    try {
      const text = mode === 'ollama'
        ? await callProvider(ollamaUrl, {}, { model: ollamaModel, prompt: body.input, stream: false }, 'Ollama')
        : await callProvider(openaiUrl, { Authorization: `Bearer ${openaiKey}` }, {
          model: 'gpt-4o-mini', messages: [{ role: 'user', content: body.input }],
        }, 'OpenAI');
      send(res, 200, { response: mode === 'ollama' ? `[${route.slice(1)}] ${text}` : text });
    } catch (error) {
      send(res, 502, { error: error.message });
    }
  });
}

if (require.main === module) {
  const port = Number(process.env.PORT || 8000);
  createServer().listen(port, '127.0.0.1', () => {
    console.log(`GenAI Lab running at http://127.0.0.1:${port}`);
  });
}

module.exports = { createServer };
