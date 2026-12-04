package com.industrialguard.service;

import com.industrialguard.event.AlertCreatedEvent;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

@Component
public class ResendAlertEmailSender {
    private final RestClient restClient;
    private final String apiKey;
    private final String from;

    public ResendAlertEmailSender(
            @Value("${industrialguard.email.resend-api-key:}") String apiKey,
            @Value("${industrialguard.email.from:}") String from) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(10));
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
        this.apiKey = apiKey;
        this.from = from;
    }

    public boolean isConfigured() {
        return !apiKey.isBlank() && !from.isBlank();
    }

    public void send(AlertCreatedEvent alert, String recipient) {
        String title = alert.title().replaceAll("[\\r\\n]+", " ");
        String subject = "[" + alert.severity().name().toUpperCase() + "] " + title;
        String html = "<h2>" + escape(alert.title()) + "</h2>"
                + "<p><strong>Severity:</strong> " + escape(alert.severity().name()) + "</p>"
                + "<p><strong>Site / zone:</strong> " + escape(alert.siteId()) + " / " + escape(alert.zone()) + "</p>"
                + "<p><strong>Source:</strong> " + escape(alert.source()) + " (" + escape(alert.sourceType()) + ")</p>"
                + "<p><strong>Time:</strong> " + escape(alert.createdAt().toString()) + "</p>"
                + "<p><strong>Recommended action:</strong> " + escape(alert.recommendation()) + "</p>"
                + (alert.contextJson() == null ? "" : "<p><strong>Event details:</strong></p><pre>"
                        + escape(alert.contextJson()) + "</pre>");
        restClient.post()
                .uri("https://api.resend.com/emails")
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("from", from, "to", List.of(recipient), "subject", subject, "html", html))
                .retrieve()
                .toBodilessEntity();
    }

    private String escape(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
