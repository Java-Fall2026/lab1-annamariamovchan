package ua.fitness.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import ua.fitness.validation.EndAfterStart;

import java.time.LocalDate;
import java.util.Comparator;

@EndAfterStart
public record MembershipPass(
        @NotBlank(message = "Код абонемента не може бути порожнім")
        String passCode,

        @NotNull(message = "Власник абонемента обов'язковий")
        @Valid
        Member member,

        @NotNull(message = "Тип абонемента обов'язковий")
        PassType type,

        @NotNull(message = "Дата початку обов'язкова")
        LocalDate startDate,

        @NotNull(message = "Дата завершення обов'язкова")
        LocalDate endDate,

        @Positive(message = "Ціна має бути строго більшою за нуль")
        double price) implements Comparable<MembershipPass> {

    private static final Comparator<MembershipPass> NATURAL =
            Comparator.comparingDouble(MembershipPass::price)
                    .thenComparing(MembershipPass::passCode)
                    .thenComparing(MembershipPass::type)
                    .thenComparing(MembershipPass::startDate)
                    .thenComparing(MembershipPass::endDate)
                    .thenComparing(Comparator.comparing(MembershipPass::member));

    public static MembershipPass of(String passCode, Member member, PassType type,
                                    LocalDate startDate, LocalDate endDate, double price) {
        return new MembershipPass(passCode, member, type, startDate, endDate, price);
    }

    @Override
    public int compareTo(MembershipPass other) {
        return NATURAL.compare(this, other);
    }
}