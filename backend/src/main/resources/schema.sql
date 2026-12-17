-- PulseGate PostgreSQL Schema (4-Module Unified Architecture)

CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(150) UNIQUE NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS projects (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id BIGINT REFERENCES users(id) ON DELETE CASCADE,
    name VARCHAR(100) NOT NULL,
    target_url VARCHAR(500) NOT NULL,
    api_key VARCHAR(100) UNIQUE NOT NULL,
    environment VARCHAR(30) DEFAULT 'PRODUCTION',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS shield_rules (
    id BIGSERIAL PRIMARY KEY,
    project_id UUID UNIQUE REFERENCES projects(id) ON DELETE CASCADE,
    max_rpm INT DEFAULT 60,
    failure_threshold INT DEFAULT 5,
    recovery_timeout_sec INT DEFAULT 15,
    fallback_message TEXT DEFAULT '{"status":"protected","message":"Service temporarily unavailable. Protected by PulseGate Shield."}'
);

CREATE TABLE IF NOT EXISTS request_logs (
    id BIGSERIAL PRIMARY KEY,
    project_id UUID REFERENCES projects(id) ON DELETE CASCADE,
    endpoint VARCHAR(255) NOT NULL,
    http_method VARCHAR(10) NOT NULL,
    client_ip VARCHAR(50),
    status_code INT NOT NULL,
    latency_ms BIGINT NOT NULL,
    action_taken VARCHAR(30) NOT NULL,
    error_detail TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS doctor_alerts (
    id BIGSERIAL PRIMARY KEY,
    project_id UUID REFERENCES projects(id) ON DELETE CASCADE,
    endpoint VARCHAR(255) NOT NULL,
    alert_type VARCHAR(50) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    status VARCHAR(20) DEFAULT 'ACTIVE',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ai_diagnoses (
    id BIGSERIAL PRIMARY KEY,
    project_id UUID REFERENCES projects(id) ON DELETE CASCADE,
    alert_id BIGINT REFERENCES doctor_alerts(id) ON DELETE SET NULL,
    input_context TEXT NOT NULL,
    root_cause TEXT NOT NULL,
    probable_layer VARCHAR(100) NOT NULL,
    recommended_fix TEXT NOT NULL,
    prevention_tip TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS guardian_actions (
    id BIGSERIAL PRIMARY KEY,
    project_id UUID REFERENCES projects(id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    file_path VARCHAR(300) NOT NULL,
    source_module VARCHAR(50) NOT NULL,
    before_content TEXT NOT NULL,
    after_content TEXT NOT NULL,
    secret_warning TEXT,
    status VARCHAR(25) DEFAULT 'PENDING',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    reviewed_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS incident_memories (
    id BIGSERIAL PRIMARY KEY,
    project_id UUID REFERENCES projects(id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    category VARCHAR(50) NOT NULL,
    content TEXT NOT NULL,
    tags VARCHAR(200),
    secret_detected BOOLEAN DEFAULT FALSE,
    expires_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ui_audit_reports (
    id BIGSERIAL PRIMARY KEY,
    project_id UUID REFERENCES projects(id) ON DELETE CASCADE,
    screen_name VARCHAR(200) NOT NULL,
    source_type VARCHAR(30) NOT NULL,
    craft_score INT NOT NULL,
    slop_findings TEXT NOT NULL,
    design_direction TEXT NOT NULL,
    original_code TEXT NOT NULL,
    polished_code TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
