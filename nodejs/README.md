# GenAI Lab - Node.js

A Node.js implementation of the Java `v6` HTTP endpoints, with a browser demo and a choice of sample responses or a local Ollama model. It uses only Node.js built-in APIs.

## Run

Requires Node.js 18 or newer. From the repository root:

```bash
node nodejs/server.js
```

Open <http://127.0.0.1:8000/>. The server binds to loopback only; set `PORT` to change the port. Stop it with Ctrl+C. Start only one of the Java, Python, or Node servers on port 8000 at a time.

Choose an endpoint, load its editable sample request, select **Mock**, **Local Ollama**, or **OpenAI**, and send it. Mock responses are fixed examples; they do not call a model. For `/test`, first send the `/train` sample. `/health` and `/presets` do not use model mode.

If `/health` reports a non-JSON response, verify that you opened the URL printed by the Node server rather than a static HTML preview, and that another application is not using the port. `curl http://127.0.0.1:8000/health` should return a JSON object with `"status":"ok"`.

## Local Ollama

Install and start [Ollama](https://ollama.com/), then download the model:

```bash
ollama pull llama2
```

The server calls `http://127.0.0.1:11434/api/generate` with `stream: false`. If Ollama is not already running, start it with `ollama serve`. The default model is `llama2`; optionally set `OLLAMA_MODEL` before starting Node.

```bash
OLLAMA_MODEL=llama2 node nodejs/server.js
```

The `/openai` route supports mock mode or the explicit **OpenAI** mode, which calls the cloud API, not Ollama. Set `OPENAI_API_KEY` before starting the server for this route. The prompt is sent to OpenAI using `gpt-4o-mini`, which can incur charges. Never commit your key.

```bash
export OPENAI_API_KEY="your-api-key"
node nodejs/server.js
```

## API

All POST bodies must be JSON objects. The five Ollama routes accept `{"input":"...", "mode":"mock"}` or `{"input":"...", "mode":"ollama"}`; omitted mode defaults to `mock`. They return `{"response":"[route] ..."}`. `/openai` accepts `mock` or `openai`, and defaults to `openai` for compatibility with the Java endpoint.

| Method and path | Behavior |
| --- | --- |
| `GET /health` | Server status and endpoint list |
| `GET /presets` | Example prompts |
| `POST /rag` | Prompt with a RAG label |
| `POST /codegen` | Code-generation prompt |
| `POST /bug` | Bug-analysis prompt |
| `POST /nl2sql` | Natural-language-to-SQL prompt |
| `POST /logs` | Log-summary prompt |
| `POST /openai` | Mock or OpenAI chat completion |
| `POST /train` | Store `{"id":"...", "data":"..."}` |
| `POST /test` | Retrieve stored data using `{"id":"...", "input":"..."}` |

```bash
curl http://127.0.0.1:8000/health
curl -X POST http://127.0.0.1:8000/codegen \
  -H 'Content-Type: application/json' \
  -d '{"input":"Write a sorting function","mode":"mock"}'
curl -X POST http://127.0.0.1:8000/rag \
  -H 'Content-Type: application/json' \
  -d '{"input":"Explain RAG","mode":"ollama"}'
curl -X POST http://127.0.0.1:8000/train \
  -H 'Content-Type: application/json' \
  -d '{"id":"faq","data":"Open 9am to 6pm."}'
curl -X POST http://127.0.0.1:8000/test \
  -H 'Content-Type: application/json' \
  -d '{"id":"faq","input":"What are the hours?"}'
```

Like Java v6, `/rag` forwards the prompt without implementing retrieval, indexing, or embeddings. `/train` and `/test` simulate training using an in-memory map; they do not train a model and data is lost on restart. Provider errors return an HTTP error and do not silently fall back to mock responses.

The demo is served from the same origin as the API. Unlike Java v6, cross-origin requests are rejected and CORS is not enabled; this prevents other websites from using the locally configured OpenAI key. This is a local workshop demo, not a production server.

## Tests

```bash
node --test nodejs/server.test.js
```

Tests simulate provider responses; they do not require Ollama or an OpenAI key.
