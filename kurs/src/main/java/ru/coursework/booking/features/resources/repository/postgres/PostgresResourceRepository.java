package ru.coursework.booking.features.resources.repository.postgres;

import ru.coursework.booking.core.domain.Resource;
import ru.coursework.booking.core.domain.ResourceType;
import ru.coursework.booking.features.resources.repository.ResourceRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class PostgresResourceRepository implements ResourceRepository {
    @Override
    public List<Resource> findAll(Connection connection) throws SQLException {
        String sql = "SELECT id, name, type, capacity, active FROM resources ORDER BY id";
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet rows = statement.executeQuery()) {
            List<Resource> resources = new ArrayList<>();
            while (rows.next()) {
                resources.add(readResource(rows));
            }
            return resources;
        }
    }

    @Override
    public Optional<Resource> findById(Connection connection, long id) throws SQLException {
        String sql = "SELECT id, name, type, capacity, active FROM resources WHERE id = ?";
        return findOne(connection, id, sql);
    }

    @Override
    public Optional<Resource> lockById(Connection connection, long id) throws SQLException {
        if (connection.getAutoCommit()) {
            throw new IllegalStateException("Для блокировки ресурса нужна явная транзакция.");
        }
        String sql = "SELECT id, name, type, capacity, active FROM resources WHERE id = ? FOR UPDATE";
        return findOne(connection, id, sql);
    }

    @Override
    public Resource insert(Connection connection, String name, ResourceType type, int capacity) throws SQLException {
        String sql = """
                INSERT INTO resources (name, type, capacity) VALUES (?, ?, ?)
                RETURNING id, name, type, capacity, active
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            statement.setString(2, type.name());
            statement.setInt(3, capacity);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) {
                    throw new SQLException("Добавленный ресурс не возвращён базой данных.");
                }
                return readResource(rows);
            }
        }
    }

    @Override
    public Optional<Resource> updateDetails(Connection connection, long id, String name, int capacity) throws SQLException {
        String sql = """
                UPDATE resources SET name = ?, capacity = ? WHERE id = ?
                RETURNING id, name, type, capacity, active
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            statement.setInt(2, capacity);
            statement.setLong(3, id);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(readResource(rows)) : Optional.empty();
            }
        }
    }

    @Override
    public boolean deactivate(Connection connection, long id) throws SQLException {
        String sql = "UPDATE resources SET active = FALSE WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            return statement.executeUpdate() == 1;
        }
    }

    private Optional<Resource> findOne(Connection connection, long id, String sql) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setQueryTimeout(5);
            statement.setLong(1, id);
            try (ResultSet rows = statement.executeQuery()) {
                if (rows.next()) {
                    return Optional.of(readResource(rows));
                }
                return Optional.empty();
            }
        }
    }

    private Resource readResource(ResultSet rows) throws SQLException {
        return new Resource(
                rows.getLong("id"),
                rows.getString("name"),
                ResourceType.valueOf(rows.getString("type")),
                rows.getInt("capacity"),
                rows.getBoolean("active")
        );
    }
}
