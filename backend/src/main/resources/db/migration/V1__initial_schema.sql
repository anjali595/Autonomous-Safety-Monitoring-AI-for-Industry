CREATE TABLE industrial_sites (
    site_id varchar(100) PRIMARY KEY,
    name varchar(120) NOT NULL UNIQUE,
    location varchar(160),
    created_at timestamp with time zone NOT NULL
);

CREATE TABLE sensor_readings (
    id varchar(36) PRIMARY KEY,
    sensor_type varchar(255) NOT NULL,
    reading_value double precision NOT NULL,
    unit varchar(255) NOT NULL,
    zone varchar(255) NOT NULL,
    site_id varchar(255) NOT NULL,
    recorded_at timestamp with time zone NOT NULL,
    data_source varchar(16) NOT NULL DEFAULT 'LIVE'
);
CREATE INDEX idx_sensor_type_time ON sensor_readings (sensor_type, recorded_at);

CREATE TABLE alerts (
    id varchar(36) PRIMARY KEY,
    alert_severity varchar(255) NOT NULL,
    title varchar(255) NOT NULL,
    source varchar(255) NOT NULL,
    source_type varchar(255) NOT NULL,
    zone varchar(255) NOT NULL,
    site_id varchar(255) NOT NULL,
    alert_status varchar(255) NOT NULL,
    recommendation varchar(2000),
    context_json varchar(2000),
    created_at timestamp with time zone NOT NULL
);
CREATE INDEX idx_alert_status_time ON alerts (alert_status, created_at);

CREATE TABLE incidents (
    id varchar(36) PRIMARY KEY,
    incident_number varchar(255) NOT NULL UNIQUE,
    type varchar(255) NOT NULL,
    incident_severity varchar(255) NOT NULL,
    site_id varchar(255) NOT NULL,
    zone varchar(255) NOT NULL,
    description varchar(4000) NOT NULL,
    assigned_to varchar(255),
    incident_status varchar(255) NOT NULL,
    notes_json varchar(12000) NOT NULL,
    timeline_json varchar(12000) NOT NULL,
    created_at timestamp with time zone NOT NULL,
    updated_at timestamp with time zone NOT NULL
);
CREATE INDEX idx_incident_status_time ON incidents (incident_status, created_at);

CREATE TABLE risk_assessments (
    id varchar(36) PRIMARY KEY,
    score integer NOT NULL,
    state varchar(255) NOT NULL,
    site_id varchar(255),
    explanation varchar(2000) NOT NULL,
    contributing_json varchar(4000) NOT NULL,
    assessed_at timestamp with time zone NOT NULL
);
CREATE INDEX idx_risk_time ON risk_assessments (assessed_at);

CREATE TABLE vision_events (
    id varchar(36) PRIMARY KEY,
    event_type varchar(255) NOT NULL,
    class_name varchar(255) NOT NULL,
    confidence double precision NOT NULL,
    violation boolean NOT NULL,
    camera_id varchar(255) NOT NULL,
    zone varchar(255) NOT NULL,
    site_id varchar(255) NOT NULL,
    evidence_ref varchar(255),
    occurred_at timestamp with time zone NOT NULL
);
CREATE INDEX idx_vision_time ON vision_events (occurred_at);

CREATE TABLE sensor_model_predictions (
    id varchar(36) PRIMARY KEY,
    site_id varchar(255) NOT NULL,
    prediction_label varchar(100) NOT NULL,
    target_name varchar(160),
    probabilities_json varchar(2000) NOT NULL,
    features_json varchar(4000) NOT NULL,
    predicted_at timestamp with time zone NOT NULL
);
