package ua.fitness.api;

import jakarta.servlet.http.HttpServletRequest;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;


public final class QueryParams {
    private final Map<String, String> values = new HashMap<>();


    public QueryParams(HttpServletRequest request, Set<String> allowed) {
        request.getParameterMap().forEach((name, array) -> {
            if (!allowed.contains(name)) {
                throw ApiException.badRequest("Невідомий параметр запиту: " + name
                        + ". Допустимі: " + new TreeSet<>(allowed));
            }
            if (array.length != 1) {
                throw ApiException.badRequest("Параметр вказано кілька разів: " + name);
            }
            values.put(name, array[0]);
        });
    }

    public Optional<String> text(String name) {
        String value = values.get(name);
        if (value == null) {
            return Optional.empty();
        }
        if (value.isBlank()) {
            throw ApiException.badRequest("Параметр " + name + " не може бути порожнім");
        }
        return Optional.of(value);
    }

    public Optional<Integer> integer(String name) {
        return text(name).map(v -> {
            try {
                return Integer.parseInt(v.trim());
            } catch (NumberFormatException e) {
                throw ApiException.badRequest("Параметр " + name + " має бути цілим числом, отримано: " + v);
            }
        });
    }

    public Optional<Double> decimal(String name) {
        return text(name).map(v -> {
            try {
                double parsed = Double.parseDouble(v.trim());
                if (!Double.isFinite(parsed)) {
                    throw new NumberFormatException(v);
                }
                return parsed;
            } catch (NumberFormatException e) {
                throw ApiException.badRequest("Параметр " + name + " має бути числом, отримано: " + v);
            }
        });
    }

    public Optional<LocalDate> date(String name) {
        return text(name).map(v -> {
            try {
                return LocalDate.parse(v.trim());
            } catch (DateTimeParseException e) {
                throw ApiException.badRequest("Параметр " + name + " має бути датою ISO (2026-11-02), отримано: " + v);
            }
        });
    }

    public <E extends Enum<E>> Optional<E> enumValue(String name, Class<E> type) {
        return text(name).map(v -> {
            try {
                return Enum.valueOf(type, v.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw ApiException.badRequest("Невідоме значення параметра " + name + ": " + v
                        + ". Допустимі: " + List.of(type.getEnumConstants()));
            }
        });
    }

    
    public <T> List<T> paginate(List<T> items) {
        int offset = integer("offset").orElse(0);
        int limit = integer("limit").orElse(Integer.MAX_VALUE);
        if (offset < 0) {
            throw ApiException.badRequest("offset не може бути від'ємним, отримано: " + offset);
        }
        if (limit < 1) {
            throw ApiException.badRequest("limit має бути не менше 1, отримано: " + limit);
        }
        return items.stream().skip(offset).limit(limit).toList();
    }
}