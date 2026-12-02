package ua.fitness.api;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ua.fitness.json.JsonMappers;
import ua.fitness.model.Member;
import ua.fitness.repository.MemberRepository;
import ua.fitness.repository.MembershipPassRepository;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

class ApiServerTest {

    private final ObjectMapper mapper = JsonMappers.json();
    private final HttpClient client = HttpClient.newHttpClient();

    private MemberRepository members;
    private MembershipPassRepository passes;
    private ApiServer server;
    private String base;

    @BeforeEach
    void startServer() throws Exception {
        members = new MemberRepository();
        passes = new MembershipPassRepository();
        members.add(new Member("M-01", "Olha Koval", LocalDate.of(2000, 5, 17)));
        members.add(new Member("M-02", "Andrii Bondar", LocalDate.of(1995, 3, 10)));
        members.add(new Member("M-03", "Olha Melnyk", LocalDate.of(1990, 1, 1)));

        server = new ApiServer(0, members, passes);
        server.start();
        base = "http://localhost:" + server.port();
    }

    @AfterEach
    void stopServer() throws Exception {
        server.stop();
    }

    

    private HttpResponse<String> get(String path) throws Exception {
        return send(HttpRequest.newBuilder(URI.create(base + path)).GET().build());
    }

    private HttpResponse<String> delete(String path) throws Exception {
        return send(HttpRequest.newBuilder(URI.create(base + path)).DELETE().build());
    }

    private HttpResponse<String> post(String path, String contentType, String body) throws Exception {
        return send(request(path, contentType).POST(publisher(body)).build());
    }

    private HttpResponse<String> put(String path, String body) throws Exception {
        return send(request(path, "application/json").PUT(publisher(body)).build());
    }

    private HttpRequest.Builder request(String path, String contentType) {
        return HttpRequest.newBuilder(URI.create(base + path)).header("Content-Type", contentType);
    }

    private static HttpRequest.BodyPublisher publisher(String body) {
        return HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8);
    }

    private HttpResponse<String> send(HttpRequest request) throws IOException, InterruptedException {
        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private static String memberJson(String taxId, String name, String birthDate) {
        return "{\"taxId\":\"" + taxId + "\",\"fullName\":\"" + name + "\",\"birthDate\":\"" + birthDate + "\"}";
    }

    private List<String> taxIds(String body) throws IOException {
        List<String> ids = new ArrayList<>();
        mapper.readTree(body).forEach(node -> ids.add(node.get("taxId").asText()));
        return ids;
    }

    private ApiError error(HttpResponse<String> response) throws IOException {
        return mapper.readValue(response.body(), ApiError.class);
    }


    @Test
    @DisplayName("1. GET collection: 200, array of expected length, JSON content type with UTF-8")
    void getCollection() throws Exception {
        HttpResponse<String> response = get("/api/members");

        assertEquals(200, response.statusCode());
        JsonNode array = mapper.readTree(response.body());
        assertTrue(array.isArray());
        assertEquals(3, array.size());
        String contentType = response.headers().firstValue("Content-Type").orElse("").toLowerCase();
        assertTrue(contentType.contains("application/json"), contentType);
        assertTrue(contentType.contains("charset=utf-8"), contentType);
    }

    @Test
    @DisplayName("2. GET by identity: 200 for existing, 404 with ApiError for missing")
    void getById() throws Exception {
        HttpResponse<String> found = get("/api/members/M-01");
        assertEquals(200, found.statusCode());
        assertEquals("Olha Koval", mapper.readTree(found.body()).get("fullName").asText());

        HttpResponse<String> missing = get("/api/members/M-999");
        assertEquals(404, missing.statusCode());
        ApiError error = error(missing);
        assertEquals(404, error.status());
        assertEquals("Not Found", error.error());
        assertEquals("/api/members/M-999", error.path());
        assertTrue(error.violations().isEmpty());
    }

    @Test
    @DisplayName("3. POST valid object: 201, Location, and GET by Location returns the same object")
    void postValid() throws Exception {
        HttpResponse<String> created = post("/api/members", "application/json",
                memberJson("M-100", "New Member", "1990-03-09"));

        assertEquals(201, created.statusCode());
        String location = created.headers().firstValue("Location").orElseThrow();
        assertEquals("/api/members/M-100", location);

        HttpResponse<String> loaded = get(location);
        assertEquals(200, loaded.statusCode());
        assertEquals(mapper.readTree(created.body()), mapper.readTree(loaded.body()));
        assertEquals(4, members.size());
    }

    @Test
    @DisplayName("4. POST invalid object: 400 with all violations, including the custom annotation")
    void postInvalid() throws Exception {
        String body = "{\"passCode\":\"\","
                + "\"member\":{\"taxId\":\"M-01\",\"fullName\":\"Olha Koval\",\"birthDate\":\"2000-05-17\"},"
                + "\"type\":\"VIP\",\"startDate\":\"2026-12-31\",\"endDate\":\"2026-01-01\",\"price\":-5}";

        HttpResponse<String> response = post("/api/passes", "application/json", body);

        assertEquals(400, response.statusCode());
        ApiError error = error(response);
        assertEquals(3, error.violations().size());
        List<String> fields = error.violations().stream().map(ApiError.Violation::field).toList();
        assertEquals(List.of("endDate", "passCode", "price"), fields); // endDate comes from @EndAfterStart
        assertEquals(0, passes.size());
    }

    @Test
    @DisplayName("5. POST duplicate: 409 and the repository size is unchanged")
    void postDuplicate() throws Exception {
        HttpResponse<String> response = post("/api/members", "application/json",
                memberJson("M-01", "Duplicate", "1990-01-01"));

        assertEquals(409, response.statusCode());
        assertEquals(409, error(response).status());
        assertEquals(3, members.size());
    }

    @Test
    @DisplayName("6. POST syntactically broken JSON: 400, not 500")
    void postBrokenJson() throws Exception {
        HttpResponse<String> response = post("/api/members", "application/json",
                "{\"taxId\": \"M-101\" \"fullName\": \"Broken\"");

        assertEquals(400, response.statusCode());
        assertEquals(400, error(response).status());
        assertEquals(3, members.size());
    }

    @Test
    @DisplayName("7. POST with Content-Type text/plain: 415")
    void postWrongContentType() throws Exception {
        HttpResponse<String> response = post("/api/members", "text/plain",
                memberJson("M-103", "Text", "1990-01-01"));

        assertEquals(415, response.statusCode());
        assertEquals(415, error(response).status());
        assertEquals(3, members.size());
    }

    @Test
    @DisplayName("8. PUT: existing 200 and change visible, missing 404, identity mismatch 400")
    void putCases() throws Exception {
        HttpResponse<String> updated = put("/api/members/M-01", memberJson("M-01", "Renamed", "2000-05-17"));
        assertEquals(200, updated.statusCode());
        assertEquals("Renamed", mapper.readTree(get("/api/members/M-01").body()).get("fullName").asText());

        HttpResponse<String> missing = put("/api/members/M-404", memberJson("M-404", "Nobody", "1990-01-01"));
        assertEquals(404, missing.statusCode());
        assertEquals(3, members.size());

        HttpResponse<String> mismatch = put("/api/members/M-01", memberJson("M-02", "Other", "1990-01-01"));
        assertEquals(400, mismatch.statusCode());
        assertEquals("Andrii Bondar", members.findByIdentity("M-02").orElseThrow().fullName());
    }

    @Test
    @DisplayName("9. DELETE: 204, then GET gives 404")
    void deleteThenGet() throws Exception {
        HttpResponse<String> deleted = delete("/api/members/M-01");
        assertEquals(204, deleted.statusCode());
        assertEquals("", deleted.body());

        assertEquals(404, get("/api/members/M-01").statusCode());
        assertEquals(404, delete("/api/members/M-01").statusCode());
    }

    @Test
    @DisplayName("10. Unsupported method and unknown path answer in the ApiError format")
    void methodNotAllowedAndUnknownPath() throws Exception {
        HttpResponse<String> notAllowed = delete("/api/members");
        assertEquals(405, notAllowed.statusCode());
        assertEquals(405, error(notAllowed).status());
        assertEquals("Method Not Allowed", error(notAllowed).error());

        HttpResponse<String> unknown = get("/api/unknown");
        assertEquals(404, unknown.statusCode());
        assertEquals(404, error(unknown).status());
        assertTrue(unknown.headers().firstValue("Content-Type").orElse("").contains("application/json"));
    }

    @Test
    @DisplayName("11. order=ASC and order=DESC are mutually reversed; unknown sort gives 400")
    void sortOrders() throws Exception {
        List<String> asc = taxIds(get("/api/members?sort=name&order=ASC").body());
        List<String> desc = taxIds(get("/api/members?sort=name&order=DESC").body());

        assertEquals(List.of("M-02", "M-01", "M-03"), asc);
        List<String> reversed = new ArrayList<>(asc);
        Collections.reverse(reversed);
        assertEquals(reversed, desc);

        assertEquals(400, get("/api/members?sort=abc").statusCode());
        assertEquals(400, get("/api/members?order=SIDEWAYS").statusCode());
        assertEquals(400, get("/api/members?limit=-5").statusCode());
        assertEquals(400, get("/api/members?limit=abc").statusCode());
    }

    @Test
    @DisplayName("12. Range filter and pagination return the expected subset")
    void filterAndPagination() throws Exception {
        List<String> range = taxIds(get("/api/members?bornFrom=1990-01-01&bornTo=1995-12-31&sort=taxId").body());
        assertEquals(List.of("M-02", "M-03"), range);

        List<String> page = taxIds(get("/api/members?sort=taxId&order=ASC&limit=1&offset=1").body());
        assertEquals(List.of("M-02"), page);

        List<String> byName = taxIds(get("/api/members?name=olha&sort=taxId").body());
        assertEquals(List.of("M-01", "M-03"), byName);
    }

    @Test
    @DisplayName("13. Ukrainian text survives POST and GET unchanged")
    void cyrillicRoundTrip() throws Exception {
        String name = "Тарас Шевченко";
        post("/api/members", "application/json", memberJson("M-200", name, "1990-03-09"));

        HttpResponse<String> response = get("/api/members/M-200");

        assertEquals(200, response.statusCode());
        assertEquals(name, mapper.readTree(response.body()).get("fullName").asText());
    }

    @Test
    @DisplayName("14. Unknown query parameter is rejected with 400")
    void unknownParameter() throws Exception {
        HttpResponse<String> response = get("/api/members?colour=red");

        assertEquals(400, response.statusCode());
        assertTrue(error(response).message().contains("colour"));
    }

    @Test
    @DisplayName("15. Parallel POSTs with one identity: exactly one 201, the rest 409, one object stored")
    void parallelPosts() {
        int requests = 12;
        List<CompletableFuture<HttpResponse<String>>> futures = new ArrayList<>();
        for (int i = 0; i < requests; i++) {
            HttpRequest request = request("/api/members", "application/json")
                    .POST(publisher(memberJson("M-777", "Racer " + i, "1990-01-01")))
                    .build();
            futures.add(client.sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)));
        }

        List<Integer> statuses = futures.stream().map(f -> f.join().statusCode()).toList();

        assertEquals(1, statuses.stream().filter(s -> s == 201).count(), statuses.toString());
        assertEquals(requests - 1, statuses.stream().filter(s -> s == 409).count(), statuses.toString());
        assertEquals(4, members.size());
    }
}