# GenAI Lab - Python

A dependency-free Python implementation of the latest `v6` Java GenAI Lab. It provides a local HTTP API, an Ollama-backed prompt router, an OpenAI proxy, in-memory demo datasets, and a browser UI.

## Requirements

- Python 3.9 or newer
- [Ollama](https://ollama.com/) for local model requests
- An OpenAI API key only when using `/openai`

No third-party Python packages are required. The server uses `http.server`, `urllib`, `json`, and `ThreadingHTTPServer` from the standard library.

The Ollama integration uses:

- URL: `http://localhost:11434/api/generate`
- Model: `llama2`
- Non-streaming responses

## Start Ollama

```bash
ollama pull llama2
ollama serve
```

## Run the server

From the repository root:

```bash
python3 python/gen_ai_lab.py
```

The server listens on `http://localhost:8000`. Open `http://localhost:8000/` for the browser UI.

To enable `/openai`, set the environment variable before starting the server:

```bash
export OPENAI_API_KEY="your-api-key"
python3 python/gen_ai_lab.py
```

Never commit API keys or add them to `index.html`.

## API endpoints

| Endpoint | Method | Purpose |
| --- | --- | --- |
| `/` | `GET` | Serves the browser UI |
| `/health` | `GET` | Reports server status and endpoints |
| `/presets` | `GET` | Lists example prompts |
| `/rag` | `POST` | Sends a prompt to Ollama with a RAG label |
| `/codegen` | `POST` | Sends a code-generation prompt to Ollama |
| `/bug` | `POST` | Sends bug or exception text to Ollama |
| `/nl2sql` | `POST` | Sends a natural-language SQL request to Ollama |
| `/logs` | `POST` | Sends log text to Ollama for summarization |
| `/openai` | `POST` | Sends a prompt to OpenAI using `gpt-4o-mini` |
| `/train` | `POST` | Stores demo data in memory by ID |
| `/test` | `POST` | Retrieves demo data and combines it with a test input |

All endpoints support CORS and `OPTIONS` preflight requests.

## Example requests

### Health and presets

```bash
curl http://localhost:8000/health
curl http://localhost:8000/presets
```

### Ollama-backed endpoints

```bash
curl -X POST http://localhost:8000/rag \
  -H "Content-Type: application/json" \
  -d '{"input":"Explain retrieval-augmented generation"}'

curl -X POST http://localhost:8000/codegen \
  -H "Content-Type: application/json" \
  -d '{"input":"Write a Python function that sorts a list"}'

curl -X POST http://localhost:8000/bug \
  -H "Content-Type: application/json" \
  -d '{"input":"NullPointerException at UserService.java:42"}'

curl -X POST http://localhost:8000/nl2sql \
  -H "Content-Type: application/json" \
  -d '{"input":"Get the average salary by department"}'

curl -X POST http://localhost:8000/logs \
  -H "Content-Type: application/json" \
  -d '{"input":"ERROR Disk full; WARN retrying job; INFO backup stopped"}'
```

### OpenAI proxy

```bash
curl -X POST http://localhost:8000/openai \
  -H "Content-Type: application/json" \
  -d '{"input":"Explain embeddings in simple terms"}'
```

### In-memory demo training

```bash
curl -X POST http://localhost:8000/train \
  -H "Content-Type: application/json" \
  -d '{"id":"faq","data":"We are open 9am to 6pm, Monday to Friday."}'

curl -X POST http://localhost:8000/test \
  -H "Content-Type: application/json" \
  -d '{"id":"faq","input":"What are your office hours?"}'
```

The `/train` and `/test` endpoints are demonstrations. Datasets live in a Python dictionary and are cleared when the server stops. They do not fine-tune or update a model.

## Implementation details

- `gen_ai_lab.py` defines the HTTP server, routes, provider calls, and CORS behavior.
- `index.html` provides the local browser interface for chat, RAG, OpenAI, and demo training.
- Ollama and OpenAI errors are returned as readable response text.
- Provider responses are wrapped in JSON using the `response` field.
