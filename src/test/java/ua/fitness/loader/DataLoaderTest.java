package ua.fitness.loader;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.fitness.config.AppConfig;
import ua.fitness.repository.MemberRepository;
import ua.fitness.model.Member;
import ua.fitness.storage.FileStorage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class DataLoaderTest {

    private static Validator validator;

    @TempDir
    Path dir;

    @BeforeAll
    static void createValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private MemberRepository repo;
    private DataLoader<Member> loader;

    private void init() {
        repo = new MemberRepository();
        loader = new DataLoader<>(new FileStorage<>(Member.class), repo, validator);
    }

    private Path write(String name, String content) throws IOException {
        Path file = dir.resolve(name);
        Files.writeString(file, content);
        return file;
    }

    @Test
    @DisplayName("8. Invalid records are rejected, only valid ones reach the repository")
    void invalidRecordsRejected() throws IOException {
        init();
        Path file = write("members.json", """
                [
                  {"taxId":"M-01","fullName":"Olha Koval","birthDate":"2000-05-17"},
                  {"taxId":"M-02","fullName":"Andrii Bondar","birthDate":"1995-03-10"},
                  {"taxId":"M-03","fullName":"","birthDate":"1996-01-01"},
                  {"taxId":"M 04!","fullName":"Bad Id","birthDate":"1994-05-05"}
                ]
                """);

        LoadResult result = loader.load(file);

        assertEquals(4, result.read());
        assertEquals(2, result.added());
        assertEquals(2, result.rejected().size());
        assertEquals(2, repo.size());
        assertEquals(3, result.rejected().get(0).recordNumber());
        assertTrue(result.rejected().get(0).reason().contains("fullName"));
        assertEquals(4, result.rejected().get(1).recordNumber());
        assertTrue(result.rejected().get(1).reason().contains("taxId"));
    }

    @Test
    @DisplayName("9. A record with several problems reports all of them, not only the first")
    void allViolationsReported() throws IOException {
        init();
        Path file = write("members.json", """
                [{"taxId":"M 01!","fullName":"","birthDate":"1996-01-01"}]
                """);

        LoadResult result = loader.load(file);

        String reason = result.rejected().get(0).reason();
        assertTrue(reason.contains("taxId"));
        assertTrue(reason.contains("fullName"));
        assertEquals(0, repo.size());
    }

    @Test
    @DisplayName("10. A duplicate identity is rejected in the result, no exception escapes")
    void duplicateRejected() throws IOException {
        init();
        Path file = write("members.json", """
                [
                  {"taxId":"M-01","fullName":"Olha Koval","birthDate":"2000-05-17"},
                  {"taxId":"M-01","fullName":"Olha Duplicate","birthDate":"1999-01-01"}
                ]
                """);

        LoadResult result = assertDoesNotThrow(() -> loader.load(file));

        assertEquals(2, result.read());
        assertEquals(1, result.added());
        assertEquals(1, result.rejected().size());
        assertEquals(2, result.rejected().get(0).recordNumber());
        assertTrue(result.rejected().get(0).reason().contains("M-01"));
        assertEquals("Olha Koval", repo.findByIdentity("M-01").orElseThrow().fullName());
    }

    @Test
    @DisplayName("11. Broken and missing files do not break loading of other files")
    void brokenAndMissingFiles() throws IOException {
        init();
        Path broken = write("broken.json", "[{\"taxId\": \"M-01\" \"fullName\"");
        Path missing = dir.resolve("not_exists.json");
        Path good = write("good.json", """
                [{"taxId":"M-01","fullName":"Olha Koval","birthDate":"2000-05-17"}]
                """);

        LoadResult brokenResult = assertDoesNotThrow(() -> loader.load(broken));
        LoadResult missingResult = assertDoesNotThrow(() -> loader.load(missing));
        LoadResult goodResult = loader.load(good);

        for (LoadResult failed : new LoadResult[]{brokenResult, missingResult}) {
            assertEquals(0, failed.read());
            assertEquals(0, failed.added());
            assertEquals(1, failed.rejected().size());
            assertEquals(0, failed.rejected().get(0).recordNumber());
        }
        assertEquals(1, goodResult.added());
        assertEquals(1, repo.size());
    }

    @Test
    @DisplayName("12. Missing property key throws an exception that names the key")
    void missingPropertyKey() {
        Properties props = new Properties();
        props.setProperty("data.members.file", "data/members.json");
        AppConfig config = new AppConfig(props);

        assertEquals("data/members.json", config.require("data.members.file"));
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> config.require("data.passes.file"));
        assertTrue(e.getMessage().contains("data.passes.file"));
    }

    @Test
    @DisplayName("13. A saved repository can be loaded again with the same content")
    void saveAndReload() throws IOException {
        init();
        Path source = write("members.json", """
                [
                  {"taxId":"M-01","fullName":"Olha Koval","birthDate":"2000-05-17"},
                  {"taxId":"M-02","fullName":"Andrii Bondar","birthDate":"1995-03-10"}
                ]
                """);
        loader.load(source);
        repo.add(new Member("M-03", "New Member", LocalDate.of(1990, 1, 1)));

        Path saved = dir.resolve("saved.json");
        FileStorage<Member> storage = new FileStorage<>(Member.class);
        storage.save(saved, repo.findAll());

        MemberRepository second = new MemberRepository();
        LoadResult result = new DataLoader<>(storage, second, validator).load(saved);

        assertEquals(3, result.added());
        assertEquals(repo.findAll(), second.findAll());
    }
}