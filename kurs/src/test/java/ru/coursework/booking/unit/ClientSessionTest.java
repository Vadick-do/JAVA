package ru.coursework.booking.unit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ru.coursework.booking.client.model.ClientConfig;
import ru.coursework.booking.client.model.ClientSession;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClientSessionTest {
    private static final URI SERVER = URI.create("http://app:8080/");

    @TempDir
    Path directory;

    @Test
    void restoresSeparateProfilesAndKeepsTheirIdsWhenSavingAgain() throws Exception {
        Path first = directory.resolve("first.json");
        Path second = directory.resolve("second.json");
        UUID firstBooking = UUID.randomUUID();
        UUID secondBooking = UUID.randomUUID();
        assertNull(ClientSession.read(first));
        new ClientSession(first, SERVER, null).remember(firstBooking);
        new ClientSession(second, SERVER, null).remember(secondBooking);
        var savedFirst = ClientSession.read(first);
        var savedSecond = ClientSession.read(second);
        assertNotEquals(savedFirst.profileId(), savedSecond.profileId());
        assertEquals(SERVER, savedFirst.serverUri());
        assertEquals(List.of(firstBooking), savedFirst.bookingIds());
        assertEquals(List.of(secondBooking), savedSecond.bookingIds());
        var restored = new ClientSession(first, SERVER, savedFirst);
        UUID thirdBooking = UUID.randomUUID();
        restored.remember(firstBooking);
        restored.remember(thirdBooking);
        assertEquals(savedFirst.profileId(), ClientSession.read(first).profileId());
        assertEquals(List.of(firstBooking, thirdBooking), ClientSession.read(first).bookingIds());
        assertEquals(savedSecond, ClientSession.read(second));
    }

    @Test
    void usesSavedAddressByDefaultAndPreventsReuseWithAnotherAddress() throws Exception {
        Path file = directory.resolve("saved.json");
        new ClientSession(file, SERVER, null).remember(UUID.randomUUID());
        var profile = ClientSession.read(file);
        assertEquals(SERVER, ClientConfig.fromEnvironment(
                Map.of("CLIENT_DEFAULT_SERVER_URL", "http://other:8080"), profile.serverUri()).serverUri());
        URI equivalent = ClientConfig.fromEnvironment(Map.of("BOOKING_SERVER_URL", "http://app:8080"),
                profile.serverUri()).serverUri();
        assertEquals(SERVER, equivalent);
        URI different = ClientConfig.fromEnvironment(Map.of("BOOKING_SERVER_URL", "http://other:8080"),
                profile.serverUri()).serverUri();
        assertThrows(IllegalArgumentException.class, () -> new ClientSession(file, different, profile));
        assertEquals(profile, ClientSession.read(file));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "{}", "{\"bookingIds\":[null]}", "{broken"})
    void rejectsDamagedProfilesWithoutChangingThem(String contents) throws Exception {
        Path file = Files.writeString(directory.resolve("damaged.json"), contents);
        assertThrows(IOException.class, () -> ClientSession.read(file));
        assertEquals(contents, Files.readString(file));
    }

    @Test
    void keepsCurrentIdsInMemoryWhenTheProfileCannotBeWritten() throws Exception {
        Path file = directory.resolve("unwritable.json");
        UUID saved = UUID.randomUUID();
        new ClientSession(file, SERVER, null).remember(saved);
        var profile = ClientSession.read(file);
        var restored = new ClientSession(file, SERVER, profile);
        Path backup = Files.move(file, directory.resolve("original.json"));
        Files.createDirectory(file);
        UUID added = UUID.randomUUID();
        IOException error = assertThrows(IOException.class, () -> restored.remember(added));
        assertTrue(error.getMessage().contains(file.toString()));
        assertEquals(List.of(saved, added), restored.bookingIds());
        assertEquals(profile, ClientSession.read(backup));
        try (var entries = Files.list(directory)) {
            assertEquals(2, entries.count());
        }
    }
}
