package uz.shop.bot.support;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/** Soxta HTTP server (backend yoki Telegram o'rnida). Barcha so'rovlar yozib boriladi. */
public class FakeServer implements AutoCloseable {

    public record Req(String method, String path, String query, String body, Map<String, String> headers) { }

    public record Resp(int status, String body, Map<String, String> headers) {
        public static Resp ok(String body) {
            return new Resp(200, body, Map.of());
        }
        public static Resp status(int status, String body) {
            return new Resp(status, body, Map.of());
        }
        public static Resp status(int status, String body, Map<String, String> headers) {
            return new Resp(status, body, headers);
        }
    }

    public final List<Req> requests = new CopyOnWriteArrayList<>();
    private final HttpServer server;
    private volatile Function<Req, Resp> handler = r -> Resp.ok("{}");

    public FakeServer() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        server.createContext("/", ex -> {
            String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            Map<String, String> h = new java.util.HashMap<>();
            ex.getRequestHeaders().forEach((k, v) -> h.put(k.toLowerCase(), v.get(0)));
            Req req = new Req(ex.getRequestMethod(), ex.getRequestURI().getPath(),
                    ex.getRequestURI().getQuery(), body, h);
            requests.add(req);
            Resp resp = handler.apply(req);
            byte[] out = resp.body().getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            resp.headers().forEach((k, v) -> ex.getResponseHeaders().add(k, v));
            ex.sendResponseHeaders(resp.status(), out.length == 0 ? -1 : out.length);
            if (out.length > 0) {
                ex.getResponseBody().write(out);
            }
            ex.close();
        });
        server.start();
    }

    public FakeServer handler(Function<Req, Resp> h) {
        this.handler = h;
        return this;
    }

    public String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public List<Req> pathRequests(String pathPrefix) {
        return requests.stream().filter(r -> r.path().startsWith(pathPrefix)).toList();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
