package ua.fitness.storage;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ua.fitness.model.Member;
import ua.fitness.model.MembershipPass;
import ua.fitness.model.PassType;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FileStorageTest {

    @TempDir
    Path dir;

    private final Member olha = new Member("M-01", "Olha Koval", LocalDate.of(2000, 5, 17));
    private final Member andrii = new Member("M-02", "Andrii Bondar", LocalDate.of(1995, 3, 10));

    @Test
    @DisplayName("1. JSON: save then load gives an equal list")
    void jsonRoundTrip() throws IOException {
        FileStorage<Member> storage = new FileStorage<>(Member.class);
        Path file = dir.resolve("members.json");

        storage.save(file, List.of(olha, andrii));

        assertEquals(List.of(olha, andrii), storage.load(file));
    }

    @Test
    @DisplayName("2. YAML: save then load gives an equal list (nested object, .yml too)")
    void yamlRoundTrip() throws IOException {
        FileStorage<MembershipPass> storage = new FileStorage<>(MembershipPass.class);
        MembershipPass pass = new MembershipPass("P-01", olha, PassType.STANDARD,
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30), 100.2);
        MembershipPass pass2 = new MembershipPass("P-02", andrii, PassType.VIP,
                LocalDate.of(2026, 2, 1), LocalDate.of(2026, 12, 31), 450.5);

        Path yaml = dir.resolve("passes.yaml");
        storage.save(yaml, List.of(pass, pass2));
        assertEquals(List.of(pass, pass2), storage.load(yaml));

        Path yml = dir.resolve("passes.yml");
        storage.save(yml, List.of(pass));
        assertEquals(List.of(pass), storage.load(yml));
    }

    @Test
    @DisplayName("3. Dates in the saved file are ISO strings, not arrays of numbers")
    void datesAreIsoStrings() throws IOException {
        FileStorage<Member> storage = new FileStorage<>(Member.class);
        Path file = dir.resolve("members.json");

        storage.save(file, List.of(olha));

        JsonNode birthDate = new ObjectMapper().readTree(file.toFile()).get(0).get("birthDate");
        assertTrue(birthDate.isTextual());
        assertEquals("2000-05-17", birthDate.asText());
    }

    @Test
    @DisplayName("4. Unknown file extension throws an exception on load and on save")
    void unknownExtension() {
        FileStorage<Member> storage = new FileStorage<>(Member.class);
        Path file = dir.resolve("members.txt");

        assertThrows(IllegalArgumentException.class, () -> storage.load(file));
        assertThrows(IllegalArgumentException.class, () -> storage.save(file, List.of(olha)));
    }
}