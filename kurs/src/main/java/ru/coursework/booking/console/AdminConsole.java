package ru.coursework.booking.console;

import ru.coursework.booking.core.domain.Booking;
import ru.coursework.booking.core.domain.BookingStatus;
import ru.coursework.booking.core.domain.Resource;
import ru.coursework.booking.core.domain.ResourceType;
import ru.coursework.booking.core.domain.Slot;
import ru.coursework.booking.core.logging.ApplicationLog;
import ru.coursework.booking.features.bookings.service.BookingService;
import ru.coursework.booking.features.resources.service.ResourceService;
import ru.coursework.booking.features.slots.service.SlotService;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.UUID;

public final class AdminConsole {
    private final ResourceService resources;
    private final SlotService slots;
    private final BookingService bookings;
    private final ApplicationLog log;
    private final BufferedReader input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));

    public AdminConsole(ResourceService resources, SlotService slots, BookingService bookings, ApplicationLog log) {
        this.resources = resources;
        this.slots = slots;
        this.bookings = bookings;
        this.log = log;
    }

    public void run() throws IOException {
        try {
            while (true) {
                System.out.print("""

                        Административная консоль
                        1. Ресурсы
                        2. Свободные слоты
                        3. Последние брони
                        4. Подробности брони
                        5. Создать ресурс
                        6. Изменить название и вместимость
                        7. Деактивировать ресурс
                        8. Создать часовые слоты
                        9. Фильтры броней
                        10. Создать холд
                        11. Подтвердить холд
                        12. Отменить бронь
                        0. Выход
                        """);
                String choice = read("Выберите пункт: ");
                try {
                    switch (choice) {
                        case "1" -> showResources();
                        case "2" -> showSlots();
                        case "3" -> showBookings(bookings.findRecent());
                        case "4" -> showBooking();
                        case "5" -> change("Создание ресурса", this::createResource);
                        case "6" -> change("Изменение ресурса", this::editResource);
                        case "7" -> change("Деактивация ресурса", this::deactivateResource);
                        case "8" -> change("Создание слотов", this::generateSlots);
                        case "9" -> showFilteredBookings();
                        case "10" -> change("Создание холда", this::createHold);
                        case "11" -> change("Подтверждение брони", this::confirmBooking);
                        case "12" -> change("Отмена брони", this::cancelBooking);
                        case "0" -> {
                            return;
                        }
                        default -> System.out.println("Выберите пункт от 0 до 12.");
                    }
                } catch (IllegalArgumentException | NoSuchElementException exception) {
                    System.out.println(exception.getMessage());
                } catch (SQLException exception) {
                    log.error("Административная консоль: ошибка чтения данных", exception);
                    System.out.println("Не удалось прочитать данные из базы.");
                }
            }
        } catch (EOFException endOfInput) {
            return;
        }
    }

    private void change(String operation, AdminChange action) throws IOException {
        try {
            String result = action.run();
            log.event(operation + ": " + result);
            System.out.println(result);
        } catch (IllegalArgumentException | IllegalStateException | NoSuchElementException exception) {
            log.event(operation + ": отклонено. " + exception.getMessage());
            System.out.println(exception.getMessage());
        } catch (SQLException exception) {
            log.error(operation + ": ошибка базы данных", exception);
            System.out.println("Не удалось записать изменения в базу.");
        } catch (EOFException exception) {
            log.event(operation + ": действие отменено при завершении ввода.");
            throw exception;
        }
    }

    private String createResource() throws SQLException, IOException {
        String name = read("Название: ");
        ResourceType type = switch (read("Тип (1 — стол, 2 — переговорная): ")) {
            case "1" -> ResourceType.TABLE;
            case "2" -> ResourceType.MEETING_ROOM;
            default -> throw new IllegalArgumentException("Выберите тип 1 или 2.");
        };
        Resource resource = resources.create(name, type, readCapacity());
        return "Ресурс %d создан.".formatted(resource.getId());
    }

    private String editResource() throws SQLException, IOException {
        long id = readResourceId();
        String name = read("Новое название: ");
        Resource resource = resources.updateDetails(id, name, readCapacity());
        return "Ресурс %d обновлён.".formatted(resource.getId());
    }

    private String deactivateResource() throws SQLException, IOException {
        Resource resource = readResource();
        System.out.printf("Ресурс %d — %s. Существующие брони сохранятся.%n",
                resource.getId(), display(resource.getName()));
        if (!confirmed()) {
            return "Действие отменено.";
        }
        resources.deactivate(resource.getId());
        return "Ресурс %d неактивен.".formatted(resource.getId());
    }

    private String generateSlots() throws SQLException, IOException {
        Resource resource = readResource();
        if (!resource.isActive()) {
            throw new IllegalArgumentException("Ресурс неактивен.");
        }
        Instant nextHour = Instant.now().truncatedTo(ChronoUnit.HOURS).plus(1, ChronoUnit.HOURS);
        Instant from = readTime("Начало (UTC)", nextHour);
        Instant to = readTime("Конец (UTC)", from.plus(1, ChronoUnit.DAYS));
        int total = SlotService.gridSize(from, to);
        System.out.printf("Ресурс %d — %s. Интервал UTC [%s, %s). Слотов в сетке: %d.%n",
                resource.getId(), display(resource.getName()), from, to, total);
        if (!confirmed()) {
            return "Действие отменено.";
        }
        int inserted = slots.generate(resource.getId(), from, to);
        return "Ресурс %d. Создано: %d, пропущено: %d.".formatted(resource.getId(), inserted, total - inserted);
    }

    private Resource readResource() throws SQLException, IOException {
        return resources.findById(readResourceId())
                .orElseThrow(() -> new NoSuchElementException("Ресурс не найден."));
    }

    private int readCapacity() throws IOException {
        try {
            return Integer.parseInt(read("Вместимость: "));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Вместимость должна быть целым числом.");
        }
    }

    private boolean confirmed() throws IOException {
        return read("Подтвердить? [да/нет]: ").equalsIgnoreCase("да");
    }

    private void showResources() throws SQLException {
        List<Resource> result = resources.findAll();
        if (result.isEmpty()) {
            System.out.println("Ресурсов нет.");
            return;
        }
        String format = "%-19s %-32s %-14s %11s  %s%n";
        System.out.printf(format, "ID", "Название", "Тип", "Вместимость", "Состояние");
        for (Resource resource : result) {
            String name = display(resource.getName());
            if (name.codePointCount(0, name.length()) > 32) {
                name = name.substring(0, name.offsetByCodePoints(0, 31)) + "…";
            }
            System.out.printf(format, resource.getId(), name, resource.getType(), resource.getCapacity(),
                    resource.isActive() ? "Активен" : "Неактивен");
        }
    }

    private long readResourceId() throws IOException {
        return positiveId(read("ID ресурса: "), "ресурса");
    }

    private long positiveId(String value, String entity) {
        String message = "ID " + entity + " должен быть положительным целым числом.";
        long id;
        try {
            id = Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(message);
        }
        if (id <= 0) {
            throw new IllegalArgumentException(message);
        }
        return id;
    }

    private void showSlots() throws SQLException, IOException {
        long resourceId = readResourceId();
        Instant currentHour = Instant.now().truncatedTo(ChronoUnit.HOURS);
        Instant from = readTime("Начало (UTC)", currentHour);
        Instant to = readTime("Конец (UTC)", from.plus(1, ChronoUnit.DAYS));
        List<Slot> result = slots.findAvailable(resourceId, from, to);
        if (result.isEmpty()) {
            System.out.println("Свободных слотов нет.");
            return;
        }
        String format = "%-19s %-22s %s%n";
        System.out.printf(format, "ID слота", "Начало (UTC)", "Конец (UTC)");
        for (Slot slot : result) {
            System.out.printf(format, slot.getId(), slot.getStartsAt(), slot.getEndsAt());
        }
    }

    private void showFilteredBookings() throws IOException, SQLException {
        String resource = read("ID ресурса (Enter — все): ");
        Long resourceId = resource.isEmpty() ? null : positiveId(resource, "ресурса");
        String statusText = read("Статус (HOLD, CONFIRMED, CANCELLED, EXPIRED; Enter — все): ");
        BookingStatus status;
        try {
            status = statusText.isEmpty() ? null : BookingStatus.valueOf(statusText.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Укажите HOLD, CONFIRMED, CANCELLED или EXPIRED.");
        }
        showBookings(bookings.findRecent(resourceId, status));
    }

    private void showBookings(List<Booking> result) {
        if (result.isEmpty()) {
            System.out.println("Броней нет.");
            return;
        }
        String format = "%-36s %-19s %-19s %-10s %s%n";
        System.out.printf(format, "UUID брони", "ID ресурса", "ID слота", "Статус", "Создана (UTC)");
        for (Booking booking : result) {
            System.out.printf(format, booking.getId(), booking.getResourceId(), booking.getSlotId(),
                    booking.getStatus(), booking.getCreatedAt());
        }
    }

    private void showBooking() throws SQLException, IOException {
        Booking booking = bookings.findById(readBookingId());
        System.out.printf("""
                UUID брони: %s
                ID ресурса: %s
                ID слота: %s
                Статус: %s
                Создана (UTC): %s
                Срок холда (UTC): %s
                Подтверждена (UTC): %s
                Отменена (UTC): %s
                Клиент: %s
                Контакт: %s
                """, booking.getId(), booking.getResourceId(), booking.getSlotId(), booking.getStatus(),
                booking.getCreatedAt(), booking.getExpiresAt(), display(booking.getConfirmedAt()),
                display(booking.getCancelledAt()), display(booking.getCustomerName()), display(booking.getCustomerContact()));
    }

    private UUID readBookingId() throws IOException {
        String value = read("UUID брони: ");
        UUID id;
        try {
            id = UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Укажите UUID брони целиком.");
        }
        if (!id.toString().equalsIgnoreCase(value)) {
            throw new IllegalArgumentException("Укажите UUID брони целиком.");
        }
        return id;
    }

    private String createHold() throws SQLException, IOException {
        long slotId = positiveId(read("ID слота: "), "слота");
        Booking booking = bookings.createHold(slotId);
        return "Холд %s создан. Срок холда (UTC): %s.".formatted(booking.getId(), booking.getExpiresAt());
    }

    private String confirmBooking() throws SQLException, IOException {
        UUID id = readBookingId();
        String name = read("Имя клиента: ");
        String contact = read("Контакт клиента: ");
        Booking booking = bookings.confirmBooking(id, name, contact);
        return "Бронь %s подтверждена.".formatted(booking.getId());
    }

    private String cancelBooking() throws SQLException, IOException {
        UUID id = readBookingId();
        Booking booking = bookings.cancelBooking(id);
        if (booking.getStatus() == BookingStatus.EXPIRED) {
            return "Бронь %s: срок холда истёк (EXPIRED).".formatted(booking.getId());
        }
        return "Бронь %s имеет статус CANCELLED.".formatted(booking.getId());
    }

    private String display(Object value) {
        return value == null ? "—" : value.toString().replaceAll("\\p{Cntrl}", " ");
    }

    private Instant readTime(String label, Instant defaultTime) throws IOException {
        String value = read(label + " (Enter — " + defaultTime + "): ");
        if (value.isEmpty()) {
            return defaultTime;
        }
        try {
            Instant time = Instant.parse(value);
            SlotService.validateDate(time);
            return time;
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("Укажите дату и время в формате ГГГГ-ММ-ДДTчч:мм:ссZ.");
        }
    }

    private String read(String prompt) throws IOException {
        System.out.print(prompt);
        System.out.flush();
        String line = input.readLine();
        if (line == null) {
            throw new EOFException();
        }
        return line.strip();
    }

    @FunctionalInterface
    private interface AdminChange {
        String run() throws IOException, SQLException;
    }
}
