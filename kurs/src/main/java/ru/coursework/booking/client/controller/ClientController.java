package ru.coursework.booking.client.controller;

import ru.coursework.booking.client.http.BookingApiClient;
import ru.coursework.booking.client.http.BookingApiException;
import ru.coursework.booking.client.view.ClientView;

import java.io.EOFException;
import java.io.IOException;
import java.net.ConnectException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;

public final class ClientController {
    private final BookingApiClient api;
    private final ClientView view;

    public ClientController(BookingApiClient api, ClientView view) {
        this.api = api;
        this.view = view;
    }

    public void run() throws IOException, InterruptedException {
        try {
            while (true) {
                String choice = view.readChoice();
                try {
                    switch (choice) {
                        case "0" -> {
                            return;
                        }
                        case "1" -> request(() -> view.showHealth(api.checkHealth()));
                        case "2" -> request(() -> view.showResources(api.listResources()));
                        case "3" -> showSlots();
                        case "4" -> createHold();
                        default -> view.showMessage("Нет такого пункта меню.");
                    }
                } catch (IllegalArgumentException e) {
                    view.showMessage(e.getMessage());
                }
            }
        } catch (EOFException e) {
            return;
        }
    }

    private void showSlots() throws IOException, InterruptedException {
        long resourceId = readId("ID ресурса: ");
        OffsetDateTime from = readTime("Начало диапазона");
        OffsetDateTime to = readTime("Конец диапазона");
        request(() -> view.showSlots(api.listSlots(resourceId, from, to)));
    }

    private void createHold() throws IOException, InterruptedException {
        long slotId = readId("ID слота: ");
        request(() -> view.showHold(api.createHold(slotId)));
    }

    private long readId(String prompt) throws IOException {
        String value = view.read(prompt);
        String error = "ID должен быть положительным целым числом.";
        long id;
        try {
            id = Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(error);
        }
        if (id <= 0) {
            throw new IllegalArgumentException(error);
        }
        return id;
    }

    private OffsetDateTime readTime(String label) throws IOException {
        String value = view.read(label + " (например, 2026-12-05T12:00:00+03:00): ");
        try {
            return OffsetDateTime.parse(value);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Укажите дату и время с Z или числовым смещением.");
        }
    }

    private void request(ApiAction action) throws InterruptedException {
        try {
            action.run();
        } catch (BookingApiException e) {
            view.showMessage(e.getMessage());
        } catch (HttpConnectTimeoutException e) {
            view.showMessage("Превышено время подключения к серверу.");
        } catch (HttpTimeoutException e) {
            view.showMessage("Сервер не ответил за отведённое время.");
        } catch (ConnectException e) {
            view.showMessage("Не удалось подключиться к серверу. Проверьте адрес и порт.");
        } catch (IOException e) {
            view.showMessage("Ошибка при обмене данными с сервером.");
        }
    }

    @FunctionalInterface
    private interface ApiAction {
        void run() throws IOException, InterruptedException;
    }
}
