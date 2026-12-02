package ua.fitness.api;

import jakarta.servlet.http.HttpServletRequest;
import ua.fitness.repository.GenericRepository;
import ua.fitness.repository.SortOrder;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;


public final class RequestSupport {
    private RequestSupport() {
    }


    public static Optional<String> identity(HttpServletRequest request) {
        String info = request.getPathInfo(); // already decoded by the container
        if (info == null || info.equals("/")) {
            return Optional.empty();
        }
        String id = info.substring(1);
        if (id.contains("/")) {
            throw ApiException.notFound("Шлях не знайдено: " + request.getRequestURI());
        }
        return Optional.of(id);
    }


    public static String requireIdentity(HttpServletRequest request) {
        return identity(request).orElseThrow(() ->
                ApiException.methodNotAllowed("Метод " + request.getMethod() + " вимагає ідентифікатор у шляху"));
    }


    public static void requireCollection(HttpServletRequest request) {
        if (identity(request).isPresent()) {
            throw ApiException.methodNotAllowed("Метод " + request.getMethod() + " не дозволений для цього шляху");
        }
    }

    public static void requireCrudMethod(HttpServletRequest request) {
        switch (request.getMethod()) {
            case "GET", "POST", "PUT", "DELETE" -> { }
            default -> throw ApiException.methodNotAllowed("Метод " + request.getMethod() + " не підтримується");
        }
    }

  
    public static String location(String base, String identity) {
        return base + "/" + URLEncoder.encode(identity, StandardCharsets.UTF_8).replace("+", "%20");
    }

    
    public static <T> List<T> sorted(QueryParams q, GenericRepository<T> repository,
                                     Map<String, Comparator<T>> sorts) {
        String sort = q.text("sort").orElse(null);
        SortOrder order = q.enumValue("order", SortOrder.class).orElse(null);
        if (sort == null) {
            return order == null ? repository.findAll() : repository.findAllSortedByIdentity(order);
        }
        Comparator<T> comparator = sorts.get(sort);
        if (comparator == null) {
            throw ApiException.badRequest("Невідоме значення sort: " + sort
                    + ". Допустимі: " + new TreeSet<>(sorts.keySet()));
        }
        return repository.findAllSorted(order == SortOrder.DESC ? comparator.reversed() : comparator);
    }

    public static <T> List<T> keepOnly(List<T> ordered, List<T> allowed) {
        Set<T> set = new HashSet<>(allowed);
        return ordered.stream().filter(set::contains).toList();
    }
}