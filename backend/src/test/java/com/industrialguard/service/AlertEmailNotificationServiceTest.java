package com.industrialguard.service;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.industrialguard.entity.AlertConfiguration;
import com.industrialguard.entity.SafetyOfficer;
import com.industrialguard.event.AlertCreatedEvent;
import com.industrialguard.model.SafetyOfficerSeverity;
import com.industrialguard.model.Severity;
import com.industrialguard.repository.AlertConfigurationRepository;
import com.industrialguard.repository.SafetyOfficerRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.RestClientException;

@ExtendWith(MockitoExtension.class)
class AlertEmailNotificationServiceTest {
    @Mock
    private AlertConfigurationRepository configurations;

    @Mock
    private SafetyOfficerRepository officers;

    @Mock
    private ResendAlertEmailSender sender;

    private AlertEmailNotificationService service;

    @BeforeEach
    void setUp() {
        service = new AlertEmailNotificationService(configurations, officers, sender);
        when(sender.isConfigured()).thenReturn(true);
        when(configurations.findById(AlertConfiguration.DEFAULT_ID))
                .thenReturn(Optional.of(new AlertConfiguration(AlertConfiguration.DEFAULT_ID, true)));
    }

    @Test
    void routesWarningsToWarningOfficersAndCriticalAlertsToBothLevelsForMatchingSites() {
        SafetyOfficer primary = officer("primary@example.com", SafetyOfficerSeverity.warning, null);
        SafetyOfficer criticalOnly = officer("manager@example.com", SafetyOfficerSeverity.critical, "plant-a");
        SafetyOfficer otherSite = officer("other@example.com", SafetyOfficerSeverity.warning, "plant-b");
        when(officers.findByEnabledTrueOrderByEscalationOrderAscNameAsc())
                .thenReturn(List.of(primary, criticalOnly, otherSite));

        AlertCreatedEvent warning = alert(Severity.warning, "plant-a");
        service.notifyOfficers(warning);
        verify(sender).send(warning, "primary@example.com");
        verify(sender, never()).send(warning, "manager@example.com");
        verify(sender, never()).send(warning, "other@example.com");

        AlertCreatedEvent critical = alert(Severity.critical, "plant-a");
        service.notifyOfficers(critical);
        verify(sender).send(critical, "primary@example.com");
        verify(sender).send(critical, "manager@example.com");
        verify(sender, never()).send(critical, "other@example.com");
    }

    @Test
    void continuesDeliveryWhenOneRecipientsProviderRequestFails() {
        SafetyOfficer first = officer("first@example.com", SafetyOfficerSeverity.warning, null);
        SafetyOfficer second = officer("second@example.com", SafetyOfficerSeverity.warning, null);
        when(officers.findByEnabledTrueOrderByEscalationOrderAscNameAsc()).thenReturn(List.of(first, second));
        AlertCreatedEvent alert = alert(Severity.warning, "plant-a");
        doThrow(new RestClientException("provider unavailable")).when(sender).send(alert, "first@example.com");

        service.notifyOfficers(alert);

        verify(sender).send(alert, "second@example.com");
    }

    private SafetyOfficer officer(String email, SafetyOfficerSeverity minimum, String siteId) {
        return new SafetyOfficer("Officer", email, "Safety Officer", minimum, 1, siteId, true, false);
    }

    private AlertCreatedEvent alert(Severity severity, String siteId) {
        return new AlertCreatedEvent("alert-1", severity, "Test alert", "sensor", "sensor",
                "Zone A", siteId, Instant.now(), "Investigate the signal.", "{\"value\":1}");
    }
}
