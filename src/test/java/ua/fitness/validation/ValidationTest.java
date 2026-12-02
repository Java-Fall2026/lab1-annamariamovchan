package ua.fitness.validation;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import ua.fitness.model.Member;
import ua.fitness.model.MembershipPass;
import ua.fitness.model.PassType;

import java.time.LocalDate;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class ValidationTest {

    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private static Member member() {
        return new Member("M-01", "Olha Koval", LocalDate.of(2000, 5, 17));
    }

    private static MembershipPass pass(LocalDate start, LocalDate end) {
        return new MembershipPass("P-01", member(), PassType.STANDARD, start, end, 100.0);
    }

    static Stream<Arguments> invalidObjects() {
        MembershipPass ok = pass(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30));
        return Stream.of(
                Arguments.of("NotBlank taxId",
                        new Member("", "Olha", LocalDate.of(2000, 1, 1)),
                        "taxId", "ІПН або номер паспорта не може бути порожнім"),
                Arguments.of("Pattern taxId",
                        new Member("M 15!", "Olha", LocalDate.of(2000, 1, 1)),
                        "taxId", "Ідентифікатор може містити лише літери, цифри та дефіс"),
                Arguments.of("NotBlank fullName",
                        new Member("M-01", " ", LocalDate.of(2000, 1, 1)),
                        "fullName", "Повне ім'я не може бути порожнім"),
                Arguments.of("Size fullName",
                        new Member("M-01", "x".repeat(101), LocalDate.of(2000, 1, 1)),
                        "fullName", "Повне ім'я не може бути довшим за 100 символів"),
                Arguments.of("NotNull birthDate",
                        new Member("M-01", "Olha", null),
                        "birthDate", "Дата народження обов'язкова"),
                Arguments.of("Past birthDate",
                        new Member("M-01", "Olha", LocalDate.now().plusYears(1)),
                        "birthDate", "Дата народження має бути в минулому"),
                Arguments.of("MinAge birthDate",
                        new Member("M-01", "Olha", LocalDate.now().minusYears(10)),
                        "birthDate", "Учаснику має бути щонайменше 16 років"),
                Arguments.of("NotBlank passCode",
                        new MembershipPass("", member(), PassType.VIP, ok.startDate(), ok.endDate(), 10.0),
                        "passCode", "Код абонемента не може бути порожнім"),
                Arguments.of("NotNull member",
                        new MembershipPass("P-01", null, PassType.VIP, ok.startDate(), ok.endDate(), 10.0),
                        "member", "Власник абонемента обов'язковий"),
                Arguments.of("NotNull type",
                        new MembershipPass("P-01", member(), null, ok.startDate(), ok.endDate(), 10.0),
                        "type", "Тип абонемента обов'язковий"),
                Arguments.of("Positive price",
                        new MembershipPass("P-01", member(), PassType.VIP, ok.startDate(), ok.endDate(), 0),
                        "price", "Ціна має бути строго більшою за нуль"),
                Arguments.of("Valid nested member",
                        new MembershipPass("P-01", new Member("M-01", "", LocalDate.of(2000, 1, 1)),
                                PassType.VIP, ok.startDate(), ok.endDate(), 10.0),
                        "member.fullName", "Повне ім'я не може бути порожнім")
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidObjects")
    @DisplayName("5. Each standard annotation reports the expected field and message")
    void standardAnnotationsCatchInvalidValues(String name, Object invalid, String field, String message) {
        Set<ConstraintViolation<Object>> violations = validator.validate(invalid);

        Set<String> paths = violations.stream()
                .map(v -> v.getPropertyPath().toString())
                .collect(Collectors.toSet());
        Set<String> messages = violations.stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.toSet());

        assertEquals(Set.of(field), paths);
        assertTrue(messages.contains(message), "messages were: " + messages);
    }

    @Test
    @DisplayName("6a. Custom @EndAfterStart: a valid pass has no violations")
    void endAfterStartValid() {
        assertTrue(validator.validate(pass(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 2))).isEmpty());
    }

    @Test
    @DisplayName("6b. Custom @EndAfterStart: end before or equal to start is rejected on endDate")
    void endAfterStartInvalid() {
        for (LocalDate end : new LocalDate[]{LocalDate.of(2025, 12, 31), LocalDate.of(2026, 1, 1)}) {
            Set<ConstraintViolation<MembershipPass>> violations =
                    validator.validate(pass(LocalDate.of(2026, 1, 1), end));

            assertEquals(1, violations.size());
            ConstraintViolation<MembershipPass> v = violations.iterator().next();
            assertEquals("endDate", v.getPropertyPath().toString());
            assertEquals("Дата завершення має бути строго пізніше за дату початку", v.getMessage());
        }
    }

    @Test
    @DisplayName("7. A fully valid member and pass have no violations")
    void validObjectsPass() {
        assertTrue(validator.validate(member()).isEmpty());
        assertTrue(validator.validate(pass(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30))).isEmpty());
    }
}