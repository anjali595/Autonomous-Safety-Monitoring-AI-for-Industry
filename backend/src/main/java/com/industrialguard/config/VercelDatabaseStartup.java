package com.industrialguard.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Profile("vercel-demo")
public class VercelDatabaseStartup extends OncePerRequestFilter implements ApplicationRunner {
    private static final long MIGRATION_WAIT_SECONDS = 45;

    private final DataSource dataSource;
    private final CountDownLatch migrationFinished = new CountDownLatch(1);
    private volatile boolean migrationSucceeded;

    public VercelDatabaseStartup(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            Flyway.configure()
                    .dataSource(dataSource)
                    .locations("classpath:db/migration", "classpath:db/vercel-demo-migration")
                    .load()
                    .migrate();
            migrationSucceeded = true;
        } finally {
            migrationFinished.countDown();
        }
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        try {
            if (!migrationFinished.await(MIGRATION_WAIT_SECONDS, TimeUnit.SECONDS) || !migrationSucceeded) {
                response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
                response.setHeader("Retry-After", "3");
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.getWriter().write("{\"error\":\"Database initialization is incomplete. Retry shortly.\"}");
                return;
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.setHeader("Retry-After", "3");
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("{\"error\":\"Database initialization is incomplete. Retry shortly.\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }
}
