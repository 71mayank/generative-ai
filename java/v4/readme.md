swap the Mock LLM with a real API call (e.g., OpenAI or Ollama) inside Java, while still keeping everything lightweight

let’s keep the Java skeleton lightweight but replace the mock LLM responses with real API calls.
We’ll stick to Java SE only (no external frameworks like Spring).

Options

OpenAI API (cloud)

Requires an API key (OPENAI_API_KEY).

Works via HttpURLConnection.

Model: gpt-4o-mini, gpt-4o, etc.

Ollama (local)

Runs a local model (ollama run llama3.1) on your machine.

Call http://localhost:11434/api/generate.

No cloud dependency


