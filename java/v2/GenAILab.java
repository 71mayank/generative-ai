import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.*;

// Minimal no-framework GenAI demo stack
public class GenAILab {
    // Toy in-memory document store (like a tiny "vector DB")
    private static final Map<String, String> docs = new HashMap<>();

    public static void main(String[] args) throws Exception {
        // Seed with some sample docs
        docs.put("doc1", "Generative AI creates new content like text, code, and images.");
        docs.put("doc2", "Retrieval Augmented Generation (RAG) mixes LLM output with real data.");
        docs.put("doc3", "Code generation helps engineers write boilerplate quickly.");

        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);

        server.createContext("/", ex -> {
            String resp = """
                GenAI Lab Endpoints:
                /rag?q=question   -> Retrieve & answer from toy docs
                /codegen?spec=desc -> Generate code mock from description
                """;
            send(ex, resp);
        });

        server.createContext("/rag", new RagHandler());
        server.createContext("/codegen", new CodeGenHandler());

        server.setExecutor(null);
        server.start();
        System.out.println("GenAI Lab running at http://localhost:8080/");
    }

    // --- Handlers ---
    static class RagHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            String query = getQueryParam(ex.getRequestURI().getQuery(), "q");
            if (query == null) query = "What is GenAI?";

            // Naive "retrieval": pick doc containing any query word
            String answer = "[MOCK LLM] Based on docs: ";
            for (var entry : docs.entrySet()) {
                if (entry.getValue().toLowerCase().contains(query.toLowerCase())) {
                    answer += entry.getValue();
                }
            }
            send(ex, answer);
        }
    }

    static class CodeGenHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            String spec = getQueryParam(ex.getRequestURI().getQuery(), "spec");
            if (spec == null) spec = "hello world printer";

            // Mock "AI" code generator
            String code = """
                // Auto-generated code for: %s
                public class Demo {
                    public static void main(String[] args) {
                        System.out.println("Hello, GenAI World!");
                    }
                }
                """.formatted(spec);
            send(ex, code);
        }
    }

    // --- Helpers ---
    private static void send(HttpExchange ex, String body) throws IOException {
        byte[] bytes = body.getBytes();
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String getQueryParam(String query, String key) {
        if (query == null) return null;
        for (String param : query.split("&")) {
            String[] kv = param.split("=");
            if (kv.length == 2 && kv[0].equals(key)) return kv[1];
        }
        return null;
    }
}
