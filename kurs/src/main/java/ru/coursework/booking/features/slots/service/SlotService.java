package ru.coursework.booking.features.slots.service;

import ru.coursework.booking.core.domain.Resource;
import ru.coursework.booking.core.domain.Slot;
import ru.coursework.booking.core.repository.postgres.ConnectionFactory;
import ru.coursework.booking.features.resources.repository.ResourceRepository;
import ru.coursework.booking.features.slots.repository.SlotRepository;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.NoSuchElementException;

public final class SlotService {
    private static final Instant EARLIEST_BOUNDARY = Instant.parse("0001-01-01T00:00:00Z");
    private static final Instant LATEST_BOUNDARY_EXCLUSIVE = Instant.parse("+10000-01-01T00:00:00Z");

    private final ConnectionFactory connections;
    private final ResourceRepository resources;
    private final SlotRepository slots;

    public SlotService(ConnectionFactory connections, ResourceRepository resources, SlotRepository slots) {
        this.connections = connections;
        this.resources = resources;
        this.slots = slots;
    }

    public List<Slot> findAvailable(long resourceId, Instant from, Instant to) throws SQLException {
        validateResourceId(resourceId);
        validateRange(from, to);
        try (Connection connection = connections.open()) {
            Resource resource = resources.findById(connection, resourceId)
                    .orElseThrow(() -> new NoSuchElementException("Ресурс не найден."));
            if (!resource.isActive()) {
                return List.of();
            }
            return slots.findAvailable(connection, resourceId, from, to);
        }
    }

    public static int gridSize(Instant from, Instant to) {
        validateRange(from, to);
        if (!from.equals(from.truncatedTo(ChronoUnit.HOURS)) || !to.equals(to.truncatedTo(ChronoUnit.HOURS))) {
            throw new IllegalArgumentException("Начало и конец сетки должны быть на границе часа UTC.");
        }
        return (int) ChronoUnit.HOURS.between(from, to);
    }

    public static void validateDate(Instant time) {
        if (time.isBefore(EARLIEST_BOUNDARY) || !time.isBefore(LATEST_BOUNDARY_EXCLUSIVE)) {
            throw new IllegalArgumentException("Границы диапазона должны быть в годах от 0001 до 9999 по UTC.");
        }
    }

    public int generate(long resourceId, Instant from, Instant to) throws SQLException {
        validateResourceId(resourceId);
        gridSize(from, to);
        try (Connection connection = connections.open()) {
            connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            connection.setAutoCommit(false);
            try {
                Resource resource = resources.lockById(connection, resourceId)
                        .orElseThrow(() -> new NoSuchElementException("Ресурс не найден."));
                if (!resource.isActive()) {
                    throw new IllegalArgumentException("Ресурс неактивен.");
                }
                int inserted = slots.insertGrid(connection, resourceId, from, to);
                connection.commit();
                return inserted;
            } catch (SQLException | RuntimeException error) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackError) {
                    error.addSuppressed(rollbackError);
                }
                throw error;
            }
        }
    }

    private void validateResourceId(long resourceId) {
        if (resourceId <= 0) {
            throw new IllegalArgumentException("ID ресурса должен быть положительным.");
        }
    }

    private static void validateRange(Instant from, Instant to) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("Укажите начало и конец диапазона.");
        }
        if (!from.isBefore(to)) {
            throw new IllegalArgumentException("Начало диапазона должно быть раньше конца.");
        }
        validateDate(from);
        validateDate(to);
        if (Duration.between(from, to).compareTo(Duration.ofDays(7)) > 0) {
            throw new IllegalArgumentException("Диапазон не должен превышать 7 суток.");
        }
    }
}
