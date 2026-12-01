package ua.fitness.api;

import java.util.List;

public record ApiError(int status, String error, String message, String path, List<Violation> violations) {
    public ApiError {
        violations = violations == null ? List.of() : List.copyOf(violations);
    }
    public record Violation(String field, String message) {
    }
}