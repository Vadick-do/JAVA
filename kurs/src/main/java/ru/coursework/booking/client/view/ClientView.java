package ru.coursework.booking.client.view;

import ru.coursework.booking.client.model.HoldResponse;
import ru.coursework.booking.client.model.ResourceResponse;
import ru.coursework.booking.client.model.SlotResponse;

import java.io.BufferedReader;
import java.io.EOFException;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URI;
import java.util.List;

public final class ClientView {
    private final BufferedReader input;
    private final PrintStream output;

    public ClientView(BufferedReader input, PrintStream output) {
        this.input = input;
        this.output = output;
    }

    public void showServer(URI serverUri) {
        output.println("Сервер бронирования: " + serverUri);
    }

    public String readChoice() throws IOException {
        output.println();
        output.println("1. Проверить доступность сервера");
        output.println("2. Список ресурсов");
        output.println("3. Свободные слоты");
        output.println("4. Создать холд");
        output.println("0. Выход");
        return read("Выберите пункт: ");
    }

    public String read(String prompt) throws IOException {
        output.print(prompt);
        output.flush();
        String value = input.readLine();
        if (value == null) {
            throw new EOFException();
        }
        return value.strip();
    }

    public void showHealth(int statusCode) {
        if (statusCode == 200) {
            output.println("Сервер доступен (HTTP 200).");
        } else {
            output.println("Проверка доступности вернула HTTP " + statusCode + ".");
        }
    }

    public void showResources(List<ResourceResponse> resources) {
        if (resources.isEmpty()) {
            output.println("Активных ресурсов нет.");
            return;
        }
        String format = "%-19s %-14s %11s  %s%n";
        output.printf(format, "ID", "Тип", "Вместимость", "Название");
        for (ResourceResponse resource : resources) {
            output.printf(format, resource.id(), resource.type(), resource.capacity(),
                    resource.name().replaceAll("\\p{Cntrl}", " "));
        }
    }

    public void showSlots(List<SlotResponse> slots) {
        if (slots.isEmpty()) {
            output.println("В этом диапазоне свободных слотов нет.");
            return;
        }
        String format = "%-19s %-35s %s%n";
        output.printf(format, "ID", "Начало", "Конец");
        for (SlotResponse slot : slots) {
            output.printf(format, slot.id(), slot.startsAt(), slot.endsAt());
        }
    }

    public void showHold(HoldResponse hold) {
        output.printf("Холд создан. UUID: %s, слот: %d, статус: %s.%n", hold.id(), hold.slotId(), hold.status());
        output.printf("Срок холда: %s (или до начала слота, если оно наступит раньше).%n", hold.expiresAt());
    }

    public void showMessage(String message) {
        output.println(message);
    }
}
