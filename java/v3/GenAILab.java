import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import java.io.*;
import java.net.InetSocketAddress;
import java.util.*;
import java.util.stream.Collectors;

public class GenAILab {
    private static final Map<String, String> docs = new HashMap<>();
    private static final Map<String, double[]> embeddings = new HashMap<>();
    private static final Set<String> vocab = new HashSet<>();

    public static void main(String[] args) throws Exception {
        // Seed documents
        docs.put("doc1", "Generative AI creates new content like text, code, and images.");
        docs.put("doc2", "Retrieval Augmented Generation (RAG) mixes LLM output with real data.");
        docs.put("doc3", "Code generation helps engineers write boilerplate quickly.");
        docs.put("doc4", "Bug fixing explains stack traces and suggests possible solutions.");
        docs.put("doc5", "SQL generation allows natural language queries to become database queries.");
        docs.put("doc6", "Logs can be summarized by AI to detect errors and anomalies quickly.");

        // Build vocab and embeddings
        buildEmbeddings();

        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.createContext("/", ex -> {
            String resp = """
                GenAI Lab Endpoints:
                /rag?q=question      -> Retrieve & answer with toy embeddings
                /codegen?spec=desc   -> Generate mock code
                /bug?log=trace       -> Explain bug from logs
                /nl2sql?q=question   -> NL to SQL mock
                /logs?s=text         -> Summarize logs
                """;
            send(ex, resp);
        });

        server.createContext("/rag", new RagHandler());
        server.createContext("/codegen", new CodeGenHandler());
        server.createContext("/bug", new BugHandler());
        server.createContext("/nl2sql", new NL2SQLHandler());
        server.createContext("/logs", new LogsHandler());

        server.setExecutor(null);
        server.start();
        System.out.println("GenAI Lab running at http://localhost:8080/");
    }

    // --- Handlers ---
    static class RagHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            String query = getParam(ex, "q", "What is GenAI?");
            double[] qvec = embed(query);
            String bestDoc = docs.entrySet().stream()
                    .max(Comparator.comparingDouble(e ->
                            cosine(qvec, embeddings.get(e.getKey()))
                    ))
                    .map(Map.Entry::getValue)
                    .orElse("No relevant document found.");
            String resp = "[MOCK LLM] Q=" + query + "\nBest Match: " + bestDoc;
            send(ex, resp);
        }
    }

    static class CodeGenHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            String spec = getParam(ex, "spec", "hello world printer");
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

    static class BugHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            String log = getParam(ex, "log", "NullPointerException at line 10");
            String resp = "[MOCK LLM] Analyzing log: " + log +
                    "\nLikely Cause: Null value dereference. Suggestion: Add null check.";
            send(ex, resp);
        }
    }

    static class NL2SQLHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            String q = getParam(ex, "q", "Show all users");
            String sql = switch (q.toLowerCase()) {
                case "show all users" -> "SELECT * FROM users;";
                case "count orders" -> "SELECT COUNT(*) FROM orders;";
                default -> "-- MOCK SQL: interpret query: " + q;
            };
            send(ex, sql);
        }
    }

    static class LogsHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            String s = getParam(ex, "s", "Error: Disk full at 12:00\nWarning: High memory usage");
            String summary = "[MOCK LLM] Summary: Found " +
                    (s.toLowerCase().contains("error") ? "an error" : "no critical error") +
                    " and possible warnings.";
            send(ex, summary);
        }
    }

    // --- Embedding Utils ---
    private static void buildEmbeddings() {
        // Build vocabulary
        for (String text : docs.values()) {
            for (String word : text.toLowerCase().split("\\W+")) {
                if (!word.isBlank()) vocab.add(word);
            }
        }
        // Build embeddings (bag-of-words counts normalized)
        for (var entry : docs.entrySet()) {
            embeddings.put(entry.getKey(), embed(entry.getValue()));
        }
    }

    private static double[] embed(String text) {
        double[] vec = new double[vocab.size()];
        List<String> words = Arrays.asList(text.toLowerCase().split("\\W+"));
        List<String> vocabList = vocab.stream().sorted().toList();
        for (int i = 0; i < vocabList.size(); i++) {
            vec[i] = Collections.frequency(words, vocabList.get(i));
        }
        return normalize(vec);
    }

    private static double[] normalize(double[] v) {
        double norm = 0.0;
        for (double x : v) norm += x * x;
        norm = Math.sqrt(norm);
        if (norm == 0) return v;
        double[] res = new double[v.length];
        for (int i = 0; i < v.length; i++) res[i] = v[i] / norm;
        return res;
    }

    private static double cosine(double[] a, double[] b) {
        double dot = 0.0;
        for (int i = 0; i < a.length; i++) dot += a[i] * b[i];
        return dot;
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
                if (kv.length == 2 && kv[0].equals(key)) return kv[1];
            }
        }
        return def;
    }
}
