-- Stage 2 Clean-Slate Multi-Tenant Schema & Role Standardization (V2)
-- Prototype V1 records are disposable; drops conflicting V1 tables in reverse FK order
-- and recreates the multi-tenant Stage 2 schema with ON DELETE RESTRICT composite FKs.
-- Preserves revoked_tokens from V1. Contains zero seed credentials.

-- ─── Phase A: Drop conflicting V1 tables in reverse FK order ─────────────────
DROP TABLE IF EXISTS submissions;
DROP TABLE IF EXISTS assignment_sections;
DROP TABLE IF EXISTS assignments;
DROP TABLE IF EXISTS student_profiles;
DROP TABLE IF EXISTS sections;
DROP TABLE IF EXISTS teacher_profiles;
DROP TABLE IF EXISTS batches;
DROP TABLE IF EXISTS users;
DROP TABLE IF EXISTS programming_languages;

-- ─── Phase B: Dependency-safe creation of Stage 2 schema ─────────────────────
CREATE TABLE email_reservations (
    email VARCHAR(190) NOT NULL,
    owner_type VARCHAR(32) NOT NULL,
    owner_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL,
    expires_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (email),
    INDEX idx_email_reservations_owner (owner_type, owner_id),
    INDEX idx_email_reservations_status_expires (status, expires_at)
);

CREATE TABLE colleges (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(180) NOT NULL,
    code VARCHAR(64) NOT NULL,
    official_email VARCHAR(190) NOT NULL,
    website_url VARCHAR(255) NULL,
    address VARCHAR(400) NULL,
    status VARCHAR(32) NOT NULL,
    approved_by_user_id BIGINT NOT NULL,
    approved_at DATETIME(6) NOT NULL,
    suspended_at DATETIME(6) NULL,
    suspension_reason VARCHAR(500) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_colleges_code UNIQUE (code),
    CONSTRAINT uq_colleges_official_email UNIQUE (official_email),
    INDEX idx_colleges_status (status)
);

CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    college_id BIGINT NULL,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(190) NOT NULL,
    password VARCHAR(100) NOT NULL,
    role VARCHAR(32) NOT NULL,
    account_status VARCHAR(32) NOT NULL,
    token_version INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT uq_users_college_id UNIQUE (college_id, id),
    INDEX idx_users_college_role_status (college_id, role, account_status),
    CONSTRAINT fk_users_college FOREIGN KEY (college_id) REFERENCES colleges (id) ON DELETE RESTRICT
);

ALTER TABLE colleges
    ADD CONSTRAINT fk_colleges_approved_by FOREIGN KEY (approved_by_user_id) REFERENCES users (id) ON DELETE RESTRICT;

CREATE TABLE college_registration_requests (
    id BIGINT NOT NULL AUTO_INCREMENT,
    college_name VARCHAR(180) NOT NULL,
    college_code VARCHAR(64) NOT NULL,
    official_email VARCHAR(190) NOT NULL,
    website_url VARCHAR(255) NULL,
    address VARCHAR(400) NULL,
    applicant_name VARCHAR(120) NOT NULL,
    applicant_email VARCHAR(190) NOT NULL,
    applicant_password_hash VARCHAR(100) NOT NULL,
    applicant_designation VARCHAR(80) NULL,
    applicant_phone VARCHAR(30) NULL,
    status VARCHAR(32) NOT NULL,
    rejection_reason VARCHAR(500) NULL,
    reviewed_by_user_id BIGINT NULL,
    reviewed_at DATETIME(6) NULL,
    approved_college_id BIGINT NULL,
    expires_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    pending_college_code VARCHAR(64) GENERATED ALWAYS AS (CASE WHEN status = 'PENDING' THEN college_code ELSE NULL END),
    PRIMARY KEY (id),
    CONSTRAINT uq_crr_pending_college_code UNIQUE (pending_college_code),
    INDEX idx_crr_status_created (status, created_at),
    INDEX idx_crr_applicant_email (applicant_email),
    INDEX idx_crr_status_expires (status, expires_at),
    CONSTRAINT fk_crr_reviewed_by FOREIGN KEY (reviewed_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_crr_approved_college FOREIGN KEY (approved_college_id) REFERENCES colleges (id) ON DELETE RESTRICT
);

CREATE TABLE dean_appointments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    college_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    designation VARCHAR(80) NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    appointed_by_user_id BIGINT NOT NULL,
    appointed_at DATETIME(6) NOT NULL,
    revoked_by_user_id BIGINT NULL,
    revoked_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    active_user_guard BIGINT GENERATED ALWAYS AS (CASE WHEN active = TRUE THEN user_id ELSE NULL END),
    active_college_guard BIGINT GENERATED ALWAYS AS (CASE WHEN active = TRUE THEN college_id ELSE NULL END),
    PRIMARY KEY (id),
    CONSTRAINT uq_dean_active_user UNIQUE (college_id, active_user_guard),
    CONSTRAINT uq_dean_active_college UNIQUE (active_college_guard),
    INDEX idx_dean_college_active (college_id, active),
    CONSTRAINT fk_dean_college_user FOREIGN KEY (college_id, user_id) REFERENCES users (college_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_dean_appointed_by FOREIGN KEY (appointed_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_dean_revoked_by FOREIGN KEY (revoked_by_user_id) REFERENCES users (id) ON DELETE RESTRICT
);

CREATE TABLE batches (
    id BIGINT NOT NULL AUTO_INCREMENT,
    college_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    `year` INT NOT NULL,
    start_date DATE NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_batches_college_id UNIQUE (college_id, id),
    CONSTRAINT uq_batches_college_name_year UNIQUE (college_id, name, `year`),
    CONSTRAINT fk_batches_college FOREIGN KEY (college_id) REFERENCES colleges (id) ON DELETE RESTRICT
);

CREATE TABLE teacher_profiles (
    user_id BIGINT NOT NULL,
    college_id BIGINT NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT uq_teacher_profiles_college_user UNIQUE (college_id, user_id),
    CONSTRAINT fk_teacher_profiles_college_user FOREIGN KEY (college_id, user_id) REFERENCES users (college_id, id) ON DELETE RESTRICT
);

CREATE TABLE sections (
    id BIGINT NOT NULL AUTO_INCREMENT,
    college_id BIGINT NOT NULL,
    name VARCHAR(80) NOT NULL,
    batch_id BIGINT NOT NULL,
    teacher_user_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_sections_college_id UNIQUE (college_id, id),
    CONSTRAINT uq_sections_college_batch_name UNIQUE (college_id, batch_id, name),
    INDEX idx_sections_batch (batch_id),
    INDEX idx_sections_teacher (teacher_user_id),
    CONSTRAINT fk_sections_college_batch FOREIGN KEY (college_id, batch_id) REFERENCES batches (college_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_sections_college_teacher FOREIGN KEY (college_id, teacher_user_id) REFERENCES teacher_profiles (college_id, user_id) ON DELETE RESTRICT
);

CREATE TABLE student_profiles (
    user_id BIGINT NOT NULL,
    college_id BIGINT NOT NULL,
    batch_id BIGINT NULL,
    section_id BIGINT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT uq_student_profiles_college_user UNIQUE (college_id, user_id),
    INDEX idx_student_profiles_college_batch_section (college_id, batch_id, section_id),
    CONSTRAINT fk_student_profiles_college_user FOREIGN KEY (college_id, user_id) REFERENCES users (college_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_student_profiles_college_batch FOREIGN KEY (college_id, batch_id) REFERENCES batches (college_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_student_profiles_college_section FOREIGN KEY (college_id, section_id) REFERENCES sections (college_id, id) ON DELETE RESTRICT
);

CREATE TABLE programming_languages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(64) NOT NULL,
    version VARCHAR(32) NOT NULL,
    extension VARCHAR(16) NOT NULL,
    icon VARCHAR(32) NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    judge0_language_id INT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_programming_languages_name_version UNIQUE (name, version)
);

CREATE TABLE assignments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    college_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    description LONGTEXT NOT NULL,
    starter_code LONGTEXT NULL,
    teacher_user_id BIGINT NOT NULL,
    language_id BIGINT NOT NULL,
    due_date DATETIME(6) NULL,
    max_score INT NOT NULL DEFAULT 100,
    status VARCHAR(32) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_assignments_college_id UNIQUE (college_id, id),
    INDEX idx_assignments_college_teacher_status (college_id, teacher_user_id, status),
    INDEX idx_assignments_language (language_id),
    CONSTRAINT fk_assignments_college_teacher FOREIGN KEY (college_id, teacher_user_id) REFERENCES teacher_profiles (college_id, user_id) ON DELETE RESTRICT,
    CONSTRAINT fk_assignments_language FOREIGN KEY (language_id) REFERENCES programming_languages (id) ON DELETE RESTRICT
);

CREATE TABLE assignment_sections (
    id BIGINT NOT NULL AUTO_INCREMENT,
    college_id BIGINT NOT NULL,
    assignment_id BIGINT NOT NULL,
    section_id BIGINT NOT NULL,
    assigned_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_assignment_sections_pair UNIQUE (assignment_id, section_id),
    INDEX idx_assignment_sections_college_section (college_id, section_id),
    CONSTRAINT fk_as_college_assignment FOREIGN KEY (college_id, assignment_id) REFERENCES assignments (college_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_as_college_section FOREIGN KEY (college_id, section_id) REFERENCES sections (college_id, id) ON DELETE RESTRICT
);

CREATE TABLE submissions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    college_id BIGINT NOT NULL,
    assignment_id BIGINT NOT NULL,
    student_user_id BIGINT NOT NULL,
    code LONGTEXT NOT NULL,
    submit_at DATETIME(6) NOT NULL,
    marks INT NULL,
    feedback VARCHAR(2000) NULL,
    stdout LONGTEXT NULL,
    stderr LONGTEXT NULL,
    exit_code INT NULL,
    execution_ms BIGINT NULL,
    status VARCHAR(32) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_submissions_college_id UNIQUE (college_id, id),
    CONSTRAINT uq_submission_assignment_student UNIQUE (assignment_id, student_user_id),
    INDEX idx_submissions_college_assignment_status (college_id, assignment_id, status),
    INDEX idx_submissions_student (student_user_id),
    CONSTRAINT fk_submissions_college_assignment FOREIGN KEY (college_id, assignment_id) REFERENCES assignments (college_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_submissions_college_student FOREIGN KEY (college_id, student_user_id) REFERENCES student_profiles (college_id, user_id) ON DELETE RESTRICT
);
