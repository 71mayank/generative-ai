merge the real LLM integration into the extended Java GenAI Lab.
That means:

The toy embedding + similarity search stays in place for /rag, but now the answer is composed by the LLM (OpenAI or Ollama).

/codegen → forwards the spec to the LLM instead of returning a hardcoded snippet.

/bug → sends the error log to the LLM for explanation.

/nl2sql → prompts the LLM to produce SQL.

/logs → asks the LLM for a summary.

We’ll keep fallback mock answers in case no API key / Ollama service is available.