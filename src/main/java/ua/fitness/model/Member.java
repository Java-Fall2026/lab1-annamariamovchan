package ua.fitness.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ua.fitness.validation.MinAge;

import java.time.LocalDate;
import java.util.Comparator;

public record Member(
        @NotBlank(message = "ІПН або номер паспорта не може бути порожнім")
        @Pattern(regexp = "^[A-Za-z0-9-]*$", message = "Ідентифікатор може містити лише літери, цифри та дефіс")
        String taxId,

        @NotBlank(message = "Повне ім'я не може бути порожнім")
        @Size(max = 100, message = "Повне ім'я не може бути довшим за 100 символів")
        String fullName,

        @NotNull(message = "Дата народження обов'язкова")
        @Past(message = "Дата народження має бути в минулому")
        @MinAge(value = 16, message = "Учаснику має бути щонайменше 16 років")
        LocalDate birthDate) implements Comparable<Member> {

    private static final Comparator<Member> NATURAL = Comparator.comparing(Member::fullName)
            .thenComparing(Member::taxId)
            .thenComparing(Member::birthDate);

    @Override
    public int compareTo(Member other) {
        return NATURAL.compare(this, other);
    }
}