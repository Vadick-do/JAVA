package ru.coursework.booking.features.resources.service;

import ru.coursework.booking.core.domain.Resource;
import ru.coursework.booking.core.domain.ResourceType;
import ru.coursework.booking.core.repository.postgres.ConnectionFactory;
import ru.coursework.booking.features.resources.repository.ResourceRepository;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

public final class ResourceService {
    private final ConnectionFactory connections;
    private final ResourceRepository repository;

    public ResourceService(ConnectionFactory connections, ResourceRepository repository) {
        this.connections = connections;
        this.repository = repository;
    }

    public List<Resource> findAll() throws SQLException {
        try (Connection connection = connections.open()) {
            return repository.findAll(connection);
        }
    }

    public Optional<Resource> findById(long id) throws SQLException {
        validateId(id);
        try (Connection connection = connections.open()) {
            return repository.findById(connection, id);
        }
    }

    public Resource create(String name, ResourceType type, int capacity) throws SQLException {
        String normalizedName = Resource.validateDetails(name, capacity);
        if (type == null) {
            throw new IllegalArgumentException("Тип ресурса должен быть указан.");
        }
        try (Connection connection = connections.open()) {
            return repository.insert(connection, normalizedName, type, capacity);
        }
    }

    public Resource updateDetails(long id, String name, int capacity) throws SQLException {
        validateId(id);
        String normalizedName = Resource.validateDetails(name, capacity);
        try (Connection connection = connections.open()) {
            return repository.updateDetails(connection, id, normalizedName, capacity)
                    .orElseThrow(() -> new NoSuchElementException("Ресурс не найден."));
        }
    }

    public void deactivate(long id) throws SQLException {
        validateId(id);
        try (Connection connection = connections.open()) {
            if (!repository.deactivate(connection, id)) {
                throw new NoSuchElementException("Ресурс не найден.");
            }
        }
    }

    private void validateId(long id) {
        if (id <= 0) {
            throw new IllegalArgumentException("ID ресурса должен быть положительным.");
        }
    }
}
