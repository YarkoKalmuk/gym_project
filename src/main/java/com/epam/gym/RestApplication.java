package com.epam.gym;

import com.epam.gym.config.AppConfig;
import com.epam.gym.config.RestWebConfig;
import com.epam.gym.web.RequestTransactionFilter;
import org.apache.catalina.Context;
import org.apache.catalina.Wrapper;
import org.apache.tomcat.util.descriptor.web.FilterDef;
import org.apache.tomcat.util.descriptor.web.FilterMap;
import org.apache.catalina.startup.Tomcat;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.nio.file.Files;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class RestApplication {
    private static final Logger LOG = Logger.getLogger(RestApplication.class.getName());

    private RestApplication() {
    }

    public static void main(String[] args) throws Exception {
        var applicationContext = new AnnotationConfigApplicationContext(AppConfig.class);
        var tomcat = new Tomcat();
        try {
            int port = applicationContext.getEnvironment().getProperty("server.port", Integer.class, 8080);
            tomcat.setPort(port);
            tomcat.getConnector();

            var baseDirectory = Files.createTempDirectory("gym-rest-tomcat-");
            Context servletContext = tomcat.addContext("", baseDirectory.toString());
            registerTransactionFilter(servletContext);
            var webContext = new AnnotationConfigWebApplicationContext();
            webContext.setParent(applicationContext);
            webContext.register(RestWebConfig.class);

            Wrapper dispatcher = Tomcat.addServlet(servletContext, "dispatcher",
                    new DispatcherServlet(webContext));
            dispatcher.setLoadOnStartup(1);
            servletContext.addServletMappingDecoded("/", "dispatcher");

            Runtime.getRuntime().addShutdownHook(new Thread(() -> stop(tomcat, applicationContext),
                    "gym-rest-shutdown"));
            tomcat.start();
            LOG.info("Gym REST server started on port " + port);
            tomcat.getServer().await();
        } catch (Exception exception) {
            stop(tomcat, applicationContext);
            LOG.severe("Gym REST server startup failed");
            throw exception;
        }
    }

    private static void registerTransactionFilter(Context servletContext) {
        var filter = new FilterDef();
        filter.setFilterName("requestTransactionFilter");
        filter.setFilterClass(RequestTransactionFilter.class.getName());
        servletContext.addFilterDef(filter);

        var mapping = new FilterMap();
        mapping.setFilterName("requestTransactionFilter");
        mapping.addURLPattern("/*");
        servletContext.addFilterMapBefore(mapping);
    }

    private static void stop(Tomcat tomcat, AnnotationConfigApplicationContext applicationContext) {
        try {
            tomcat.stop();
            tomcat.destroy();
        } catch (Exception exception) {
            LOG.log(Level.WARNING, "Gym REST server shutdown failed", exception);
        } finally {
            applicationContext.close();
        }
    }
}
