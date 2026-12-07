package ru.coursework.booking;

import io.javalin.Javalin;
import ru.coursework.booking.background.ExpiredHoldCleanup;
import ru.coursework.booking.console.AdminConsole;
import ru.coursework.booking.core.config.AppConfig;
import ru.coursework.booking.core.logging.ApplicationLog;
import ru.coursework.booking.core.repository.postgres.ConnectionFactory;
import ru.coursework.booking.core.repository.postgres.MigrationRunner;
import ru.coursework.booking.core.transport.http.HttpServer;
import ru.coursework.booking.features.bookings.repository.postgres.PostgresBookingRepository;
import ru.coursework.booking.features.bookings.service.BookingService;
import ru.coursework.booking.features.bookings.transport.http.BookingHandler;
import ru.coursework.booking.features.resources.repository.postgres.PostgresResourceRepository;
import ru.coursework.booking.features.resources.service.ResourceService;
import ru.coursework.booking.features.resources.transport.http.ResourceHandler;
import ru.coursework.booking.features.slots.repository.postgres.PostgresSlotRepository;
import ru.coursework.booking.features.slots.service.SlotService;
import ru.coursework.booking.features.slots.transport.http.SlotHandler;

import java.io.IOException;
import java.nio.file.Path;

public class Application {
    public static void main(String[] args) {
        boolean consoleMode = args.length == 3 && args[2].equals("--console");
        boolean migrationMode = args.length == 3 && args[2].equals("--migrate");
        if ((args.length != 2 && !consoleMode && !migrationMode) || !args[0].equals("--config")) {
            System.err.println("Неверные аргументы сервера.");
            System.exit(1);
            return;
        }

        AppConfig config;
        try {
            config = AppConfig.load(Path.of(args[1]), System.getenv());
        } catch (IOException exception) {
            System.err.println("Не удалось прочитать файл конфигурации: " + args[1]);
            System.exit(1);
            return;
        } catch (IllegalArgumentException exception) {
            System.err.println("Ошибка конфигурации: " + exception.getMessage());
            System.exit(1);
            return;
        }

        if (migrationMode) {
            try {
                migrate(config, ApplicationLog.CONSOLE_ONLY);
            } catch (RuntimeException exception) {
                ApplicationLog.CONSOLE_ONLY.error("Не удалось применить миграции PostgreSQL", exception);
                System.exit(1);
            }
            return;
        }

        ApplicationLog log;
        try {
            log = ApplicationLog.open(config.getLogSettings(), consoleMode ? "admin-" : "");
        } catch (IOException | SecurityException exception) {
            System.err.println("Не удалось открыть файлы журнала, тип=" + exception.getClass().getSimpleName());
            System.exit(1);
            return;
        }
        try {
            start(config, log, consoleMode);
        } catch (IOException | RuntimeException exception) {
            try (log) {
                log.error(consoleMode ? "Ошибка административной консоли" : "Не удалось запустить сервер", exception);
            }
            System.exit(1);
            return;
        }
        if (consoleMode) {
            log.close();
        }
    }

    private static void start(AppConfig config, ApplicationLog log, boolean consoleMode) throws IOException {
        if (!consoleMode && !"false".equalsIgnoreCase(System.getenv("APP_RUN_MIGRATIONS"))) {
            migrate(config, log);
        }
        ConnectionFactory connections = new ConnectionFactory(config);
        PostgresResourceRepository resourceRepository = new PostgresResourceRepository();
        ResourceService resources = new ResourceService(connections, resourceRepository);
        PostgresSlotRepository slotRepository = new PostgresSlotRepository();
        SlotService slots = new SlotService(connections, resourceRepository, slotRepository);
        BookingService bookings = new BookingService(connections, resourceRepository, slotRepository,
                new PostgresBookingRepository());
        if (consoleMode) {
            new AdminConsole(resources, slots, bookings, log).run();
            return;
        }

        Javalin server = HttpServer.create(new ResourceHandler(resources), new SlotHandler(slots),
                new BookingHandler(bookings), log);
        ExpiredHoldCleanup cleanup = new ExpiredHoldCleanup(log);
        try {
            server.start(config.getHttpHost(), config.getHttpPort());
            cleanup.start(bookings::expirePendingHolds, config.getCleanupIntervalSeconds());
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                try (log) {
                    stop(server, cleanup);
                }
            }, "application-shutdown"));
        } catch (RuntimeException exception) {
            try {
                stop(server, cleanup);
            } catch (RuntimeException stopError) {
                exception.addSuppressed(stopError);
            }
            throw exception;
        }
    }

    private static void migrate(AppConfig config, ApplicationLog log) {
        int appliedMigrations = new MigrationRunner(config).migrate();
        log.event("Схема PostgreSQL готова. Применено миграций: " + appliedMigrations + ".");
    }

    private static void stop(Javalin server, ExpiredHoldCleanup cleanup) {
        try {
            cleanup.close();
        } finally {
            server.stop();
        }
    }
}
