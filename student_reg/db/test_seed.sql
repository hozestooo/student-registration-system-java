CREATE TABLE student_registration (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    password VARCHAR(255) NOT NULL,
    access_type INT NOT NULL,
    last_name VARCHAR(100),
    first_name VARCHAR(100),
    middle_name VARCHAR(100),
    sex VARCHAR(16),
    course VARCHAR(32),
    dept VARCHAR(32),
    enrolling_status INT NOT NULL DEFAULT 0,
    plm_email VARCHAR(255),
    personal_email VARCHAR(255),
    mobile_number VARCHAR(32),
    last_edit VARCHAR(32),
    year VARCHAR(32),
    semester VARCHAR(64),
    enroll_year VARCHAR(32),
    enroll_sem VARCHAR(64)
);

CREATE TABLE bscpe_syllabus (
    syllabus_id INT AUTO_INCREMENT PRIMARY KEY,
    year VARCHAR(32) NOT NULL,
    semester VARCHAR(64) NOT NULL,
    subject_code VARCHAR(32) NOT NULL,
    subject_title VARCHAR(255) NOT NULL,
    units DECIMAL(4, 1) NOT NULL,
    precoreq VARCHAR(255)
);

INSERT INTO student_registration VALUES
    ('2023-00101', 'Pass@2026', 1, 'Santos', 'Alex', 'Reyes', 'Female',
     'BSCpE', 'CET', 0, 'alex.santos@plm.edu.ph', 'alex.santos@example.test',
     '09171234567', '12-18-2026', 'Year 1', '1st Semester', NULL, NULL),
    ('', '', 1, 'Blank', 'Credential', '', 'Female', 'BSCpE', 'CET', 0,
     '', '', '', '12-18-2026', 'Year 1', '1st Semester', NULL, NULL),
    ('2023-00301', 'Summer@2026', 1, 'Reyes', 'Jamie', 'Cruz', 'Male',
     'BSCpE', 'CET', 0, 'jamie.reyes@plm.edu.ph', 'jamie.reyes@example.test',
     '09179876543', '12-18-2026', 'Year 3', '2nd Semester', NULL, NULL);

INSERT INTO bscpe_syllabus (year, semester, subject_code, subject_title, units, precoreq) VALUES
    ('Year 1', '2nd Semester', 'MATH102', 'Differential Calculus', 3.0, 'MATH101'),
    ('Year 3', 'Summer (For Year 3 only)', 'CPE301S', 'Summer Design Project', 3.0, 'CPE301'),
    ('Year 3', 'Summer (For Year 3 only)', 'CPE302S', 'Engineering Internship', 3.0, 'None');
