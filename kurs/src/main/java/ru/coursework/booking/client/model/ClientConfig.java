package ru.coursework.booking.client.model;

import java.net.URI;
import java.time.Duration;
import java.util.Map;

public record ClientConfig(URI serverUri, Duration connectTimeout, Duration requestTimeout) {
    public static ClientConfig fromEnvironment(Map<String, String> environment) {
        return fromEnvironment(environment, null);
    }

    public static ClientConfig fromEnvironment(Map<String, String> environment, URI savedServerUri) {
        String explicitUrl = environment.get("BOOKING_SERVER_URL");
        URI serverUri = savedServerUri;
        if (explicitUrl != null) {
            serverUri = readServerUri(explicitUrl);
        } else if (serverUri == null) {
            serverUri = readServerUri(environment.getOrDefault("CLIENT_DEFAULT_SERVER_URL", "http://localhost:8080"));
        }
        Duration connectTimeout = readTimeout(environment, "CLIENT_CONNECT_TIMEOUT_MS", 1500);
        Duration requestTimeout = readTimeout(environment, "CLIENT_REQUEST_TIMEOUT_MS", 3000);
        return new ClientConfig(serverUri, connectTimeout, requestTimeout);
    }

    static URI readServerUri(String value) {
        String error = "Неверный HTTP(S)-адрес сервера в BOOKING_SERVER_URL.";
        URI uri;
        try {
            uri = URI.create(value.strip());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(error);
        }

        boolean httpScheme = "http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme());
        String path = uri.getRawPath();
        if (!httpScheme || uri.getHost() == null || uri.getPort() == 0 || uri.getPort() > 65535
                || uri.getRawUserInfo() != null || uri.getRawQuery() != null || uri.getRawFragment() != null
                || (!path.isEmpty() && !path.equals("/"))) {
            throw new IllegalArgumentException(error);
        }
        return uri.resolve("/");
    }

    private static Duration readTimeout(Map<String, String> environment, String name, int defaultMillis) {
        String value = environment.getOrDefault(name, Integer.toString(defaultMillis));
        String error = name + " должен быть положительным целым числом миллисекунд.";
        int millis;
        try {
            millis = Integer.parseInt(value.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(error);
        }
        if (millis <= 0) {
            throw new IllegalArgumentException(error);
        }
        return Duration.ofMillis(millis);
    }
}
