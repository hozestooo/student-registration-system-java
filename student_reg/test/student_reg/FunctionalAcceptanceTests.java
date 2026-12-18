package student_reg;

import static org.junit.jupiter.api.Assertions.*;

import java.io.FileReader;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.h2.tools.RunScript;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class FunctionalAcceptanceTests {
    private static final AtomicInteger DATABASE_NUMBER = new AtomicInteger();

    private Connection connection;
    private StudentRegistrationHarness app;

    @BeforeEach
    void setUp() throws Exception {
        String database = "registration_test_" + DATABASE_NUMBER.incrementAndGet();
        connection = java.sql.DriverManager.getConnection(
                "jdbc:h2:mem:" + database
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1;NON_KEYWORDS=YEAR");
        RunScript.execute(connection, new FileReader("db/test_seed.sql"));
        app = new StudentRegistrationHarness(connection);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (connection != null) {
            connection.close();
        }
    }

    @Test
    @DisplayName("AT-01 / TC-01: valid student login")
    void at01ValidLogin() throws SQLException {
        assertTrue(app.login("2023-00101", "Pass@2026"));
    }

    @Test
    @DisplayName("AT-02 / TC-03: wrong password is rejected")
    void at02WrongPassword() throws SQLException {
        assertFalse(app.login("2023-00101", "Wrong@2026"));
    }

    @Test
    @DisplayName("AT-03 / TC-05 / DEF-04: empty credentials are rejected")
    void at03EmptyCredentials() throws SQLException {
        assertFalse(app.login("", ""));
    }

    @Test
    @DisplayName("AT-04 / TC-06 / DEF-01: SQL injection does not bypass login")
    void at04SqlInjectionRejected() throws SQLException {
        String payload = "' OR '1'='1";
        assertFalse(app.login(payload, payload));
    }

    @Test
    @DisplayName("AT-05 / TC-07: valid unique student registration")
    void at05ValidRegistration() throws SQLException {
        assertTrue(app.register(newStudent("2026-00501", "Pass@2026", "Pass@2026")));
        assertTrue(app.login("2026-00501", "Pass@2026"));
    }

    @Test
    @DisplayName("AT-06 / TC-09: mismatched registration passwords are rejected")
    void at06PasswordMismatch() throws SQLException {
        assertFalse(app.register(newStudent("2026-00502", "Pass@2026", "Other@2026")));
        assertNull(app.profile("2026-00502"));
    }

    @Test
    @DisplayName("AT-07 / TC-10: duplicate user ID is rejected")
    void at07DuplicateId() {
        assertThrows(SQLException.class, () -> app.register(
                newStudent("2023-00101", "New@2026", "New@2026")));
    }

    @Test
    @DisplayName("AT-08 / TC-15: profile values match the database")
    void at08ProfileRead() throws SQLException {
        StudentRegistrationHarness.Profile profile = app.profile("2023-00101");
        assertNotNull(profile);
        assertAll(
                () -> assertEquals("Santos", profile.lastName()),
                () -> assertEquals("Alex", profile.firstName()),
                () -> assertEquals("Reyes", profile.middleName()),
                () -> assertEquals("Female", profile.sex()),
                () -> assertEquals("BSCpE", profile.course()),
                () -> assertEquals("alex.santos@example.test", profile.personalEmail()),
                () -> assertEquals("09171234567", profile.mobileNumber()),
                () -> assertEquals("Year 1", profile.year()),
                () -> assertEquals("1st Semester", profile.semester()),
                () -> assertEquals("Not Enrolled", profile.status()));
    }

    @Test
    @DisplayName("AT-09 / TC-17 / DEF-08: contact and email updates persist")
    void at09ContactUpdate() throws SQLException {
        assertEquals(1, app.updateContact("2023-00101", "new@example.test",
                "09170001111", "12-19-2026"));
        StudentRegistrationHarness.Profile updated = app.profile("2023-00101");
        assertEquals("new@example.test", updated.personalEmail());
        assertEquals("09170001111", updated.mobileNumber());
    }

    @Test
    @DisplayName("AT-10 / TC-20: Year 1 first semester advances to second semester")
    void at10YearOneProgression() {
        assertEquals(new StudentRegistrationHarness.Term("Year 1", "2nd Semester"),
                StudentRegistrationHarness.nextTerm("Year 1", "1st Semester"));
    }

    @Test
    @DisplayName("AT-11 / TC-21: Year 3 second semester advances to summer")
    void at11YearThreeSummerProgression() {
        assertEquals(new StudentRegistrationHarness.Term(
                "Year 3", "Summer (For Year 3 only)"),
                StudentRegistrationHarness.nextTerm("Year 3", "2nd Semester"));
    }

    @Test
    @DisplayName("AT-12 / TC-24 / DEF-02: database failure is not reported as success")
    void at12DatabaseFailureDoesNotReportSuccess() throws SQLException {
        Connection failingConnection = (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(), new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if ("createStatement".equals(method.getName())) {
                        throw new SQLException("simulated database outage");
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
        StudentRegistrationHarness failingApp =
                new StudentRegistrationHarness(failingConnection);

        StudentRegistrationHarness.EnrollmentOutcome outcome =
                failingApp.attemptEnrollment("2023-00301",
                        new StudentRegistrationHarness.Term("Year 3",
                                "Summer (For Year 3 only)"), "12-19-2026");
        assertFalse(outcome.successReported());
    }

    @Test
    @DisplayName("WF-01: register, login, and verify saved profile")
    void wf01RegisterLoginProfile() throws SQLException {
        StudentRegistrationHarness.Student student =
                newStudent("2026-00501", "Pass@2026", "Pass@2026");
        assertTrue(app.register(student));
        assertTrue(app.login(student.id(), student.password()));
        StudentRegistrationHarness.Profile profile = app.profile(student.id());
        assertEquals("Morgan", profile.lastName());
        assertEquals("morgan@example.test", profile.personalEmail());
        assertEquals("09175550101", profile.mobileNumber());
    }

    @Test
    @DisplayName("WF-02: preview Year 3 summer subjects and enroll")
    void wf02PreviewAndEnrollSummer() throws SQLException {
        StudentRegistrationHarness.Profile profile = app.profile("2023-00301");
        StudentRegistrationHarness.Term term =
                StudentRegistrationHarness.nextTerm(profile.year(), profile.semester());
        List<StudentRegistrationHarness.Subject> subjects =
                app.preview(term.year(), term.semester());
        assertFalse(subjects.isEmpty());

        StudentRegistrationHarness.EnrollmentOutcome outcome =
                app.attemptEnrollment(profile.id(), term, "12-19-2026");
        assertTrue(outcome.databaseWriteSucceeded());
        assertEquals("Enrolled", app.profile(profile.id()).status());
    }

    @Test
    @DisplayName("WF-03 / DEF-01: reject SQLi, allow valid login, block repeat enrollment")
    void wf03SqlInjectionAndDuplicateEnrollment() throws SQLException {
        String payload = "' OR '1'='1";
        boolean injectedLoginAccepted = app.login(payload, payload);
        boolean validLoginAccepted = app.login("2023-00301", "Summer@2026");
        StudentRegistrationHarness.EnrollmentOutcome repeat =
                app.attemptEnrollment("2023-00301",
                        new StudentRegistrationHarness.Term("Year 3",
                                "Summer (For Year 3 only)"), "12-20-2026");

        assertAll(
                () -> assertFalse(injectedLoginAccepted, "DEF-01: raw SQL accepts the payload"),
                () -> assertTrue(validLoginAccepted),
                () -> assertFalse(repeat.databaseWriteSucceeded(),
                        "The current handler has no duplicate-enrollment guard"));
    }

    private static StudentRegistrationHarness.Student newStudent(
            String id, String password, String confirmation) {
        return new StudentRegistrationHarness.Student(id, password, confirmation,
                "Morgan", "Taylor", "Lee", "Female", "taylor.morgan@plm.edu.ph",
                "morgan@example.test", "09175550101", "12-19-2026",
                "Year 1", "1st Semester");
    }
}
