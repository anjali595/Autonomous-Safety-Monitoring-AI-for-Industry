package com.industrialguard.service;

import com.industrialguard.dto.EmergencyContactInput;
import com.industrialguard.dto.EmergencyContactResponse;
import com.industrialguard.dto.SafetyOfficerInput;
import com.industrialguard.dto.SafetyOfficerResponse;
import com.industrialguard.dto.SafetySettingsResponse;
import com.industrialguard.dto.UpdateSafetySettingsRequest;
import com.industrialguard.entity.AlertConfiguration;
import com.industrialguard.entity.EmergencyContact;
import com.industrialguard.entity.SafetyOfficer;
import com.industrialguard.model.SafetyOfficerSeverity;
import com.industrialguard.repository.AlertConfigurationRepository;
import com.industrialguard.repository.EmergencyContactRepository;
import com.industrialguard.repository.SafetyOfficerRepository;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SafetySettingsService {
    private static final String PRIMARY_EMAIL = "abloq1112024@gmail.com";

    private final AlertConfigurationRepository configurations;
    private final SafetyOfficerRepository officers;
    private final EmergencyContactRepository contacts;
    private final boolean emailDeliveryConfigured;

    public SafetySettingsService(
            AlertConfigurationRepository configurations,
            SafetyOfficerRepository officers,
            EmergencyContactRepository contacts,
            @Value("${industrialguard.email.resend-api-key:}") String resendApiKey,
            @Value("${industrialguard.email.from:}") String emailFrom) {
        this.configurations = configurations;
        this.officers = officers;
        this.contacts = contacts;
        this.emailDeliveryConfigured = !resendApiKey.isBlank() && !emailFrom.isBlank();
    }

    @Transactional
    public SafetySettingsResponse get() {
        initializeDefaults();
        return response();
    }

    @Transactional
    public SafetySettingsResponse update(UpdateSafetySettingsRequest request) {
        validate(request);
        configurations.save(new AlertConfiguration(
                AlertConfiguration.DEFAULT_ID, request.emailNotificationsEnabled()));
        officers.deleteAllInBatch();
        contacts.deleteAllInBatch();
        officers.saveAll(request.officers().stream().map(this::officer).toList());
        contacts.saveAll(request.emergencyContacts().stream().map(this::contact).toList());
        return response();
    }

    private void initializeDefaults() {
        if (!configurations.existsById(AlertConfiguration.DEFAULT_ID)) {
            configurations.save(new AlertConfiguration(AlertConfiguration.DEFAULT_ID, true));
        }
        if (officers.count() == 0) {
            officers.save(new SafetyOfficer("Safety Officer", PRIMARY_EMAIL, "Safety Officer",
                    SafetyOfficerSeverity.warning, 1, null, true, true));
        }
        if (contacts.count() == 0) {
            contacts.saveAll(List.of(
                    new EmergencyContact("Emergency response line", "Police / Fire / Medical", "112",
                            "General emergency response; confirm local routing and coverage.", null, true),
                    new EmergencyContact("Fire services", "Fire", "101",
                            "Availability and routing may vary by state or district.", null, true),
                    new EmergencyContact("Ambulance", "Medical", "108",
                            "Availability and routing may vary by state or district.", null, true)));
        }
    }

    private void validate(UpdateSafetySettingsRequest request) {
        long primaryCount = request.officers().stream().filter(SafetyOfficerInput::primaryContact).count();
        if (primaryCount != 1 || request.officers().stream()
                .filter(SafetyOfficerInput::primaryContact).noneMatch(SafetyOfficerInput::enabled)) {
            throw new IllegalArgumentException("Exactly one enabled primary safety officer is required.");
        }
        Set<String> emails = new HashSet<>();
        for (SafetyOfficerInput officer : request.officers()) {
            if (!emails.add(officer.email().trim().toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("Each safety officer must have a unique email address.");
            }
        }
        Set<String> contactPhones = new HashSet<>();
        for (EmergencyContactInput contact : request.emergencyContacts()) {
            String phone = contact.phone().replaceAll("[^0-9+]", "");
            if (!contactPhones.add(phone + "|" + (contact.siteId() == null ? "" : contact.siteId().trim()))) {
                throw new IllegalArgumentException("Emergency contact phone numbers must be unique per site.");
            }
        }
    }

    private SafetyOfficer officer(SafetyOfficerInput input) {
        return new SafetyOfficer(input.name().trim(), input.email().trim().toLowerCase(Locale.ROOT),
                input.role().trim(), input.minimumSeverity(), input.escalationOrder(),
                blankToNull(input.siteId()), input.enabled(), input.primaryContact());
    }

    private EmergencyContact contact(EmergencyContactInput input) {
        return new EmergencyContact(input.name().trim(), input.category().trim(), input.phone().trim(),
                input.notes() == null || input.notes().isBlank() ? null : input.notes().trim(),
                blankToNull(input.siteId()), input.enabled());
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private SafetySettingsResponse response() {
        AlertConfiguration configuration = configurations.findById(AlertConfiguration.DEFAULT_ID)
                .orElseThrow(() -> new IllegalStateException("Alert configuration was not initialized."));
        List<SafetyOfficerResponse> officerResponses = officers.findAllByOrderByEscalationOrderAscNameAsc().stream()
                .map(item -> new SafetyOfficerResponse(item.getId(), item.getName(), item.getEmail(), item.getRole(),
                        item.getMinimumSeverity(), item.getEscalationOrder(), item.getSiteId(),
                        item.isEnabled(), item.isPrimaryContact()))
                .toList();
        List<EmergencyContactResponse> contactResponses = contacts.findAllByOrderByCategoryAscNameAsc().stream()
                .map(item -> new EmergencyContactResponse(item.getId(), item.getName(), item.getCategory(),
                        item.getPhone(), item.getNotes(), item.getSiteId(), item.isEnabled()))
                .toList();
        return new SafetySettingsResponse(configuration.isEmailNotificationsEnabled(), emailDeliveryConfigured,
                officerResponses, contactResponses);
    }
}
