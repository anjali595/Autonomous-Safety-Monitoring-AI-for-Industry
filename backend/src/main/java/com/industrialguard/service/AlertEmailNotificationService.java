package com.industrialguard.service;

import com.industrialguard.entity.AlertConfiguration;
import com.industrialguard.entity.SafetyOfficer;
import com.industrialguard.event.AlertCreatedEvent;
import com.industrialguard.model.Severity;
import com.industrialguard.model.SafetyOfficerSeverity;
import com.industrialguard.repository.AlertConfigurationRepository;
import com.industrialguard.repository.SafetyOfficerRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.client.RestClientException;

@Component
public class AlertEmailNotificationService {
    private static final Logger logger = LoggerFactory.getLogger(AlertEmailNotificationService.class);

    private final AlertConfigurationRepository configurations;
    private final SafetyOfficerRepository officers;
    private final ResendAlertEmailSender sender;

    public AlertEmailNotificationService(
            AlertConfigurationRepository configurations,
            SafetyOfficerRepository officers,
            ResendAlertEmailSender sender) {
        this.configurations = configurations;
        this.officers = officers;
        this.sender = sender;
    }

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void notifyOfficers(AlertCreatedEvent alert) {
        if (!sender.isConfigured()) {
            logger.warn("Alert email delivery is not configured; alert {} was not emailed.", alert.alertId());
            return;
        }
        boolean enabled = configurations.findById(AlertConfiguration.DEFAULT_ID)
                .map(AlertConfiguration::isEmailNotificationsEnabled)
                .orElse(true);
        if (!enabled) return;

        for (SafetyOfficer officer : officers.findByEnabledTrueOrderByEscalationOrderAscNameAsc()) {
            boolean appliesToSite = officer.getSiteId() == null || officer.getSiteId().equals(alert.siteId());
            boolean appliesToSeverity = officer.getMinimumSeverity() == SafetyOfficerSeverity.warning
                    || alert.severity() == Severity.critical;
            if (!appliesToSite || !appliesToSeverity) continue;
            try {
                sender.send(alert, officer.getEmail());
            } catch (RestClientException exception) {
                logger.error("Alert email delivery failed for alert {}.", alert.alertId(), exception);
            }
        }
    }
}
