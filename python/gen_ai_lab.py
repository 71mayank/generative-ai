#!/usr/bin/env python3

import json
import os
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen


HOST = "0.0.0.0"
PORT = 8000
OLLAMA_URL = "http://localhost:11434/api/generate"
OLLAMA_MODEL = "llama2"
OPENAI_URL = "https://api.openai.com/v1/chat/completions"
OPENAI_MODEL = "gpt-4o-mini"
OPENAI_API_KEY = os.getenv("OPENAI_API_KEY")

training_data = {}

PRESETS = [
    {"name": "Bug Explain", "endpoint": "bug", "prompt": "Explain this bug in detail"},
    {"name": "NL2SQL", "endpoint": "nl2sql", "prompt": "Generate SQL for employee salaries"},
    {"name": "Logs", "endpoint": "logs", "prompt": "Summarize these logs"},
    {"name": "RAG", "endpoint": "rag", "prompt": "Retrieve info about AI models"},
    {"name": "CodeGen", "endpoint": "codegen", "prompt": "Generate a Python function for sorting"},
    {"name": "Train Dataset", "endpoint": "train", "prompt": "Train Example Dataset"},
    {"name": "Test Dataset", "endpoint": "test", "prompt": "Test Trained Dataset"},
]


def read_json(body):
    if not body:
        return {}
    try:
        value = json.loads(body.decode("utf-8"))
        return value if isinstance(value, dict) else {}
    except (UnicodeDecodeError, json.JSONDecodeError):
        return {}


def extract_input(payload):
    if "input" in payload:
        return str(payload["input"])
    return ""


def call_ollama(prompt):
    payload = json.dumps(
        {"model": OLLAMA_MODEL, "prompt": prompt, "stream": False},
        ensure_ascii=False,
    ).encode("utf-8")
    request = Request(
        OLLAMA_URL,
        data=payload,
        headers={"Content-Type": "application/json"},
        method="POST",
    )

    try:
        with urlopen(request, timeout=120) as response:
            raw = response.read().decode("utf-8")
        result = json.loads(raw)
        for field in ("response", "content", "text", "generated", "message"):
            if field in result:
                value = result[field]
                if isinstance(value, dict):
                    value = value.get("content")
                if isinstance(value, str):
                    return value
        return raw
    except HTTPError as error:
        detail = error.read().decode("utf-8", errors="replace")
        return f"Ollama HTTP error {error.code}: {detail}"
    except (URLError, TimeoutError) as error:
        return f"Ollama error: {error}"
    except json.JSONDecodeError as error:
        return f"Ollama returned invalid JSON: {error}"


def call_openai(prompt):
    if not OPENAI_API_KEY:
        return "OPENAI_API_KEY not configured"

    payload = json.dumps(
        {
            "model": OPENAI_MODEL,
            "messages": [{"role": "user", "content": prompt}],
        },
        ensure_ascii=False,
    ).encode("utf-8")
    request = Request(
        OPENAI_URL,
        data=payload,
        headers={
            "Content-Type": "application/json",
            "Authorization": f"Bearer {OPENAI_API_KEY}",
        },
        method="POST",
    )

    try:
        with urlopen(request, timeout=120) as response:
            raw = response.read().decode("utf-8")
        result = json.loads(raw)
        choices = result.get("choices")
        if choices:
            message = choices[0].get("message", {})
            content = message.get("content")
            if content:
                return content
        return raw
    except HTTPError as error:
        detail = error.read().decode("utf-8", errors="replace")
        return f"OpenAI HTTP error {error.code}: {detail}"
    except (URLError, TimeoutError) as error:
        return f"OpenAI error: {error}"
    except json.JSONDecodeError as error:
        return f"OpenAI returned invalid JSON: {error}"


class GenAILabHandler(BaseHTTPRequestHandler):
    server_version = "GenAILabPython/1.0"

    def log_message(self, format_string, *args):
        print(f"{self.address_string()} - {format_string % args}")

    def add_cors(self):
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
        self.send_header("Access-Control-Allow-Headers", "Content-Type")

    def send_json(self, status, payload):
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.add_cors()
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def send_html(self):
        index = Path(__file__).with_name("index.html")
        body = index.read_bytes()
        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.add_cors()
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def send_empty_head(self):
        self.send_response(200)
        self.send_header("Content-Length", "0")
        self.add_cors()
        self.end_headers()

    def read_request_body(self):
        length = int(self.headers.get("Content-Length", "0"))
        return self.rfile.read(length) if length else b""

    def do_OPTIONS(self):
        self.send_response(204)
        self.add_cors()
        self.send_header("Content-Length", "0")
        self.end_headers()

    def do_GET(self):
        if self.path == "/" or self.path == "/index.html":
            self.send_html()
        elif self.path == "/health":
            self.send_json(
                200,
                {
                    "status": "ok",
                    "server": "GenAILab",
                    "endpoints": [
                        "/rag",
                        "/codegen",
                        "/bug",
                        "/nl2sql",
                        "/logs",
                        "/openai",
                        "/presets",
                        "/health",
                        "/train",
                        "/test",
                    ],
                },
            )
        elif self.path == "/presets":
            self.send_json(200, {"presets": PRESETS})
        else:
            self.send_json(404, {"error": "Not found"})

    def do_HEAD(self):
        self.send_empty_head()

    def do_POST(self):
        payload = read_json(self.read_request_body())

        if self.path in ("/rag", "/codegen", "/bug", "/nl2sql", "/logs"):
            prompt = extract_input(payload)
            if not prompt:
                if self.path == "/logs":
                    prompt = ""
                else:
                    self.send_json(400, {"error": "Missing input"})
                    return
            mode = self.path.lstrip("/")
            result = call_ollama(prompt)
            self.send_json(200, {"response": f"[{mode}] {result}"})
        elif self.path == "/openai":
            prompt = extract_input(payload)
            if not prompt:
                self.send_json(400, {"error": "Missing input"})
                return
            self.send_json(200, {"response": call_openai(prompt)})
        elif self.path == "/train":
            dataset_id = str(payload.get("id", "")).strip()
            data = str(payload.get("data", "")).strip()
            if not dataset_id or not data:
                self.send_json(400, {"error": "Missing id or data"})
                return
            training_data[dataset_id] = data
            self.send_json(200, {"status": "trained", "id": dataset_id})
        elif self.path == "/test":
            dataset_id = str(payload.get("id", "")).strip()
            user_input = str(payload.get("input", "")).strip()
            if not dataset_id or not user_input:
                self.send_json(400, {"error": "Missing id or input"})
                return
            trained_data = training_data.get(dataset_id)
            if trained_data is None:
                self.send_json(
                    404,
                    {"error": f"No training found for id: {dataset_id}"},
                )
                return
            response = (
                f"Based on training ({dataset_id}):\n"
                f"{trained_data}\n\n"
                f"Your input: {user_input}"
            )
            self.send_json(200, {"response": response})
        else:
            self.send_json(404, {"error": "Not found"})


def main():
    server = ThreadingHTTPServer((HOST, PORT), GenAILabHandler)
    print(f"GenAILab running on http://localhost:{PORT}")
    server.serve_forever()


if __name__ == "__main__":
    main()
