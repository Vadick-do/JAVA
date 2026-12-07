package ru.coursework.booking.client.model;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class ClientSession {
    private static final JsonMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES,
                    DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES,
                    DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .build();

    private final Path file;
    private final Profile profile;
    private final List<UUID> bookingIds;

    public static Profile read(Path file) throws IOException {
        try (var input = Files.newInputStream(file)) {
            Profile saved = JSON.readValue(input, Profile.class);
            if (saved == null) {
                throw new IOException("Профиль отсутствует в файле.");
            }
            return saved;
        } catch (NoSuchFileException exception) {
            return null;
        } catch (IOException exception) {
            throw new IOException("Не удалось прочитать профиль или файл повреждён: " + file, exception);
        }
    }

    public ClientSession(Path file, URI serverUri, Profile saved) {
        this.file = file.toAbsolutePath().normalize();
        if (saved != null && !saved.serverUri().equals(serverUri)) {
            throw new IllegalArgumentException("Профиль относится к другому серверу: " + saved.serverUri());
        }
        profile = saved == null ? new Profile(UUID.randomUUID(), serverUri, List.of()) : saved;
        bookingIds = new ArrayList<>(profile.bookingIds());
    }

    public List<UUID> bookingIds() {
        return List.copyOf(bookingIds);
    }

    public void remember(UUID id) throws IOException {
        if (!bookingIds.contains(id)) {
            bookingIds.add(id);
        }
        try {
            save();
        } catch (IOException exception) {
            throw new IOException("Не удалось сохранить профиль: " + file, exception);
        }
    }

    private void save() throws IOException {
        Path directory = file.getParent();
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, "booking-session-", ".tmp");
        try {
            Profile updated = new Profile(profile.profileId(), profile.serverUri(), bookingIds);
            try (var output = Files.newOutputStream(temporary)) {
                JSON.writerWithDefaultPrettyPrinter().writeValue(output, updated);
            }
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public record Profile(UUID profileId, URI serverUri, List<UUID> bookingIds) {
        public Profile {
            serverUri = ClientConfig.readServerUri(serverUri.toString());
            bookingIds = List.copyOf(bookingIds);
        }
    }
}
