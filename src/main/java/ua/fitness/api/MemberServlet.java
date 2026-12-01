package ua.fitness.api;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ua.fitness.model.Member;
import ua.fitness.repository.MemberRepository;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;


public class MemberServlet extends HttpServlet {
    public static final String BASE = "/api/members";

    private static final Set<String> PARAMS =
            Set.of("sort", "order", "limit", "offset", "name", "bornFrom", "bornTo");

    
    private static final Map<String, Comparator<Member>> SORTS = Map.of(
            "name", Comparator.comparing(Member::fullName).thenComparing(Member::compareTo),
            "birthDate", Comparator.comparing(Member::birthDate).thenComparing(Member::compareTo),
            "taxId", Comparator.comparing(Member::taxId).thenComparing(Member::compareTo));

    private final MemberRepository repository;
    private final JsonSupport json;

    public MemberServlet(MemberRepository repository, JsonSupport json) {
        this.repository = repository;
        this.json = json;
    }

    @Override
    protected void service(HttpServletRequest req, HttpServletResponse resp)
            throws ServletException, IOException {
        RequestSupport.requireCrudMethod(req);
        super.service(req, resp);
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String id = RequestSupport.identity(req).orElse(null);
        if (id == null) {
            json.write(resp, 200, list(req));
            return;
        }
        Member member = repository.findByIdentity(id)
                .orElseThrow(() -> ApiException.notFound("Учасника не знайдено: " + id));
        json.write(resp, 200, member);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        RequestSupport.requireCollection(req);
        Member member = json.readValid(req, Member.class);
        repository.add(member); // a duplicate throws DuplicateIdentityException -> 409
        resp.setHeader("Location", RequestSupport.location(BASE, repository.identityOf(member)));
        json.write(resp, 201, member);
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String id = RequestSupport.requireIdentity(req);
        Member member = json.readValid(req, Member.class);
        if (!id.equals(repository.identityOf(member))) {
            throw ApiException.badRequest("Ідентичність у тілі не збігається з {id} у шляху: " + id);
        }
        if (!repository.replace(member)) {
            throw ApiException.notFound("Учасника не знайдено: " + id);
        }
        json.write(resp, 200, member);
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) {
        String id = RequestSupport.requireIdentity(req);
        if (!repository.removeByIdentity(id)) {
            throw ApiException.notFound("Учасника не знайдено: " + id);
        }
        resp.setStatus(204);
    }

    private List<Member> list(HttpServletRequest req) {
        QueryParams q = new QueryParams(req, PARAMS);
        List<Member> result = RequestSupport.sorted(q, repository, SORTS);

        String name = q.text("name").orElse(null);
        if (name != null) {
            result = RequestSupport.keepOnly(result, repository.findByNameContaining(name));
        }

        LocalDate from = q.date("bornFrom").orElse(null);
        LocalDate to = q.date("bornTo").orElse(null);
        if (from != null || to != null) {
            LocalDate lo = from == null ? LocalDate.MIN : from;
            LocalDate hi = to == null ? LocalDate.MAX : to;
            if (lo.isAfter(hi)) {
                throw ApiException.badRequest("bornFrom не може бути пізніше за bornTo");
            }
            result = RequestSupport.keepOnly(result, repository.findByBirthDateBetween(lo, hi));
        }
        return q.paginate(result);
    }
}