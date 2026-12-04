package ru.coursework.booking.unit;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import ru.coursework.booking.client.http.BookingApiClient;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BookingApiClientTest {
    @Test
    @Timeout(8)
    void timesOutWhenServerStartsButDoesNotFinishSendingJson() throws Exception {
        CountDownLatch bodyStarted = new CountDownLatch(1);
        CountDownLatch finishBody = new CountDownLatch(1);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/v1/resources", exchange -> {
            try (exchange) {
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, 0);
                exchange.getResponseBody().write('[');
                exchange.getResponseBody().flush();
                bodyStarted.countDown();
                finishBody.await(5, TimeUnit.SECONDS);
                exchange.getResponseBody().write(']');
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        server.start();

        URI address = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        try (HttpClient httpClient = HttpClient.newHttpClient()) {
            try {
                BookingApiClient api = new BookingApiClient(httpClient, address, Duration.ofSeconds(2));
                assertThrows(HttpTimeoutException.class, api::listResources);
                assertEquals(0, bodyStarted.getCount(), "Сервер должен начать отправлять тело ответа");
            } finally {
                finishBody.countDown();
                server.stop(0);
            }
        }
    }
}
