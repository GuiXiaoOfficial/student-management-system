-- MySQL 8.4. Review before importing into an empty sms_db.
USE sms_db;

CREATE TABLE class_info (
    id BIGINT NOT NULL AUTO_INCREMENT,
    class_no VARCHAR(32) NOT NULL,
    class_name VARCHAR(100) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_class_no (class_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE student (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_no VARCHAR(32) NOT NULL,
    full_name VARCHAR(80) NOT NULL,
    class_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_student_no (student_no),
    KEY idx_student_class (class_id),
    CONSTRAINT fk_student_class FOREIGN KEY (class_id) REFERENCES class_info (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE teacher (
    id BIGINT NOT NULL AUTO_INCREMENT,
    teacher_no VARCHAR(32) NOT NULL,
    full_name VARCHAR(80) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_teacher_no (teacher_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE course (
    id BIGINT NOT NULL AUTO_INCREMENT,
    course_no VARCHAR(32) NOT NULL,
    course_name VARCHAR(100) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_course_no (course_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sys_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    username VARCHAR(64) NOT NULL,
    password_hash VARCHAR(60) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    user_role ENUM('ADMIN', 'TEACHER', 'STUDENT') NOT NULL,
    student_id BIGINT NULL,
    teacher_id BIGINT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    UNIQUE KEY uq_user_username (username),
    UNIQUE KEY uq_user_student (student_id),
    UNIQUE KEY uq_user_teacher (teacher_id),
    -- Default NO ACTION rejects changes to referenced keys and deletes.
    CONSTRAINT fk_user_student FOREIGN KEY (student_id) REFERENCES student (id),
    CONSTRAINT fk_user_teacher FOREIGN KEY (teacher_id) REFERENCES teacher (id),
    CONSTRAINT chk_user_enabled CHECK (enabled IN (0, 1)),
    CONSTRAINT chk_user_identity CHECK (
        (user_role = 'ADMIN' AND student_id IS NULL AND teacher_id IS NULL)
        OR (user_role = 'TEACHER' AND teacher_id IS NOT NULL AND student_id IS NULL)
        OR (user_role = 'STUDENT' AND student_id IS NOT NULL AND teacher_id IS NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE teaching_assignment (
    id BIGINT NOT NULL AUTO_INCREMENT,
    teacher_id BIGINT NOT NULL,
    course_id BIGINT NOT NULL,
    class_id BIGINT NOT NULL,
    academic_term VARCHAR(24) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_assignment (teacher_id, academic_term, class_id, course_id),
    KEY idx_assignment_course (course_id),
    KEY idx_assignment_class (class_id),
    CONSTRAINT fk_assignment_teacher FOREIGN KEY (teacher_id) REFERENCES teacher (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_assignment_course FOREIGN KEY (course_id) REFERENCES course (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_assignment_class FOREIGN KEY (class_id) REFERENCES class_info (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE grade (
    id BIGINT NOT NULL AUTO_INCREMENT,
    teaching_assignment_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    score DECIMAL(5,2) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_grade_assignment_student (teaching_assignment_id, student_id),
    KEY idx_grade_student (student_id),
    CONSTRAINT fk_grade_assignment FOREIGN KEY (teaching_assignment_id) REFERENCES teaching_assignment (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_grade_student FOREIGN KEY (student_id) REFERENCES student (id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT chk_grade_score CHECK (score BETWEEN 0.00 AND 100.00)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
