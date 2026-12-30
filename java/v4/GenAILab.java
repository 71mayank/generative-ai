import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class GenAILab {
    private static final String OPENAI_API_KEY = System.getenv("OPENAI_API_KEY");
    private static final String OPENAI_URL = "https://api.openai.com/v1/chat/completions";
    private static final String OLLAMA_URL = "http://localhost:11434/api/generate";

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.createContext("/ask", new AskHandler());
        server.setExecutor(null);
        server.start();
        System.out.println("GenAI Lab running at http://localhost:8080/");
    }

    // --- Handler for /ask?q=question&engine=openai|ollama ---
    static class AskHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            String q = getParam(ex, "q", "Hello GenAI!");
            String engine = getParam(ex, "engine", "openai"); // choose engine
            String resp;
            try {
                if ("ollama".equals(engine)) {
                    resp = callOllama(q);
                } else {
                    resp = callOpenAI(q);
                }
            } catch (Exception e) {
                resp = "Error calling LLM: " + e.getMessage();
            }
            send(ex, resp);
        }
    }

    // --- OpenAI ---
    private static String callOpenAI(String prompt) throws IOException {
        URL url = new URL(OPENAI_URL);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setRequestProperty("Authorization", "Bearer " + OPENAI_API_KEY);
        conn.setDoOutput(true);

        String body = """
        {
          "model": "gpt-4o-mini",
          "messages": [
            {"role":"system","content":"You are a helpful assistant."},
            {"role":"user","content": "%s"}
          ]
        }
        """.formatted(prompt);

        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.getBytes(StandardCharsets.UTF_8));
        }

        StringBuilder resp = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
            String line;
            while ((line = br.readLine()) != null) resp.append(line);
        }

        // Extract just the text (simple parsing, no JSON lib)
        String raw = resp.toString();
        int idx = raw.indexOf("\"content\":\"");
        if (idx != -1) {
            int end = raw.indexOf("\"", idx + 11);
            return raw.substring(idx + 11, end).replace("\\n", "\n");
        }
        return raw;
    }

    // --- Ollama ---
    private static String callOllama(String prompt) throws IOException {
        URL url = new URL(OLLAMA_URL);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setDoOutput(true);

        String body = """
        {"model":"llama3.1","prompt":"%s"}
        """.formatted(prompt);

        try (OutputStream os = conn.getOutputStream()) {
            os.write(body.getBytes(StandardCharsets.UTF_8));
        }

        StringBuilder resp = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
            String line;
            while ((line = br.readLine()) != null) resp.append(line);
        }

        // Ollama streams JSON objects line by line, extract "response"
        String raw = resp.toString();
        int idx = raw.lastIndexOf("\"response\":\"");
        if (idx != -1) {
            int end = raw.indexOf("\"", idx + 12);
            return raw.substring(idx + 12, end).replace("\\n", "\n");
        }
        return raw;
    }

    // --- Helpers ---
    private static void send(HttpExchange ex, String body) throws IOException {
        byte[] bytes = body.getBytes();
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String getParam(HttpExchange ex, String key, String def) {
        String q = ex.getRequestURI().getQuery();
        if (q != null) {
            for (String param : q.split("&")) {
                String[] kv = param.split("=");
                if (kv.length == 2 && kv[0].equals(key)) return URLDecoder.decode(kv[1], StandardCharsets.UTF_8);
            }
        }
        return def;
    }
}
