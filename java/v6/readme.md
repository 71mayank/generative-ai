Total Endpoints
/health, /status, /provider, /presets, /rag, /codegen, /bug, /nl2sql, /logs, /explain, /train, /test

Added Train and Test Endpoints

Train Request
curl -X POST http://localhost:8000/train \
-H "Content-Type: application/json" \
-d '{"id":"support-bot","data":"If user asks about password reset, answer: Go to Settings > Reset Password."}'

Train Response
{"status":"trained","id":"support-bot"}%

Test Request
curl -X POST http://localhost:8000/test \
-H "Content-Type: application/json" \
-d '{"id":"support-bot","input":"How do I reset my password?"}'

Test Response
{"response":"Based on training (support-bot):\nIf user asks about password reset, answer: Go to Settings > Reset Password.\n\nYour input: How do I reset my password?"}%



Train and Test
curl -X POST http://localhost:8000/train \
-H "Content-Type: application/json" \
-d '{"id":"faq","data":"If asked about office hours: We are open 9am to 6pm, Monday to Friday."}'

Test
curl -X POST http://localhost:8000/test \
-H "Content-Type: application/json" \
-d '{"id":"faq","input":"What are your office hours?"}'





a full GenAILab.java file with all the features we’ve been iterating on:

Endpoints: /health, /status, /provider, /presets, /rag, /codegen, /bug, /nl2sql, /logs, /explain

Dynamic provider selection (Ollama or OpenAI)

Lightweight + clear for students


no external dependency (no org.json, no extra libs). Just pure Java SE with string building and maps.

Here’s a self-contained GenAILab.java that keeps all the endpoints (
/health, /status, /provider, /presets, /rag, /codegen, /bug, /nl2sql, /logs, /explain) but uses manual JSON building instead of org.json.



