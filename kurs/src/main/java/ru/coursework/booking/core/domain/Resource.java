package ru.coursework.booking.core.domain;

public final class Resource {
    private final long id;
    private final String name;
    private final ResourceType type;
    private final int capacity;
    private final boolean active;

    public Resource(long id, String name, ResourceType type, int capacity, boolean active) {
        if (id <= 0) {
            throw new IllegalArgumentException("ID ресурса должен быть положительным.");
        }
        String normalizedName = normalizeDetails(name, capacity);
        if (type == null) {
            throw new IllegalArgumentException("Тип ресурса должен быть указан.");
        }
        this.id = id;
        this.name = normalizedName;
        this.type = type;
        this.capacity = capacity;
        this.active = active;
    }

    public static String validateDetails(String name, int capacity) {
        String normalizedName = normalizeDetails(name, capacity);
        TextFields.validate(normalizedName, "Название ресурса");
        return normalizedName;
    }

    private static String normalizeDetails(String name, int capacity) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Название ресурса не должно быть пустым.");
        }
        String normalizedName = name.strip();
        if (normalizedName.codePointCount(0, normalizedName.length()) > 100) {
            throw new IllegalArgumentException("Название ресурса должно содержать не более 100 символов.");
        }
        if (normalizedName.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("Название ресурса содержит недопустимый символ.");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("Вместимость ресурса должна быть положительной.");
        }
        return normalizedName;
    }

    public long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public ResourceType getType() {
        return type;
    }

    public int getCapacity() {
        return capacity;
    }

    public boolean isActive() {
        return active;
    }
}
