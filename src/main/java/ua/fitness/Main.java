package ua.fitness;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.fitness.config.AppConfig;
import ua.fitness.loader.DataLoader;
import ua.fitness.loader.LoadResult;
import ua.fitness.model.Member;
import ua.fitness.model.MembershipPass;
import ua.fitness.repository.MemberRepository;
import ua.fitness.repository.MembershipPassRepository;
import ua.fitness.storage.FileStorage;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;

public class Main {
    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) throws IOException {
        log.info("Starting Lab 6 execution");

        System.out.println("1. Читання конфігурації");
        AppConfig config = AppConfig.fromClasspath("app.properties");
        Path membersFile = Path.of(config.require("data.members.file"));
        Path passesFile = Path.of(config.require("data.passes.file"));
        Path brokenFile = Path.of(config.require("data.broken.file"));
        Path missingFile = Path.of(config.require("data.missing.file"));
        Path savedFile = Path.of(config.require("data.saved.file"));
        System.out.println("Файл учасників: " + membersFile);
        System.out.println("Файл абонементів: " + passesFile);

        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        FileStorage<Member> memberStorage = new FileStorage<>(Member.class);
        MemberRepository members = new MemberRepository();
        DataLoader<Member> memberLoader = new DataLoader<>(memberStorage, members, validator);
        MembershipPassRepository passes = new MembershipPassRepository();
        DataLoader<MembershipPass> passLoader =
                new DataLoader<>(new FileStorage<>(MembershipPass.class), passes, validator);

        System.out.println("\n2. Завантаження JSON з учасниками");
        printResult(memberLoader.load(membersFile));

        System.out.println("\n3. Завантаження YAML з абонементами");
        printResult(passLoader.load(passesFile));

        System.out.println("\n4. Синтаксично битий і неіснуючий файли");
        printResult(memberLoader.load(brokenFile));
        printResult(memberLoader.load(missingFile));

        System.out.println("\n5. Зміна репозиторію й збереження в новий файл");
        members.add(new Member("M-99", "Новий Учасник", LocalDate.of(1990, 1, 1)));
        members.removeByIdentity("M-01");
        memberStorage.save(savedFile, members.findAll());
        System.out.println("Збережено учасників: " + members.size() + " -> " + savedFile);

        System.out.println("\n6. Повторне завантаження збереженого файлу");
        MemberRepository reloaded = new MemberRepository();
        LoadResult again = new DataLoader<>(memberStorage, reloaded, validator).load(savedFile);
        printResult(again);
        System.out.println("Вміст збігається: " + members.findAll().equals(reloaded.findAll()));

        log.info("Lab 6 execution finished successfully");
    }

    private static void printResult(LoadResult r) {
        System.out.println("Прочитано: " + r.read() + ", додано: " + r.added()
                + ", відкинуто: " + r.rejected().size());
        r.rejected().forEach(rec ->
                System.out.println("  відкинуто #" + rec.recordNumber() + ": " + rec.reason()));
    }
}