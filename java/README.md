# GenAI Lab - Java

A progressive Java-based Generative AI workshop repository. The latest implementation, [`v6`](./v6), provides a dependency-free HTTP API for RAG, code generation, bug analysis, NL-to-SQL, log summarization, local Ollama models, OpenAI, and a small browser UI.

The repository also contains earlier lab iterations (`v1` through `v5`) that demonstrate how the project grew from simple mock responses into provider-backed endpoints.

## Latest implementation

The `v6` lab runs from [v6/GenAILab.java](./v6/GenAILab.java) on port `8000`.

It exposes:

| Endpoint | Method | Purpose |
| --- | --- | --- |
| `/health` | `GET` | Reports server status and available endpoints |
| `/presets` | `GET` | Lists example prompts for the browser UI |
| `/rag` | `POST` | RAG-style prompt handling through Ollama |
| `/codegen` | `POST` | Sends code-generation prompts to Ollama |
| `/bug` | `POST` | Sends bug or exception text to Ollama for analysis |
| `/nl2sql` | `POST` | Sends a natural-language database request to Ollama |
| `/logs` | `POST` | Sends log text to Ollama for summarization |
| `/openai` | `POST` | Sends a prompt to OpenAI using `gpt-4o-mini` |
| `/train` | `POST` | Stores demo training text by ID in memory |
| `/test` | `POST` | Retrieves and combines stored demo text with a test prompt |

All endpoints accept CORS requests and support `OPTIONS` preflight requests.

## Repository layout

- `v6/` - latest Java server and browser UI
- `v5/` - OpenAI/Ollama integration and alternate UI designs
- `v1/` through `v4/` - earlier lab versions and feature iterations
- `documentation/` - implementation notes, framework references, and supporting material
- `index.html` - top-level PACE-R Tech portfolio page
- `Script.js` - JavaScript used by the portfolio page

Compiled `.class` files are included alongside several Java sources for workshop use.

## Requirements

- Java 17 or newer for `v6` (text blocks and modern switch syntax are used)
- [Ollama](https://ollama.com/) for local model requests
- An OpenAI API key only when using `/openai`

The Ollama integration uses:

- URL: `http://localhost:11434/api/generate`
- Model: `llama2`
- Non-streaming mode

Pull or install a compatible model before starting the lab:

```bash
ollama pull llama2
ollama serve
```

## Run the lab

From the repository root:

```bash
cd v6
javac GenAILab.java
java GenAILab
```

The API will be available at `http://localhost:8000`.

Open `v6/index.html` directly in a browser. The UI sends requests to `http://localhost:8000`.

For OpenAI requests, set the key before starting Java:

```bash
export OPENAI_API_KEY="your-api-key"
cd v6
javac GenAILab.java
java GenAILab
```

Never commit API keys or include them in the browser UI.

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
  -d '{"input":"Write a Java method that sorts a list of strings"}'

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
  -d '{"id":"faq","data":"If asked about office hours: We are open 9am to 6pm, Monday to Friday."}'

curl -X POST http://localhost:8000/test \
  -H "Content-Type: application/json" \
  -d '{"id":"faq","input":"What are your office hours?"}'
```

The `/train` and `/test` routes are demonstrations only: datasets are stored in a Java `HashMap` and disappear when the server restarts. They do not fine-tune or update a model.

## Browser UI

[v6/index.html](./v6/index.html) includes:

- Chat and RAG-style panels
- Demo training and test panels
- A server health check
- Example prompt buttons
- A provider selector

The provider selector is currently a UI control: the Ollama-backed `/rag`, `/codegen`, `/bug`, `/nl2sql`, and `/logs` routes call Ollama directly, while `/openai` must be called explicitly.

## Implementation notes

- Uses only Java SE and the JDK HTTP server; no external Java framework or JSON library is required.
- JSON requests and responses are built and parsed with small string helpers.
- Ollama and OpenAI errors are converted into readable response text.
- Server responses include permissive CORS headers for local browser use.

## Educational use

This repository is designed as a progressively built GenAI lab. It demonstrates core concepts such as prompt routing, retrieval-style interactions, provider integration, endpoint design, and simple in-memory training simulations.
