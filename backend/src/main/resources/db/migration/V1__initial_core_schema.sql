-- Stage 1 Clean-Slate Core Schema (V1)
-- Contains zero seed credentials or default user inserts.

CREATE TABLE users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(255) NOT NULL,
    full_name VARCHAR(255),
    password VARCHAR(255),
    email VARCHAR(255),
    role VARCHAR(32),
    active BOOLEAN NOT NULL,
    token_version INT,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT uk_users_email UNIQUE (email)
);

CREATE TABLE revoked_tokens (
    id BIGINT NOT NULL AUTO_INCREMENT,
    token_hash VARCHAR(64) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    revoked_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_revoked_tokens_token_hash UNIQUE (token_hash)
);

CREATE TABLE batches (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(255),
    `year` INT,
    start_date DATE,
    PRIMARY KEY (id)
);

CREATE TABLE teacher_profiles (
    user_id BIGINT NOT NULL,
    PRIMARY KEY (user_id),
    CONSTRAINT fk_teacher_profiles_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE sections (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(255),
    batch_id BIGINT,
    teacher_user_id BIGINT,
    PRIMARY KEY (id),
    INDEX idx_sections_batch (batch_id),
    INDEX idx_sections_teacher (teacher_user_id),
    CONSTRAINT fk_sections_batch FOREIGN KEY (batch_id) REFERENCES batches (id),
    CONSTRAINT fk_sections_teacher FOREIGN KEY (teacher_user_id) REFERENCES teacher_profiles (user_id)
);

CREATE TABLE student_profiles (
    user_id BIGINT NOT NULL,
    section_id BIGINT,
    batch_id BIGINT,
    PRIMARY KEY (user_id),
    INDEX idx_student_profiles_section (section_id),
    INDEX idx_student_profiles_batch (batch_id),
    CONSTRAINT fk_student_profiles_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_student_profiles_section FOREIGN KEY (section_id) REFERENCES sections (id),
    CONSTRAINT fk_student_profiles_batch FOREIGN KEY (batch_id) REFERENCES batches (id)
);

CREATE TABLE programming_languages (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(255),
    version VARCHAR(255),
    extension VARCHAR(255),
    icon VARCHAR(255),
    active BOOLEAN NOT NULL,
    judge0_language_id INT,
    PRIMARY KEY (id)
);

CREATE TABLE assignments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(255),
    description LONGTEXT,
    starter_code LONGTEXT,
    teacher_user_id BIGINT,
    language_id BIGINT,
    due_date DATETIME(6),
    max_score INT,
    status VARCHAR(32),
    PRIMARY KEY (id),
    INDEX idx_assignments_teacher (teacher_user_id),
    INDEX idx_assignments_language (language_id),
    INDEX idx_assignments_status (status),
    CONSTRAINT fk_assignments_teacher FOREIGN KEY (teacher_user_id) REFERENCES teacher_profiles (user_id),
    CONSTRAINT fk_assignments_language FOREIGN KEY (language_id) REFERENCES programming_languages (id)
);

CREATE TABLE assignment_sections (
    assignment_id BIGINT NOT NULL,
    section_id BIGINT NOT NULL,
    INDEX idx_assignment_sections_assignment (assignment_id),
    INDEX idx_assignment_sections_section (section_id),
    CONSTRAINT fk_assignment_sections_assignment FOREIGN KEY (assignment_id) REFERENCES assignments (id),
    CONSTRAINT fk_assignment_sections_section FOREIGN KEY (section_id) REFERENCES sections (id)
);

CREATE TABLE submissions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    assignment_id BIGINT,
    student_user_id BIGINT,
    code LONGTEXT,
    submit_at DATETIME(6),
    marks INT,
    feedback VARCHAR(255),
    stdout LONGTEXT,
    stderr LONGTEXT,
    exit_code INT,
    execution_ms BIGINT,
    status VARCHAR(32),
    PRIMARY KEY (id),
    INDEX idx_submissions_student (student_user_id),
    CONSTRAINT uq_submission_assignment_student UNIQUE (assignment_id, student_user_id),
    CONSTRAINT fk_submissions_assignment FOREIGN KEY (assignment_id) REFERENCES assignments (id),
    CONSTRAINT fk_submissions_student FOREIGN KEY (student_user_id) REFERENCES student_profiles (user_id)
);
