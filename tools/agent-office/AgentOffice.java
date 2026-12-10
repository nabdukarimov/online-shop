import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Agent Office — Claude Code agentlarini jonli kuzatish uchun lokal server.
 *
 * Ishga tushirish (loyiha ildizidan, JDK 21):
 *   java tools/agent-office/AgentOffice.java
 * So'ng brauzerda: http://localhost:4555
 *
 * Hook'lar (.claude/hooks/office-notify.sh) hodisalarni POST /event ga yuboradi.
 * Server ularni o'zgartirmasdan saqlaydi va brauzerga SSE (/stream) orqali uzatadi;
 * xona, holat va lentani sahifaning o'zi hisoblaydi.
 * Faqat 127.0.0.1 ga bog'lanadi — tarmoqdan kirib bo'lmaydi.
 */
public class AgentOffice {

    private static final int MAX_EVENTS = 2000;
    private static final int MAX_BODY = 512 * 1024;

    private static final Deque<String> history = new ArrayDeque<>();
    private static final List<OutputStream> clients = new CopyOnWriteArrayList<>();
    private static final AtomicLong seq = new AtomicLong();
    private static Path root;
    private static Path pageDir;

    public static void main(String[] args) throws IOException {
        int port = Integer.parseInt(System.getenv().getOrDefault("OFFICE_PORT", "4555"));
        root = Path.of(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        pageDir = root.resolve("tools/agent-office");
        if (!Files.exists(pageDir.resolve("index.html"))) {
            System.err.println("index.html topilmadi: " + pageDir + " — serverni loyiha ildizidan ishga tushiring.");
            System.exit(1);
        }

        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/event", AgentOffice::event);
        server.createContext("/stream", AgentOffice::stream);
        server.createContext("/skill", ex -> sendFile(ex, root.resolve("SKILL.md"), "text/markdown; charset=utf-8"));
        server.createContext("/", ex -> sendFile(ex, pageDir.resolve("index.html"), "text/html; charset=utf-8"));
        server.start();
        System.out.println("Agent Office: http://localhost:" + port + "   (loyiha: " + root + ")");
    }

    /** POST /event?agent=backend-dev&kind=tool|block  — tana: hook'ning JSON kirishi. */
    private static void event(HttpExchange ex) throws IOException {
        if (!"POST".equals(ex.getRequestMethod())) {
            reply(ex, 405, "faqat POST");
            return;
        }
        byte[] body = ex.getRequestBody().readNBytes(MAX_BODY);
        String json = new String(body, StandardCharsets.UTF_8).replace('\r', ' ').replace('\n', ' ').trim();
        if (!json.startsWith("{")) {
            reply(ex, 400, "JSON obyekt kutilgan");
            return;
        }
        String agent = param(ex, "agent", "auto");
        String kind = param(ex, "kind", "hook");
        String line = "{\"id\":" + seq.incrementAndGet()
                + ",\"at\":" + System.currentTimeMillis()
                + ",\"agent\":\"" + agent + "\""
                + ",\"kind\":\"" + kind + "\""
                + ",\"data\":" + json + "}";
        synchronized (history) {
            history.addLast(line);
            while (history.size() > MAX_EVENTS) history.removeFirst();
        }
        broadcast(line);
        reply(ex, 204, "");
    }

    /** GET /stream — Server-Sent Events: avval tarix, keyin yangi hodisalar. */
    private static void stream(HttpExchange ex) throws IOException {
        ex.getResponseHeaders().set("Content-Type", "text/event-stream; charset=utf-8");
        ex.getResponseHeaders().set("Cache-Control", "no-cache");
        ex.sendResponseHeaders(200, 0);
        OutputStream out = ex.getResponseBody();
        List<String> snapshot;
        synchronized (history) {
            snapshot = new ArrayList<>(history);
        }
        try {
            for (String line : snapshot) write(out, line);
            clients.add(out);
            // Ulanish ochiq turadi; har 15 s da "ping" — uzilgan klientni aniqlash uchun.
            while (true) {
                Thread.sleep(15_000);
                synchronized (out) {
                    out.write(": ping\n\n".getBytes(StandardCharsets.UTF_8));
                    out.flush();
                }
            }
        } catch (IOException | InterruptedException e) {
            clients.remove(out);
            ex.close();
        }
    }

    private static void broadcast(String line) {
        for (OutputStream out : clients) {
            try {
                write(out, line);
            } catch (IOException e) {
                clients.remove(out);
            }
        }
    }

    private static void write(OutputStream out, String line) throws IOException {
        synchronized (out) {
            out.write(("data: " + line + "\n\n").getBytes(StandardCharsets.UTF_8));
            out.flush();
        }
    }

    private static void sendFile(HttpExchange ex, Path file, String type) throws IOException {
        if (!"/".equals(ex.getRequestURI().getPath()) && !ex.getRequestURI().getPath().equals("/skill")) {
            reply(ex, 404, "topilmadi");
            return;
        }
        byte[] bytes = Files.exists(file) ? Files.readAllBytes(file) : new byte[0];
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(200, bytes.length == 0 ? -1 : bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static String param(HttpExchange ex, String name, String fallback) {
        String q = ex.getRequestURI().getRawQuery();
        if (q == null) return fallback;
        for (String pair : q.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2 && kv[0].equals(name) && kv[1].matches("[a-z0-9_-]{1,40}")) return kv[1];
        }
        return fallback;
    }

    private static void reply(HttpExchange ex, int status, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }
}
