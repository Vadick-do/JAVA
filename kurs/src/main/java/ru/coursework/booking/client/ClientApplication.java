package ru.coursework.booking.client;

import ru.coursework.booking.client.controller.ClientController;
import ru.coursework.booking.client.http.BookingApiClient;
import ru.coursework.booking.client.model.ClientConfig;
import ru.coursework.booking.client.model.ClientSession;
import ru.coursework.booking.client.view.ClientView;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.http.HttpClient;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

public final class ClientApplication {
    private ClientApplication() {
    }

    public static void main(String[] args) {
        try {
            runWithProfile(sessionFile(args).toAbsolutePath().normalize());
        } catch (IOException | IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(2);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Работа клиента прервана.");
        }
    }

    private static void runWithProfile(Path file) throws IOException, InterruptedException {
        if (file.getParent() == null || Files.isDirectory(file)) {
            throw new IllegalArgumentException("Укажите файл профиля.");
        }
        Files.createDirectories(file.getParent());
        Path lockFile = file.resolveSibling(file.getFileName() + ".lock");
        try (FileChannel channel = FileChannel.open(lockFile, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             FileLock lock = channel.tryLock()) {
            if (lock == null) {
                throw new IOException("Профиль уже открыт. Укажите другой файл сессии.");
            }
            run(file);
        }
    }

    private static void run(Path file) throws IOException, InterruptedException {
        ClientSession.Profile saved = ClientSession.read(file);
        ClientConfig config = ClientConfig.fromEnvironment(System.getenv(), saved == null ? null : saved.serverUri());
        ClientSession session = new ClientSession(file, config.serverUri(), saved);
        try (HttpClient httpClient = HttpClient.newBuilder().connectTimeout(config.connectTimeout()).build()) {
            BookingApiClient api = new BookingApiClient(httpClient, config.serverUri(), config.requestTimeout());
            BufferedReader input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
            ClientView view = new ClientView(input, System.out);
            view.showServer(config.serverUri());
            new ClientController(api, view, session).run();
        } catch (IOException e) {
            System.err.println("Не удалось прочитать команду из терминала.");
            System.exit(1);
        }
    }

    private static Path sessionFile(String[] args) {
        if (args.length == 0) {
            return Path.of(System.getProperty("user.home"), ".booking-client", "session.json");
        }
        if (args.length == 2 && args[0].equals("--session-file") && !args[1].isBlank()) {
            return Path.of(args[1]);
        }
        throw new IllegalArgumentException("Неверные аргументы клиента.");
    }
}
