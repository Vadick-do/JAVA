package ru.coursework.booking.console;

import ru.coursework.booking.core.domain.Booking;
import ru.coursework.booking.core.domain.Resource;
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
import java.util.List;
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
                        0. Выход
                        """);
                String choice = read("Выберите пункт: ");
                try {
                    switch (choice) {
                        case "1" -> showResources();
                        case "2" -> showSlots();
                        case "3" -> showBookings();
                        case "4" -> showBooking();
                        case "0" -> {
                            return;
                        }
                        default -> System.out.println("Выберите пункт от 0 до 4.");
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

    private void showResources() throws SQLException {
        List<Resource> result = resources.findAll();
        if (result.isEmpty()) {
            System.out.println("Ресурсов нет.");
            return;
        }
        String format = "%-19s %-32s %-14s %11s  %s%n";
        System.out.printf(format, "ID", "Название", "Тип", "Вместимость", "Состояние");
        for (Resource resource : result) {
            String name = resource.getName().replaceAll("\\p{Cntrl}", " ");
            if (name.codePointCount(0, name.length()) > 32) {
                name = name.substring(0, name.offsetByCodePoints(0, 31)) + "…";
            }
            System.out.printf(format, resource.getId(), name, resource.getType(), resource.getCapacity(),
                    resource.isActive() ? "Активен" : "Неактивен");
        }
    }

    private void showSlots() throws SQLException, IOException {
        long resourceId;
        try {
            resourceId = Long.parseLong(read("ID ресурса: "));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("ID ресурса должен быть положительным целым числом.");
        }
        if (resourceId <= 0) {
            throw new IllegalArgumentException("ID ресурса должен быть положительным целым числом.");
        }
        System.out.println("Укажите диапазон до 7 суток по UTC, например 2026-12-01T09:00:00Z.");
        Instant from = readTime("Начало: ");
        Instant to = readTime("Конец: ");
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

    private void showBookings() throws SQLException {
        List<Booking> result = bookings.findRecent();
        if (result.isEmpty()) {
            System.out.println("Броней нет.");
            return;
        }
        String format = "%-36s %-19s %-10s %s%n";
        System.out.printf(format, "UUID брони", "ID слота", "Статус", "Создана (UTC)");
        for (Booking booking : result) {
            System.out.printf(format, booking.getId(), booking.getSlotId(), booking.getStatus(), booking.getCreatedAt());
        }
    }

    private void showBooking() throws SQLException, IOException {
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
        Booking booking = bookings.findById(id);
        System.out.printf("""
                UUID брони: %s
                ID слота: %s
                Статус: %s
                Создана (UTC): %s
                Срок холда (UTC): %s
                Подтверждена (UTC): %s
                Отменена (UTC): %s
                Клиент: %s
                Контакт: %s
                """, booking.getId(), booking.getSlotId(), booking.getStatus(), booking.getCreatedAt(),
                booking.getExpiresAt(), display(booking.getConfirmedAt()), display(booking.getCancelledAt()),
                display(booking.getCustomerName()), display(booking.getCustomerContact()));
    }

    private String display(Object value) {
        return value == null ? "—" : value.toString().replaceAll("\\p{Cntrl}", " ");
    }

    private Instant readTime(String prompt) throws IOException {
        try {
            return Instant.parse(read(prompt));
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
}
