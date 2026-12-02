package ua.fitness.api;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import ua.fitness.model.MembershipPass;
import ua.fitness.model.PassType;
import ua.fitness.repository.MembershipPassRepository;

import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MembershipPassServlet extends HttpServlet {
    public static final String BASE = "/api/passes";
    private static final String STATS = "stats";

    private static final Set<String> PARAMS =
            Set.of("sort", "order", "limit", "offset", "owner", "minPrice", "maxPrice", "type");

    private static final Map<String, Comparator<MembershipPass>> SORTS = Map.of(
            "price", Comparator.comparingDouble(MembershipPass::price).thenComparing(MembershipPass::compareTo),
            "endDate", Comparator.comparing(MembershipPass::endDate).thenComparing(MembershipPass::compareTo),
            "startDate", Comparator.comparing(MembershipPass::startDate).thenComparing(MembershipPass::compareTo),
            "passCode", Comparator.comparing(MembershipPass::passCode).thenComparing(MembershipPass::compareTo),
            "owner", Comparator.comparing((MembershipPass p) -> p.member().fullName())
                    .thenComparing(MembershipPass::compareTo));

    private final MembershipPassRepository repository;
    private final JsonSupport json;

    public MembershipPassServlet(MembershipPassRepository repository, JsonSupport json) {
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
        } else if (id.equals(STATS)) {
            json.write(resp, 200, repository.averagePriceByType());
        } else {
            MembershipPass pass = repository.findByIdentity(id)
                    .orElseThrow(() -> ApiException.notFound("Абонемент не знайдено: " + id));
            json.write(resp, 200, pass);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        RequestSupport.requireCollection(req);
        MembershipPass pass = json.readValid(req, MembershipPass.class);
        repository.add(pass);
        resp.setHeader("Location", RequestSupport.location(BASE, repository.identityOf(pass)));
        json.write(resp, 201, pass);
    }

    @Override
    protected void doPut(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String id = RequestSupport.requireIdentity(req);
        MembershipPass pass = json.readValid(req, MembershipPass.class);
        if (!id.equals(repository.identityOf(pass))) {
            throw ApiException.badRequest("Ідентичність у тілі не збігається з {id} у шляху: " + id);
        }
        if (!repository.replace(pass)) {
            throw ApiException.notFound("Абонемент не знайдено: " + id);
        }
        json.write(resp, 200, pass);
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) {
        String id = RequestSupport.requireIdentity(req);
        if (!repository.removeByIdentity(id)) {
            throw ApiException.notFound("Абонемент не знайдено: " + id);
        }
        resp.setStatus(204);
    }

    private List<MembershipPass> list(HttpServletRequest req) {
        QueryParams q = new QueryParams(req, PARAMS);
        List<MembershipPass> result = RequestSupport.sorted(q, repository, SORTS);

        String owner = q.text("owner").orElse(null);
        if (owner != null) {
            result = RequestSupport.keepOnly(result, repository.findByOwnerNameContaining(owner));
        }

        Double min = q.decimal("minPrice").orElse(null);
        Double max = q.decimal("maxPrice").orElse(null);
        if (min != null || max != null) {
            double lo = min == null ? 0.0 : min;
            double hi = max == null ? Double.MAX_VALUE : max;
            if (lo > hi) {
                throw ApiException.badRequest("minPrice не може бути більшою за maxPrice");
            }
            result = RequestSupport.keepOnly(result, repository.findByPriceBetween(lo, hi));
        }

        PassType type = q.enumValue("type", PassType.class).orElse(null);
        if (type != null) {
            result = RequestSupport.keepOnly(result,
                    repository.findByTypeAndMinPrice(type, min == null ? 0.0 : min));
        }
        return q.paginate(result);
    }
}