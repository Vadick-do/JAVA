package ru.coursework.booking.features.resources.repository;

import ru.coursework.booking.core.domain.Resource;
import ru.coursework.booking.core.domain.ResourceType;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public interface ResourceRepository {
    List<Resource> findAll(Connection connection) throws SQLException;

    Optional<Resource> findById(Connection connection, long id) throws SQLException;

    Optional<Resource> lockById(Connection connection, long id) throws SQLException;

    Resource insert(Connection connection, String name, ResourceType type, int capacity) throws SQLException;

    Optional<Resource> updateDetails(Connection connection, long id, String name, int capacity) throws SQLException;

    boolean deactivate(Connection connection, long id) throws SQLException;
}
