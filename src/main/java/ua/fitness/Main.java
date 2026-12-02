package ua.fitness;

import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.fitness.api.ApiServer;
import ua.fitness.config.AppConfig;
import ua.fitness.loader.DataLoader;
import ua.fitness.loader.LoadResult;
import ua.fitness.model.Member;
import ua.fitness.model.MembershipPass;
import ua.fitness.repository.MemberRepository;
import ua.fitness.repository.MembershipPassRepository;
import ua.fitness.storage.FileStorage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) throws Exception {
        log.info("Starting Lab 7 execution");

        System.out.println("1. Читання конфігурації");
        AppConfig config = AppConfig.fromClasspath("app.properties");
        int port = parsePort(config.require("server.port"));
        Path membersIn = Path.of(config.require("data.members.file"));
        Path passesIn = Path.of(config.require("data.passes.file"));
        Path membersOut = Path.of(config.require("data.members.out"));
        Path passesOut = Path.of(config.require("data.passes.out"));

        FileStorage<Member> memberStorage = new FileStorage<>(Member.class);
        FileStorage<MembershipPass> passStorage = new FileStorage<>(MembershipPass.class);
        MemberRepository members = new MemberRepository();
        MembershipPassRepository passes = new MembershipPassRepository();

        System.out.println("\n2. Завантаження файлів");
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            System.out.println("Учасники:");
            printResult(new DataLoader<>(memberStorage, members, factory.getValidator()).load(membersIn));
            System.out.println("Абонементи:");
            printResult(new DataLoader<>(passStorage, passes, factory.getValidator()).load(passesIn));
        }

        System.out.println("\n3. Запуск сервера");
        ApiServer server = new ApiServer(port, members, passes);
        server.start();
        System.out.println("Сервер запущено: http://localhost:" + server.port() + "/api/members");
        System.out.println("Для зупинки натисніть Ctrl+C: дані буде збережено в " + membersOut + " і " + passesOut);

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                server.stop();
                save(memberStorage, membersOut, members);
                save(passStorage, passesOut, passes);
                System.out.println("Сервер зупинено, дані збережено");
            } catch (Exception e) {
                log.error("Shutdown failed", e);
            }
        }));
    }

    private static <T> void save(FileStorage<T> storage, Path file,
                                 ua.fitness.repository.GenericRepository<T> repository) throws IOException {
        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        storage.save(file, repository.findAll());
        log.info("Saved {} records to {}", repository.size(), file);
    }

    private static int parsePort(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalStateException("Invalid value of server.port: " + value, e);
        }
    }

    private static void printResult(LoadResult r) {
        System.out.println("  Прочитано: " + r.read() + ", додано: " + r.added()
                + ", відкинуто: " + r.rejected().size());
    }
}