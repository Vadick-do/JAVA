package ru.coursework.booking.client;

import ru.coursework.booking.client.controller.ClientController;
import ru.coursework.booking.client.http.BookingApiClient;
import ru.coursework.booking.client.model.ClientConfig;
import ru.coursework.booking.client.view.ClientView;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;

public final class ClientApplication {
    private ClientApplication() {
    }

    public static void main(String[] args) {
        ClientConfig config;
        try {
            config = ClientConfig.fromEnvironment(System.getenv());
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(2);
            return;
        }

        try (HttpClient httpClient = HttpClient.newBuilder().connectTimeout(config.connectTimeout()).build()) {
            BookingApiClient api = new BookingApiClient(httpClient, config.serverUri(), config.requestTimeout());
            BufferedReader input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
            ClientView view = new ClientView(input, System.out);
            view.showServer(config.serverUri());
            new ClientController(api, view).run();
        } catch (IOException e) {
            System.err.println("Не удалось прочитать команду из терминала.");
            System.exit(1);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Работа клиента прервана.");
        }
    }
}
