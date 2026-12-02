package ua.fitness.loader;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.fitness.exception.DuplicateIdentityException;
import ua.fitness.repository.GenericRepository;
import ua.fitness.storage.FileStorage;

import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;


public class DataLoader<T> {
    private static final Logger log = LoggerFactory.getLogger(DataLoader.class);

    private final FileStorage<T> storage;
    private final GenericRepository<T> repository;
    private final Validator validator;

    public DataLoader(FileStorage<T> storage, GenericRepository<T> repository, Validator validator) {
        if (storage == null || repository == null || validator == null) {
            throw new IllegalArgumentException("storage, repository and validator must not be null");
        }
        this.storage = storage;
        this.repository = repository;
        this.validator = validator;
    }

  
    public LoadResult load(Path file) {
        List<T> items;
        try {
            items = storage.load(file);
        } catch (NoSuchFileException e) {
            log.error("File not found: {}", file);
            LoadResult failed = new LoadResult(0, 0,
                    List.of(new RejectedRecord(0, "File not found: " + file)));
            logSummary(file, failed);
            return failed;
        } catch (IOException e) {
            log.error("Cannot read file {}: {}", file, firstLine(e));
            LoadResult failed = new LoadResult(0, 0,
                    List.of(new RejectedRecord(0, "File could not be read: " + firstLine(e))));
            logSummary(file, failed);
            return failed;
            }

        List<RejectedRecord> rejected = new ArrayList<>();
        int added = 0;
        for (int i = 0; i < items.size(); i++) {
            int number = i + 1;
            T item = items.get(i);
            if (item == null) {
                rejected.add(reject(file, number, "Empty record"));
                continue;
            }
            Set<ConstraintViolation<T>> violations = validator.validate(item);
            if (!violations.isEmpty()) {
                rejected.add(reject(file, number, describe(violations)));
                continue;
            }
            try {
                repository.add(item);
                added++;
            } catch (DuplicateIdentityException e) {
                rejected.add(new RejectedRecord(number, e.getMessage()));
            }
        }
        LoadResult result = new LoadResult(items.size(), added, rejected);
        logSummary(file, result);
        return result;
    }

    private RejectedRecord reject(Path file, int number, String reason) {
        log.warn("Rejected record #{} in {}: {}", number, file, reason);
        return new RejectedRecord(number, reason);
    }

    private String describe(Set<ConstraintViolation<T>> violations) {
        return violations.stream()
                .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                .sorted()
                .collect(Collectors.joining("; "));
    }

    private static String firstLine(Exception e) {
        String message = e.getMessage();
        return message == null ? e.getClass().getSimpleName() : message.lines().findFirst().orElse(message);
    }

    private static void logSummary(Path file, LoadResult r) {
        log.info("File {}: read {}, added {}, rejected {}", file, r.read(), r.added(), r.rejected().size());
    }
}