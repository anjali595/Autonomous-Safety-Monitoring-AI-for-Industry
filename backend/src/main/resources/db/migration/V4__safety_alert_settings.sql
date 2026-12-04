CREATE TABLE alert_configuration (
    id varchar(32) PRIMARY KEY,
    email_notifications_enabled boolean NOT NULL
);

CREATE TABLE safety_officers (
    id varchar(36) PRIMARY KEY,
    name varchar(100) NOT NULL,
    email varchar(254) NOT NULL UNIQUE,
    role varchar(80) NOT NULL,
    minimum_severity varchar(20) NOT NULL,
    escalation_order integer NOT NULL,
    site_id varchar(100),
    enabled boolean NOT NULL,
    primary_contact boolean NOT NULL
);

CREATE INDEX idx_safety_officer_route
    ON safety_officers (enabled, site_id, minimum_severity, escalation_order);

CREATE INDEX idx_alert_site_status_time
    ON alerts (site_id, alert_status, created_at);

CREATE TABLE emergency_contacts (
    id varchar(36) PRIMARY KEY,
    name varchar(100) NOT NULL,
    category varchar(60) NOT NULL,
    phone varchar(32) NOT NULL,
    notes varchar(500),
    site_id varchar(100),
    enabled boolean NOT NULL
);

INSERT INTO alert_configuration (id, email_notifications_enabled)
VALUES ('default', true);

INSERT INTO safety_officers (
    id, name, email, role, minimum_severity, escalation_order, site_id, enabled, primary_contact
) VALUES (
    '00000000-0000-4000-8000-000000000001', 'Safety Officer', 'abloq1112024@gmail.com',
    'Safety Officer', 'warning', 1, NULL, true, true
);

INSERT INTO emergency_contacts (id, name, category, phone, notes, site_id, enabled) VALUES
    ('00000000-0000-4000-8000-000000000011', 'Emergency response line',
     'Police / Fire / Medical', '112', 'General emergency response; confirm local routing and coverage.', NULL, true),
    ('00000000-0000-4000-8000-000000000012', 'Fire services',
     'Fire', '101', 'Availability and routing may vary by state or district.', NULL, true),
    ('00000000-0000-4000-8000-000000000013', 'Ambulance',
     'Medical', '108', 'Availability and routing may vary by state or district.', NULL, true);
