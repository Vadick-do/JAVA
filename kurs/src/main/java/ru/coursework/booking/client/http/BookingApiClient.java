package ru.coursework.booking.client.http;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectReader;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import ru.coursework.booking.client.model.BookingResponse;
import ru.coursework.booking.client.model.ResourceResponse;
import ru.coursework.booking.client.model.SlotResponse;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class BookingApiClient {
    private static final JsonMapper JSON = JsonMapper.builder()
            .addModule(new JavaTimeModule())
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,
                    DeserializationFeature.ADJUST_DATES_TO_CONTEXT_TIME_ZONE)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES,
                    DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES,
                    DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES,
                    DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    private final HttpClient httpClient;
    private final URI serverUri;
    private final Duration requestTimeout;

    public BookingApiClient(HttpClient httpClient, URI serverUri, Duration requestTimeout) {
        this.httpClient = httpClient;
        this.serverUri = serverUri;
        this.requestTimeout = requestTimeout;
    }

    public int checkHealth() throws IOException, InterruptedException {
        HttpRequest request = request("/health").GET().build();
        HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        response.body().close();
        return response.statusCode();
    }

    public List<ResourceResponse> listResources() throws IOException, InterruptedException {
        return getList("/api/v1/resources", ResourceResponse.class);
    }

    public List<SlotResponse> listSlots(long resourceId, OffsetDateTime from, OffsetDateTime to)
            throws IOException, InterruptedException {
        String path = "/api/v1/resources/" + resourceId + "/slots?from=" + encodeTime(from) + "&to=" + encodeTime(to);
        return getList(path, SlotResponse.class);
    }

    public BookingResponse createHold(long slotId) throws IOException, InterruptedException {
        return postBooking("/api/v1/holds", new CreateHoldRequest(slotId), 201);
    }

    public BookingResponse getBooking(UUID id) throws IOException, InterruptedException {
        HttpRequest request = request(bookingPath(id)).header("Accept", "application/json").GET().build();
        return readBooking(request, 200);
    }

    public BookingResponse confirmBooking(UUID id, String name, String contact)
            throws IOException, InterruptedException {
        return postBooking(bookingPath(id) + "/confirm", new ConfirmBookingRequest(name, contact), 200);
    }

    public BookingResponse cancelBooking(UUID id) throws IOException, InterruptedException {
        HttpRequest request = request(bookingPath(id) + "/cancel")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        return readBooking(request, 200);
    }

    private BookingResponse postBooking(String path, Record payload, int status)
            throws IOException, InterruptedException {
        byte[] body = JSON.writeValueAsBytes(payload);
        HttpRequest request = request(path)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                .build();
        return readBooking(request, status);
    }

    private BookingResponse readBooking(HttpRequest request, int status) throws IOException, InterruptedException {
        return readJson(send(request, status), JSON.readerFor(BookingResponse.class));
    }

    private static String bookingPath(UUID id) {
        return "/api/v1/bookings/" + id;
    }

    private <T> List<T> getList(String path, Class<T> itemType) throws IOException, InterruptedException {
        HttpRequest request = request(path).header("Accept", "application/json").GET().build();
        List<T> items = readJson(send(request, 200), JSON.readerForListOf(itemType));
        if (items.contains(null)) {
            throw invalidResponse();
        }
        return items;
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(serverUri.resolve(path)).timeout(requestTimeout);
    }

    private static String encodeTime(OffsetDateTime time) {
        return URLEncoder.encode(time.toString(), StandardCharsets.UTF_8);
    }

    private byte[] send(HttpRequest request, int expectedStatus) throws IOException, InterruptedException {
        var exchange = httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray());
        HttpResponse<byte[]> response;
        try {
            response = exchange.get(requestTimeout.toNanos(), TimeUnit.NANOSECONDS);
        } catch (TimeoutException e) {
            exchange.cancel(true);
            throw new HttpTimeoutException("Превышено время получения HTTP-ответа.");
        } catch (InterruptedException e) {
            exchange.cancel(true);
            throw e;
        } catch (ExecutionException e) {
            if (e.getCause() instanceof IOException networkError) {
                throw networkError;
            }
            throw new IOException(e.getCause());
        }
        if (response.statusCode() != expectedStatus) {
            throw apiError(response);
        }
        return response.body();
    }

    private static <T> T readJson(byte[] body, ObjectReader reader) throws IOException {
        try {
            T result = reader.readValue(body);
            if (result == null) {
                throw invalidResponse();
            }
            return result;
        } catch (JsonProcessingException e) {
            throw invalidResponse();
        }
    }

    private static BookingApiException invalidResponse() {
        return new BookingApiException("Сервер вернул некорректный JSON.");
    }

    private static BookingApiException apiError(HttpResponse<byte[]> response) {
        String message = "Ошибка API (HTTP " + response.statusCode() + ").";
        try {
            ErrorResponse error = JSON.readValue(response.body(), ErrorResponse.class);
            if (error != null && !error.message().isBlank()) {
                message += " " + error.code() + ": " + error.message();
            }
        } catch (IOException e) {
            return new BookingApiException(message);
        }
        return new BookingApiException(message);
    }

    private record CreateHoldRequest(long slotId) {
    }

    private record ConfirmBookingRequest(String customerName, String customerContact) {
    }

    private record ErrorResponse(String code, String message) {
    }
}
