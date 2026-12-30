import com.sun.net.httpserver.*;
import java.io.*;
import java.net.InetSocketAddress;
import java.util.*;

public class GenAILab {
    static Map<String,String> docs = new HashMap<>();

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.createContext("/rag", new RagHandler());
        server.setExecutor(null);
        server.start();
        System.out.println("GenAI Lab running on http://localhost:8080");
    }

    static class RagHandler implements HttpHandler {
        public void handle(HttpExchange ex) throws IOException {
            String query = "What is GenAI?";
            String mockAnswer = "[MOCK LLM] GenAI creates new content. Sources=[doc1]";
            byte[] resp = mockAnswer.getBytes();
            ex.sendResponseHeaders(200, resp.length);
            ex.getResponseBody().write(resp);
            ex.close();
        }
    }
}
