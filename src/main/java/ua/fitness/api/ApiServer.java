package ua.fitness.api;

import jakarta.servlet.DispatcherType;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.eclipse.jetty.ee10.servlet.FilterHolder;
import org.eclipse.jetty.ee10.servlet.ServletContextHandler;
import org.eclipse.jetty.ee10.servlet.ServletHolder;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import ua.fitness.json.JsonMappers;
import ua.fitness.repository.MemberRepository;
import ua.fitness.repository.MembershipPassRepository;

import java.util.EnumSet;

public class ApiServer {
    private final int configuredPort;
    private final Server server = new Server();
    private final ServerConnector connector = new ServerConnector(server);
    private final ValidatorFactory validatorFactory = Validation.buildDefaultValidatorFactory();

    public ApiServer(int port, MemberRepository members, MembershipPassRepository passes) {
        this.configuredPort = port;
        connector.setPort(port);
        server.addConnector(connector);

        JsonSupport json = new JsonSupport(JsonMappers.json(), validatorFactory.getValidator());

        ServletContextHandler context = new ServletContextHandler();
        context.setContextPath("/");

        
        EnumSet<DispatcherType> requests = EnumSet.of(DispatcherType.REQUEST);
        context.addFilter(new FilterHolder(new LoggingFilter()), "/*", requests);
        context.addFilter(new FilterHolder(new ErrorHandlingFilter(json)), "/*", requests);

        context.addServlet(new ServletHolder(new MemberServlet(members, json)), MemberServlet.BASE + "/*");
        context.addServlet(new ServletHolder(new MembershipPassServlet(passes, json)), MembershipPassServlet.BASE + "/*");
        context.addServlet(new ServletHolder(new NotFoundServlet()), "/");

        server.setHandler(context);
    }

    public void start() throws Exception {
        server.start();
    }

    public void stop() throws Exception {
        server.stop();
        validatorFactory.close();
    }

    public int port() {
        int local = connector.getLocalPort();
        return local > 0 ? local : configuredPort;
    }
}