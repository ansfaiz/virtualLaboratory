-- Stage 3: User Registration Lifecycle, Departments, Batch-Scoped Coordinators & In-App Notifications (V3)
-- Incremental evolution on top of V2; preserves existing colleges, users, email_reservations, dean_appointments, batches, and revoked_tokens.

-- ─── 1. User registration review / rejection audit columns ───────────────────
ALTER TABLE users ADD COLUMN rejection_reason VARCHAR(500) NULL;
ALTER TABLE users ADD COLUMN reviewed_by_user_id BIGINT NULL;
ALTER TABLE users ADD COLUMN reviewed_at DATETIME(6) NULL;
ALTER TABLE users ADD CONSTRAINT fk_users_reviewed_by FOREIGN KEY (reviewed_by_user_id) REFERENCES users (id) ON DELETE RESTRICT;

-- ─── 2. College-managed Departments (DEC-08: zero auto-seeding) ──────────────
CREATE TABLE departments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    college_id BIGINT NOT NULL,
    name VARCHAR(120) NOT NULL,
    code VARCHAR(32) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_departments_college_id UNIQUE (college_id, id),
    CONSTRAINT uq_departments_college_code UNIQUE (college_id, code),
    CONSTRAINT uq_departments_college_name UNIQUE (college_id, name),
    CONSTRAINT fk_departments_college FOREIGN KEY (college_id) REFERENCES colleges (id) ON DELETE RESTRICT
);

-- ─── 3. Student profile extensions (DEC-06: Department + College-unique Roll Number) ───
ALTER TABLE student_profiles ADD COLUMN department_id BIGINT NOT NULL;
ALTER TABLE student_profiles ADD COLUMN roll_number VARCHAR(64) NOT NULL;
ALTER TABLE student_profiles ADD CONSTRAINT uq_student_profiles_college_roll UNIQUE (college_id, roll_number);
CREATE INDEX idx_student_profiles_college_dept ON student_profiles (college_id, department_id);
ALTER TABLE student_profiles ADD CONSTRAINT fk_student_profiles_college_department FOREIGN KEY (college_id, department_id) REFERENCES departments (college_id, id) ON DELETE RESTRICT;

-- ─── 4. Teacher profile extensions (DEC-04 / DEC-06: Department + Employee ID + optional Designation) ───
ALTER TABLE teacher_profiles ADD COLUMN department_id BIGINT NOT NULL;
ALTER TABLE teacher_profiles ADD COLUMN employee_id VARCHAR(64) NOT NULL;
ALTER TABLE teacher_profiles ADD COLUMN designation VARCHAR(80) NULL;
ALTER TABLE teacher_profiles ADD CONSTRAINT uq_teacher_profiles_college_employee UNIQUE (college_id, employee_id);
CREATE INDEX idx_teacher_profiles_college_dept ON teacher_profiles (college_id, department_id);
ALTER TABLE teacher_profiles ADD CONSTRAINT fk_teacher_profiles_college_department FOREIGN KEY (college_id, department_id) REFERENCES departments (college_id, id) ON DELETE RESTRICT;

-- ─── 5. Batch-Scoped Coordinator Appointments (DEC-05: 1 active Coordinator per Batch; multi-Batch per Teacher) ───
CREATE TABLE coordinator_appointments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    college_id BIGINT NOT NULL,
    batch_id BIGINT NOT NULL,
    teacher_user_id BIGINT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    appointed_by_user_id BIGINT NOT NULL,
    appointed_at DATETIME(6) NOT NULL,
    revoked_by_user_id BIGINT NULL,
    revoked_at DATETIME(6) NULL,
    revoke_reason VARCHAR(300) NULL,
    active_batch_guard BIGINT GENERATED ALWAYS AS (CASE WHEN active = TRUE THEN batch_id ELSE NULL END),
    PRIMARY KEY (id),
    CONSTRAINT uq_coord_active_batch UNIQUE (active_batch_guard),
    INDEX idx_coord_teacher_active (teacher_user_id, active),
    INDEX idx_coord_college_active (college_id, active),
    CONSTRAINT fk_coord_college_batch FOREIGN KEY (college_id, batch_id) REFERENCES batches (college_id, id) ON DELETE RESTRICT,
    CONSTRAINT fk_coord_college_teacher FOREIGN KEY (college_id, teacher_user_id) REFERENCES teacher_profiles (college_id, user_id) ON DELETE RESTRICT,
    CONSTRAINT fk_coord_appointed_by FOREIGN KEY (appointed_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_coord_revoked_by FOREIGN KEY (revoked_by_user_id) REFERENCES users (id) ON DELETE RESTRICT
);

-- ─── 6. Minimal In-App Notification Bridge (DEC-15 Option A) ────────────────
CREATE TABLE notifications (
    id BIGINT NOT NULL AUTO_INCREMENT,
    college_id BIGINT NULL,
    recipient_user_id BIGINT NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    title VARCHAR(200) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    action_url VARCHAR(255) NULL,
    idempotency_key VARCHAR(160) NOT NULL,
    read_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_notifications_idempotency UNIQUE (idempotency_key),
    INDEX idx_notifications_recipient_read_created (recipient_user_id, read_at, created_at)
);
