package v5;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class GenAILabBackup {
    private static final int PORT = 8000;
    private static final String OLLAMA_URL = "http://localhost:11434/api/generate";
    private static final String MODEL = "llama2"; // check with `ollama list`

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);

        server.createContext("/rag", new LLMHandler("RAG retrieval and reasoning"));
        server.createContext("/codegen", new LLMHandler("Generate code from natural language"));
        server.createContext("/bug", new LLMHandler("Explain and fix bugs"));
        server.createContext("/nl2sql", new LLMHandler("Translate natural language to SQL"));
        server.createContext("/logs", new LLMHandler("Summarize logs and detect anomalies"));

        server.setExecutor(null);
        server.start();
        System.out.println("✅ GenAI Lab server running on http://localhost:" + PORT);
    }

    static class LLMHandler implements HttpHandler {
        private final String systemInstruction;

        LLMHandler(String systemInstruction) {
            this.systemInstruction = systemInstruction;
        }

        @Override
        public void handle(HttpExchange exchange) throws IOException {
            // --- CORS headers ---
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "POST, GET, OPTIONS");
            exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");

            // Handle preflight OPTIONS request
            if ("OPTIONS".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }

            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(405, -1); // Method Not Allowed
                return;
            }

            // --- Read JSON body ---
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            String userInput = extractInput(body);

            // --- Call Ollama ---
            String response = callOllama(userInput);

            // --- Send response ---
            byte[] respBytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=utf-8");
            exchange.sendResponseHeaders(200, respBytes.length);
            exchange.getResponseBody().write(respBytes);
            exchange.close();
        }

        // Simple JSON extractor (no external libs, lightweight)
        private String extractInput(String body) {
            body = body.trim();
            if (body.startsWith("{") && body.contains("\"input\"")) {
                return body.replaceAll(".*\"input\"\\s*:\\s*\"(.*?)\".*", "$1");
            }
            return body; // fallback if plain text
        }

        private String callOllama(String userInput) {
            try {
                URL url = new URL(OLLAMA_URL);
                HttpURLConnection con = (HttpURLConnection) url.openConnection();
                con.setRequestMethod("POST");
                con.setRequestProperty("Content-Type", "application/json");
                con.setDoOutput(true);

                String payload = String.format(
                        "{ \"model\": \"%s\", \"prompt\": \"%s\\nTask: %s\", \"stream\": false }",
                        MODEL,
                        userInput.replace("\"", "\\\""),
                        systemInstruction
                );

                try (OutputStream os = con.getOutputStream()) {
                    os.write(payload.getBytes(StandardCharsets.UTF_8));
                }

                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(con.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        sb.append(line);
                    }
                }

                return sb.toString();

            } catch (Exception e) {
                return "{ \"error\": \"LLM call failed: " + e.getMessage() + "\" }";
            }
        }
    }

}
