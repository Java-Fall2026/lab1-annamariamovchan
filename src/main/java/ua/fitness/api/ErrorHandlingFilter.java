package ua.fitness.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.eclipse.jetty.http.HttpStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ua.fitness.exception.DuplicateIdentityException;

import java.io.IOException;

public class ErrorHandlingFilter implements Filter {
    private static final Logger log = LoggerFactory.getLogger(ErrorHandlingFilter.class);

    private final JsonSupport json;

    public ErrorHandlingFilter(JsonSupport json) {
        this.json = json;
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;
        try {
            chain.doFilter(req, res);
        } catch (Exception e) {
            Throwable cause = (e instanceof ServletException && e.getCause() != null) ? e.getCause() : e;
            ApiError error = toApiError(cause, request.getRequestURI());
            if (!response.isCommitted()) {
                response.reset();
            }
            json.write(response, error.status(), error);
        }
    }

    private ApiError toApiError(Throwable cause, String path) {
        if (cause instanceof ValidationFailedException v) {
            return build(v.status(), v.getMessage(), path, v);
        }
        if (cause instanceof ApiException a) {
            return build(a.status(), a.getMessage(), path, null);
        }
        if (cause instanceof DuplicateIdentityException) {
            return build(409, "Об'єкт з такою ідентичністю вже існує", path, null);
        }
        if (cause instanceof JsonProcessingException) {
            return build(400, "Тіло запиту не є коректним JSON або має невірну структуру", path, null);
        }
        log.error("Unexpected error on {}", path, cause);
        return build(500, "Внутрішня помилка сервера", path, null);
    }

    private static ApiError build(int status, String message, String path, ValidationFailedException v) {
        return new ApiError(status, HttpStatus.getMessage(status), message, path,
                v == null ? null : v.violations());
    }
}