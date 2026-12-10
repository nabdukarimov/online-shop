package uz.shop.order;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import uz.shop.support.IntegrationTest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Bir vaqtdagi so'rovlar — haqiqiy Tomcat (RANDOM_PORT) va haqiqiy HTTP: har so'rov o'z oqimida,
 * o'z tranzaksiyasida. CountDownLatch hamma oqimni bitta "start" signalida bir vaqtda qo'yib yuboradi.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OrderConcurrencyIntegrationTest extends IntegrationTest {

    @LocalServerPort
    int port;

    private final HttpClient http = HttpClient.newHttpClient();

    /** Oxirgi 1 dona: ikki xaridor bir vaqtda — aniq bittasi 201, bittasi 409, qoldiq 0. */
    @RepeatedTest(5)
    void lastItemIsSoldOnlyOnce() throws Exception {
        long product = createProduct("Oxirgi iPhone", 100L, 1);
        List<String> tokens = customersWithItemInCart(2, product);

        List<Integer> statuses = runConcurrently(tokens.stream()
                .map(t -> (Callable<Integer>) () -> post("/api/orders", t, toJson(ORDER_FORM)))
                .toList());

        assertThat(statuses).containsExactlyInAnyOrder(201, 409);
        assertThat(stockOf(product)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM orders", Long.class)).isEqualTo(1);
    }

    /** 10 xaridor, qoldiq 3 — aniq 3 ta buyurtma o'tadi, qoldiq manfiy bo'lmaydi. */
    @RepeatedTest(3)
    void tenBuyersThreeInStock() throws Exception {
        long product = createProduct("Aksiya", 100L, 3);
        List<String> tokens = customersWithItemInCart(10, product);

        List<Integer> statuses = runConcurrently(tokens.stream()
                .map(t -> (Callable<Integer>) () -> post("/api/orders", t, toJson(ORDER_FORM)))
                .toList());

        assertThat(statuses.stream().filter(s -> s == 201).count()).isEqualTo(3);
        assertThat(statuses.stream().filter(s -> s == 409).count()).isEqualTo(7);
        assertThat(stockOf(product)).isZero();
        assertThat(jdbc.queryForObject("SELECT coalesce(sum(quantity), 0) FROM order_items", Long.class))
                .isEqualTo(3);
        assertThat(countEvents("NEW_ORDER")).isEqualTo(3);
    }

    /** Ikki parallel "bekor qilish": faqat bittasi o'tadi, qoldiq faqat bir marta qaytadi. */
    @RepeatedTest(5)
    void parallelCancellationsReturnStockOnce() throws Exception {
        String admin = adminToken();
        String customer = customerToken();
        long product = createProduct("iPhone", 100L, 5);
        long orderId = orderProduct(customer, product, 2);
        assertThat(stockOf(product)).isEqualTo(3);

        String body = toJson(java.util.Map.of("status", "CANCELLED"));
        List<Integer> statuses = runConcurrently(List.of(
                () -> patch("/api/admin/orders/" + orderId + "/status", admin, body),
                () -> patch("/api/admin/orders/" + orderId + "/status", admin, body)));

        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        assertThat(stockOf(product)).isEqualTo(5);
    }

    /** Bir xil mahsulotlarni teskari tartibda savatga qo'shgan ikki xaridor deadlock'ga tushmaydi. */
    @Test
    void crossOrderedCartsDoNotDeadlock() throws Exception {
        long a = createProduct("A", 1L, 100);
        long b = createProduct("B", 1L, 100);
        List<String> tokens = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            String token = customerToken(phone(i));
            // Juft xaridorlar A keyin B, toqlari B keyin A qo'shadi.
            putCart(token, i % 2 == 0 ? a : b, 1).andExpect(status().isOk());
            putCart(token, i % 2 == 0 ? b : a, 1).andExpect(status().isOk());
            tokens.add(token);
        }
        List<Integer> statuses = runConcurrently(tokens.stream()
                .map(t -> (Callable<Integer>) () -> post("/api/orders", t, toJson(ORDER_FORM)))
                .toList());

        assertThat(statuses).containsOnly(201);
        assertThat(stockOf(a)).isEqualTo(92);
        assertThat(stockOf(b)).isEqualTo(92);
    }

    private List<String> customersWithItemInCart(int count, long productId) throws Exception {
        List<String> tokens = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String token = customerToken(phone(i));
            putCart(token, productId, 1).andExpect(status().isOk());
            tokens.add(token);
        }
        return tokens;
    }

    private static String phone(int i) {
        return String.format("+99891%07d", i);
    }

    private static List<Integer> runConcurrently(List<Callable<Integer>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        try {
            CountDownLatch ready = new CountDownLatch(tasks.size());
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Integer>> futures = new ArrayList<>();
            for (Callable<Integer> task : tasks) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    return task.call();
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            List<Integer> results = new ArrayList<>();
            for (Future<Integer> f : futures) {
                results.add(f.get(30, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    private int post(String path, String token, String body) throws Exception {
        return send(HttpRequest.newBuilder(uri(path)).POST(HttpRequest.BodyPublishers.ofString(body)), token);
    }

    private int patch(String path, String token, String body) throws Exception {
        return send(HttpRequest.newBuilder(uri(path)).method("PATCH", HttpRequest.BodyPublishers.ofString(body)),
                token);
    }

    private int send(HttpRequest.Builder builder, String token) throws Exception {
        HttpRequest request = builder.header("Authorization", bearer(token))
                .header("Content-Type", "application/json")
                .build();
        return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private URI uri(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
