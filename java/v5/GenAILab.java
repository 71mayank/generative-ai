import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class GenAILab {
    private static final int PORT = 8000;
    private static final String OLLAMA_URL = "http://localhost:11434/api/generate";
    private static final String OLLAMA_MODEL = "llama2"; // adjust if needed
    private static final String OPENAI_API_KEY = System.getenv("OPENAI_API_KEY");

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);

        // LLM-backed endpoints
        server.createContext("/rag", new LLMHandler("rag"));
        server.createContext("/codegen", new LLMHandler("codegen"));
        server.createContext("/bug", new LLMHandler("bug"));
        server.createContext("/nl2sql", new LLMHandler("nl2sql"));
        server.createContext("/logs", new LLMHandler("logs"));

        // OpenAI proxy endpoint
        server.createContext("/openai", new OpenAIHandler());

        // Health endpoint
        server.createContext("/health", exchange -> {
            addCORS(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            String response = """
                {
                  "status": "ok",
                  "server": "GenAILab",
                  "endpoints": ["/rag", "/codegen", "/bug", "/nl2sql", "/logs", "/openai", "/presets", "/health"]
                }
                """;
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });

        // Presets endpoint
        server.createContext("/presets", exchange -> {
            addCORS(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            String response = """
                {
                  "presets": [
                    {"name": "Bug Explain", "endpoint": "bug", "prompt": "Explain this bug in detail"},
                    {"name": "NL2SQL", "endpoint": "nl2sql", "prompt": "Generate SQL for employee salaries"},
                    {"name": "Logs", "endpoint": "logs", "prompt": "Summarize these logs"},
                    {"name": "RAG", "endpoint": "rag", "prompt": "Retrieve info about AI models"},
                    {"name": "CodeGen", "endpoint": "codegen", "prompt": "Generate a Java function for sorting"}
                  ]
                }
                """;
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });

        System.out.println("🚀 GenAILab running on http://localhost:" + PORT);
        server.start();
    }

    // --- Utilities ---
    private static void addCORS(HttpExchange exchange) {
        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "POST, GET, OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
    }

    // Robustly extract the "input" field from a JSON body (handles escaped quotes/newlines)
    private static String extractInput(String body) {
        if (body == null) return "";
        body = body.trim();
        if (!body.startsWith("{")) {
            // not JSON — treat as plain text
            return body;
        }
        int idx = body.indexOf("\"input\"");
        if (idx == -1) return body;
        int colon = body.indexOf(':', idx);
        if (colon == -1) return body;
        // find the opening quote for the value
        int q = body.indexOf('"', colon);
        if (q == -1) return body;
        StringBuilder sb = new StringBuilder();
        boolean esc = false;
        for (int i = q + 1; i < body.length(); i++) {
            char c = body.charAt(i);
            if (esc) {
                switch (c) {
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    default -> sb.append(c);
                }
                esc = false;
            } else {
                if (c == '\\') {
                    esc = true;
                } else if (c == '"') {
                    break;
                } else {
                    sb.append(c);
                }
            }
        }
        return sb.toString();
    }

    // JSON-escape a string for safe inclusion in {"response":"..."}
    private static String jsonEscape(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    // Simpler
    // Simple JSON escape for workshop use
//    private static String jsonEscape(String text) {
//        if (text == null) return "";
//        return text.replace("\\", "\\\\")
//                .replace("\"", "\\\"")
//                .replace("\n", "\\n")
//                .replace("\r", "\\r")
//                .replace("\t", "\\t");
//    }
    // Try to extract a JSON field value (simple regex, DOTALL)
    private static String extractJsonField(String raw, String field) {
        if (raw == null) return null;
        Pattern p = Pattern.compile("(?s)\"" + Pattern.quote(field) + "\"\\s*:\\s*\"(.*?)\"");
        Matcher m = p.matcher(raw);
        if (m.find()) {
            return unescapeJsonString(m.group(1));
        }
        return null;
    }

    // minimal JSON-unescape for quoted strings
    private static String unescapeJsonString(String s) {
        if (s == null) return null;
        StringBuilder sb = new StringBuilder();
        boolean esc = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (esc) {
                switch (c) {
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    default -> sb.append(c);
                }
                esc = false;
            } else {
                if (c == '\\') esc = true;
                else sb.append(c);
            }
        }
        return sb.toString();
    }

    // --- LLM Handler (uses local Ollama) ---
    static class LLMHandler implements HttpHandler {
        private final String mode;

        public LLMHandler(String mode) { this.mode = mode; }

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCORS(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String userInput = extractInput(body);

            // call Ollama and get a readable text
            String raw = callOllama(userInput);
            // try common JSON fields
            String out = null;
            out = extractJsonField(raw, "response");
            if (out == null) out = extractJsonField(raw, "content");
            if (out == null) out = extractJsonField(raw, "text");
            if (out == null) out = extractJsonField(raw, "generated");
            if (out == null) out = extractJsonField(raw, "message");
            if (out == null) out = raw; // fallback to raw JSON/plaintext

            String combined = "[" + mode + "] " + out;
            String json = "{\"response\":\"" + jsonEscape(combined) + "\"}";

            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        }

        private String callOllama(String prompt) {
            HttpURLConnection conn = null;
            try {
                URL url = new URL(OLLAMA_URL);
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);

                // include stream:false to get single JSON reply
                String payload = String.format("{\"model\": \"%s\", \"prompt\": \"%s\", \"stream\": false}",
                        OLLAMA_MODEL, jsonEscape(prompt));

                try (OutputStream os = conn.getOutputStream()) {
                    os.write(payload.getBytes(StandardCharsets.UTF_8));
                }

                int rc = conn.getResponseCode();
                InputStream is = rc >= 400 ? conn.getErrorStream() : conn.getInputStream();
                if (is == null) return "⚠️ Ollama returned no content (HTTP " + rc + ")";

                try (BufferedReader in = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = in.readLine()) != null) {
                        sb.append(line).append('\n');
                    }
                    return sb.toString().trim();
                }
            } catch (Exception e) {
                return "⚠️ Ollama error: " + e.getMessage();
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
    }

    // --- OpenAI proxy handler ---
    static class OpenAIHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            addCORS(exchange);
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }

            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String userInput = extractInput(body);
            String out = callOpenAI(userInput);

            String json = "{\"response\":\"" + jsonEscape(out) + "\"}";
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        }

        private String callOpenAI(String prompt) {
            if (OPENAI_API_KEY == null || OPENAI_API_KEY.isEmpty()) {
                return "⚠️ OPENAI_API_KEY not configured";
            }
            HttpURLConnection conn = null;
            try {
                URL url = new URL("https://api.openai.com/v1/chat/completions");
                conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("Authorization", "Bearer " + OPENAI_API_KEY);
                conn.setDoOutput(true);

                // simple chat payload
                String payload = String.format("""
                    {
                      "model": "gpt-4o-mini",
                      "messages": [{"role": "user", "content": "%s"}]
                    }""", jsonEscape(prompt));

                try (OutputStream os = conn.getOutputStream()) {
                    os.write(payload.getBytes(StandardCharsets.UTF_8));
                }

                int rc = conn.getResponseCode();
                InputStream is = rc >= 400 ? conn.getErrorStream() : conn.getInputStream();
                if (is == null) return "⚠️ OpenAI returned no content (HTTP " + rc + ")";

                try (BufferedReader in = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = in.readLine()) != null) sb.append(line).append('\n');
                    String raw = sb.toString();

                    // try to extract message content
                    String content = extractJsonField(raw, "content");
                    if (content != null) return content;
                    // fallback: try "message" or full raw
                    String message = extractJsonField(raw, "message");
                    return message != null ? message : raw;
                }
            } catch (Exception e) {
                return "⚠️ OpenAI error: " + e.getMessage();
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
    }
}
