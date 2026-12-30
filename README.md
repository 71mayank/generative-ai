# GenAI Lab

Educational Generative AI examples in Java, Python, and Node.js. Each latest-version lab exposes a small HTTP API for experimenting with prompts, local Ollama models, OpenAI, and simulated training. The Java directories also show earlier stages of the lab.

## Choose an implementation

| Implementation | Requirements | Entry point | Browser interface |
| --- | --- | --- | --- |
| [Java v6](./v6/GenAILab.java) | JDK 17+ | `v6/GenAILab.java` | Open [`v6/index.html`](./v6/index.html) separately |
| [Python](./python/README.md) | Python 3.9+ | `python/gen_ai_lab.py` | Served at `/` |
| [Node.js](./nodejs/README.md) | Node.js 18+ | `nodejs/server.js` | Served at `/`; includes mock and provider modes |

No third-party packages are needed for the servers. The latest implementations use port **8000** by default, so run only one on that port at a time. Stop a server with `Ctrl+C`.

## Quick start

Run commands from the repository root.

### Java

```bash
cd v6
javac GenAILab.java
java GenAILab
```

Open `v6/index.html` in a browser; it connects to `http://localhost:8000`. The Java server does not serve the page. The UI's provider selector does not change the backend; `/openai` must be called explicitly.

### Python

```bash
python3 python/gen_ai_lab.py
```

Open http://localhost:8000/. See the [Python README](./python/README.md) for details.

### Node.js

```bash
node nodejs/server.js
```

Open http://127.0.0.1:8000/ from the running Node server, not a static HTML preview. Select an endpoint and **Mock** to try fixed sample responses without a model or API key. Select **Local Ollama** for local model requests, or **OpenAI** for the `/openai` route. `PORT` can change the Node server port. See the [Node.js README](./nodejs/README.md) for details and tests.

## Models and providers

- **Ollama:** Java v6 and Python send `/rag`, `/codegen`, `/bug`, `/nl2sql`, and `/logs` requests to `http://localhost:11434/api/generate` using `llama2`. Node sends these requests to Ollama only when `mode` is `ollama` and uses `127.0.0.1:11434` by default. Install [Ollama](https://ollama.com/), start its service if needed (`ollama serve`), and pull the model with `ollama pull llama2`. Node also supports the `OLLAMA_MODEL` environment variable.
- **OpenAI:** Set `OPENAI_API_KEY` before starting the server to use `/openai`. Requests use `gpt-4o-mini` and send prompts to OpenAI, potentially incurring charges. Never commit your key.
- **Mock:** Node's five Ollama routes default to fixed mock responses; `/openai` defaults to OpenAI unless `mode` is `mock`. The Node UI explicitly sends the selected mode. Java v6 and Python do not offer this mock provider mode.

For example, set the OpenAI key in the shell that starts the server:

```bash
export OPENAI_API_KEY="your-api-key"
```

## API examples

The latest Java, Python, and Node.js versions provide these endpoints:

| Method | Endpoint | Purpose |
| --- | --- | --- |
| GET | `/health` | Server status and endpoint list |
| GET | `/presets` | Sample prompts |
| POST | `/rag` | Send a RAG-labelled prompt |
| POST | `/codegen` | Send a code-generation prompt |
| POST | `/bug` | Send a bug-analysis prompt |
| POST | `/nl2sql` | Send a natural-language SQL prompt |
| POST | `/logs` | Send a log-summary prompt |
| POST | `/openai` | Send a prompt to OpenAI, or use Node's mock mode |
| POST | `/train` | Store demo text under an ID |
| POST | `/test` | Return stored text and the supplied input |

The health endpoint reports the server state, not model availability. Java v6's health response omits `/train` and `/test` from its list even though both routes exist.

After starting one implementation, try:

```bash
curl http://127.0.0.1:8000/health
curl http://127.0.0.1:8000/presets

curl -X POST http://127.0.0.1:8000/codegen \
  -H 'Content-Type: application/json' \
  -d '{"input":"Write a function to sort numbers"}'

curl -X POST http://127.0.0.1:8000/train \
  -H 'Content-Type: application/json' \
  -d '{"id":"faq","data":"Open 9am to 6pm."}'
curl -X POST http://127.0.0.1:8000/test \
  -H 'Content-Type: application/json' \
  -d '{"id":"faq","input":"What are the hours?"}'
```

The `/codegen` example calls Ollama in Java and Python, but returns a mock in Node. To call local Ollama from Node, send `"mode":"ollama"` in the JSON body.

## Repository layout

- [`v1/`](./v1/) and [`v2/`](./v2/) - early Java retrieval and mock code-generation examples.
- [`v3/`](./v3/) - Java examples with toy embeddings, similarity search, and mock generation endpoints.
- [`v4/`](./v4/) - Java `/ask` example connecting to Ollama or OpenAI.
- [`v5/`](./v5/) - Java provider-backed endpoints and alternate UI designs.
- [`v6/`](./v6/) - latest Java server, browser UI, and simulated training.
- [`python/`](./python/) - Python implementation and browser UI.
- [`nodejs/`](./nodejs/) - Node.js implementation, interactive demo, and tests.

Earlier Java versions have different endpoints and use port 8080; consult their source and version-specific READMEs.

## Limitations and security

The latest `/rag` routes forward prompts to a model; they do **not** implement document retrieval, indexing, or embeddings. `/train` and `/test` only store and return data in memory; they do **not** fine-tune a model, and data disappears on restart.

These are workshop demos, not production services. Java and Python allow cross-origin requests and bind to network interfaces; Node binds to loopback and rejects cross-origin requests. Provider error handling differs: Java and Python may return errors as response text, while Node reports provider failures with HTTP errors. Avoid exposing the demos or API keys to untrusted users.
