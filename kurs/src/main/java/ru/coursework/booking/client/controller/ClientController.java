package ru.coursework.booking.client.controller;

import ru.coursework.booking.client.http.BookingApiClient;
import ru.coursework.booking.client.http.BookingApiException;
import ru.coursework.booking.client.model.ClientSession;
import ru.coursework.booking.client.view.ClientView;

import java.io.EOFException;
import java.io.IOException;
import java.net.ConnectException;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.DateTimeException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

public final class ClientController {
    private final BookingApiClient api;
    private final ClientView view;
    private final ClientSession session;

    public ClientController(BookingApiClient api, ClientView view, ClientSession session) {
        this.api = api;
        this.view = view;
        this.session = session;
    }

    public void run() throws IOException, InterruptedException {
        if (!session.bookingIds().isEmpty()) {
            showSavedBookings();
        }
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
                        case "5" -> showSavedBookings();
                        case "6" -> showBooking();
                        case "7" -> confirmBooking();
                        case "8" -> cancelBooking();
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
        OffsetDateTime currentHour = OffsetDateTime.now(ZoneOffset.UTC).truncatedTo(ChronoUnit.HOURS);
        OffsetDateTime from = readTime("Начало диапазона", currentHour);
        OffsetDateTime to = readTime("Конец диапазона", from.plusDays(1));
        request(() -> view.showSlots(api.listSlots(resourceId, from, to)));
    }

    private void createHold() throws IOException, InterruptedException {
        long slotId = readId("ID слота: ");
        request(() -> {
            var hold = api.createHold(slotId);
            view.showHold(hold);
            try {
                session.remember(hold.id());
            } catch (IOException e) {
                view.showMessage(e.getMessage() + ". Бронь создана, UUID доступен до выхода из клиента.");
            }
        });
    }

    private void showSavedBookings() throws InterruptedException {
        List<UUID> ids = session.bookingIds();
        if (ids.isEmpty()) {
            view.showMessage("В профиле пока нет броней.");
            return;
        }
        for (UUID id : ids) {
            if (!request(() -> view.showBooking(api.getBooking(id)), "Бронь " + id + ": ")) {
                return;
            }
        }
    }

    private void showBooking() throws IOException, InterruptedException {
        UUID id = readBookingId();
        request(() -> view.showBooking(api.getBooking(id)));
    }

    private void confirmBooking() throws IOException, InterruptedException {
        UUID id = readBookingId();
        String name = view.read("Имя: ");
        String contact = view.read("Контакт: ");
        request(() -> view.showBooking(api.confirmBooking(id, name, contact)));
    }

    private void cancelBooking() throws IOException, InterruptedException {
        UUID id = readBookingId();
        request(() -> view.showBooking(api.cancelBooking(id)));
    }

    private UUID readBookingId() throws IOException {
        String value = view.read("UUID брони: ");
        UUID id;
        try {
            id = UUID.fromString(value);
            if (!id.toString().equalsIgnoreCase(value)) {
                throw new IllegalArgumentException();
            }
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Укажите полный UUID брони.");
        }
        if (!session.bookingIds().contains(id)) {
            throw new IllegalArgumentException("В этом профиле нет такой брони.");
        }
        return id;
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

    private OffsetDateTime readTime(String label, OffsetDateTime defaultTime) throws IOException {
        String value = view.read(label + " (Enter — " + defaultTime + "): ");
        if (value.isEmpty()) {
            return defaultTime;
        }
        try {
            OffsetDateTime time = OffsetDateTime.parse(value);
            int year = time.withOffsetSameInstant(ZoneOffset.UTC).getYear();
            if (year >= 1 && year <= 9999) {
                return time;
            }
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("Укажите дату и время с Z или числовым смещением.");
        }
        throw new IllegalArgumentException("Допустимы годы с 0001 по 9999 по UTC.");
    }

    private void request(ApiAction action) throws InterruptedException {
        request(action, "");
    }

    private boolean request(ApiAction action, String errorPrefix) throws InterruptedException {
        try {
            action.run();
            return true;
        } catch (BookingApiException e) {
            view.showMessage(errorPrefix + e.getMessage());
            return true;
        } catch (HttpConnectTimeoutException e) {
            view.showMessage(errorPrefix + "Превышено время подключения к серверу.");
        } catch (HttpTimeoutException e) {
            view.showMessage(errorPrefix + "Сервер не ответил за отведённое время.");
        } catch (ConnectException e) {
            view.showMessage(errorPrefix + "Не удалось подключиться к серверу. Проверьте адрес и порт.");
        } catch (IOException e) {
            view.showMessage(errorPrefix + "Ошибка при обмене данными с сервером.");
        }
        return false;
    }

    @FunctionalInterface
    private interface ApiAction {
        void run() throws IOException, InterruptedException;
    }
}
