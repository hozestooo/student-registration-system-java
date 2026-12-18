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

class ExtendedScenarioTests {
    private static final AtomicInteger DATABASE_NUMBER = new AtomicInteger();

    private Connection connection;
    private StudentRegistrationHarness app;

    @BeforeEach
    void setUp() throws Exception {
        String database = "registration_extended_" + DATABASE_NUMBER.incrementAndGet();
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
    @DisplayName("TC-04: unknown User ID is rejected")
    void unknownLoginIdIsRejected() throws SQLException {
        assertFalse(app.login("2099-99999", "Pass@2026"));
    }

    @Test
    @DisplayName("TC-29 / DEF-05: faculty role is not accepted as a student login")
    void facultyRoleIsRejected() throws SQLException {
        connection.createStatement().executeUpdate(
                "INSERT INTO student_registration VALUES "
                + "('faculty-001','Faculty@2026',2,'Faculty','Fran','','Female',"
                + "'BSCpE','CET',0,'faculty@plm.edu.ph','faculty@example.test',"
                + "'09170000000','12-18-2026','Year 1','1st Semester',NULL,NULL)");

        assertFalse(app.login("faculty-001", "Faculty@2026"),
                "A non-student role must not authenticate as a student");
    }

    @Test
    @DisplayName("TC-30: login propagates JDBC connection errors")
    void loginDatabaseFailureIsVisible() {
        Connection failingConnection = failingConnection("createStatement");
        assertThrows(SQLException.class,
                () -> StudentRegistrationLogic.authenticate(
                        failingConnection, "2023-00101", "Pass@2026"));
    }

    @Test
    @DisplayName("TC-08 / DEF-06: registration rejects blank mandatory fields")
    void blankMandatoryRegistrationFieldsAreRejected() throws SQLException {
        StudentRegistrationHarness.Student blank = student(
                "2026-00601", "", "", "", "", "Female",
                "", "", "", "Year 1", "1st Semester");

        assertFalse(app.register(blank));
    }

    @Test
    @DisplayName("TC-11 / DEF-07: registration rejects malformed email")
    void malformedRegistrationEmailIsRejected() throws SQLException {
        StudentRegistrationHarness.Student malformedEmail = student(
                "2026-00602", "Pass@2026", "Morgan", "Taylor",
                "Lee", "Female", "not-an-email", "morgan@example.test",
                "09175550101", "Year 1", "1st Semester");

        assertFalse(app.register(malformedEmail));
    }

    @Test
    @DisplayName("TC-12: valid 10-digit contact number is stored")
    void tenDigitContactNumberIsStored() throws SQLException {
        assertTrue(app.register(student("2026-00603", "Pass@2026", "Morgan",
                "Taylor", "Lee", "Female", "taylor@plm.edu.ph",
                "morgan@example.test", "1234567890", "Year 1", "1st Semester")));
        assertEquals("1234567890", app.profile("2026-00603").mobileNumber());
    }

    @Test
    @DisplayName("TC-12: valid 12-digit contact number is stored")
    void twelveDigitContactNumberIsStored() throws SQLException {
        assertTrue(app.register(student("2026-00604", "Pass@2026", "Morgan",
                "Taylor", "Lee", "Female", "taylor@plm.edu.ph",
                "morgan@example.test", "123456789012", "Year 1", "1st Semester")));
        assertEquals("123456789012", app.profile("2026-00604").mobileNumber());
    }

    @Test
    @DisplayName("TC-13 / DEF-10: apostrophe in student name is safely registered")
    void apostropheInNameIsStored() throws SQLException {
        StudentRegistrationHarness.Student apostropheName = student("2026-00605",
                "Pass@2026", "O'Connor", "Alex", "R", "Male",
                "alex@plm.edu.ph", "alex@example.test", "1234567890",
                "Year 1", "1st Semester");

        assertTrue(app.register(apostropheName));
        assertEquals("O'Connor", app.profile("2026-00605").lastName());
    }

    @Test
    @DisplayName("TC-13 / DEF-10: Year 1 with Summer is rejected")
    void yearOneSummerCombinationIsRejected() throws SQLException {
        StudentRegistrationHarness.Student invalidTerm = student("2026-00606",
                "Pass@2026", "Morgan", "Taylor", "Lee", "Female",
                "taylor@plm.edu.ph", "morgan@example.test", "1234567890",
                "Year 1", "Summer (For Year 3 only)");

        assertFalse(app.register(invalidTerm));
    }

    @Test
    @DisplayName("TC-31: Male registration path persists its selected gender")
    void maleRegistrationPersists() throws SQLException {
        assertTrue(app.register(student("2026-00607", "Pass@2026", "Morgan",
                "Taylor", "Lee", "Male", "taylor@plm.edu.ph",
                "morgan@example.test", "1234567890", "Year 1", "1st Semester")));
        assertEquals("Male", app.profile("2026-00607").sex());
    }

    @Test
    @DisplayName("TC-32: Female registration path persists its selected gender")
    void femaleRegistrationPersists() throws SQLException {
        assertTrue(app.register(student("2026-00608", "Pass@2026", "Morgan",
                "Taylor", "Lee", "Female", "taylor@plm.edu.ph",
                "morgan@example.test", "1234567890", "Year 1", "1st Semester")));
        assertEquals("Female", app.profile("2026-00608").sex());
    }

    @Test
    @DisplayName("TC-37: nonexistent profile ID returns no record")
    void nonexistentProfileIsAbsent() throws SQLException {
        assertNull(app.profile("2099-99999"));
    }

    @Test
    @DisplayName("TC-38: profile reports status 0 as Not Enrolled")
    void zeroEnrollmentStatusIsNotEnrolled() throws SQLException {
        assertEquals("Not Enrolled", app.profile("2023-00101").status());
    }

    @Test
    @DisplayName("TC-39: profile reports status 1 as Enrolled")
    void oneEnrollmentStatusIsEnrolled() throws SQLException {
        StudentRegistrationHarness.EnrollmentOutcome outcome = app.attemptEnrollment(
                "2023-00101", new StudentRegistrationHarness.Term(
                        "Year 1", "2nd Semester"), "12-19-2026");

        assertTrue(outcome.databaseWriteSucceeded());
        assertEquals("Enrolled", app.profile("2023-00101").status());
    }

    @Test
    @DisplayName("TC-40: syllabus lookup returns matching subjects")
    void matchingSyllabusRecordsAreReturned() throws SQLException {
        List<StudentRegistrationHarness.Subject> subjects =
                app.preview("Year 1", "2nd Semester");

        assertEquals(1, subjects.size());
        assertEquals("MATH102", subjects.get(0).code());
    }

    @Test
    @DisplayName("TC-41 / TC-25: syllabus lookup for an empty period returns no rows")
    void emptySyllabusLookupReturnsNoRows() throws SQLException {
        assertTrue(app.preview("Year 4", "2nd Semester").isEmpty());
    }

    @Test
    @DisplayName("TC-18 / DEF-07: invalid profile contact data is rejected")
    void invalidContactUpdateIsRejected() throws SQLException {
        int updatedRows = app.updateContact("2023-00101",
                "invalid-email", "not-a-phone", "12-19-2026");

        assertEquals(0, updatedRows);
    }

    @Test
    @DisplayName("TC-43: profile update exposes JDBC failures")
    void profileUpdateDatabaseFailureIsVisible() {
        Connection failingConnection = failingConnection("createStatement");
        assertThrows(SQLException.class, () -> StudentRegistrationLogic.updateContact(
                failingConnection, "2023-00101", "new@example.test",
                "09170001111", "12-19-2026"));
    }

    @Test
    @DisplayName("Enrollment: all academic periods progress through graduation")
    void completeAcademicProgression() {
        String[][] periods = {
            {"Year 1", "1st Semester"},
            {"Year 1", "2nd Semester"},
            {"Year 2", "1st Semester"},
            {"Year 2", "2nd Semester"},
            {"Year 3", "1st Semester"},
            {"Year 3", "2nd Semester"},
            {"Year 3", "Summer (For Year 3 only)"},
            {"Year 4", "1st Semester"},
            {"Year 4", "2nd Semester"},
            {"Graduated", "N/A"}
        };

        for (int i = 0; i < periods.length - 1; i++) {
            assertEquals(new StudentRegistrationHarness.Term(
                    periods[i + 1][0], periods[i + 1][1]),
                    StudentRegistrationHarness.nextTerm(periods[i][0], periods[i][1]),
                    periods[i][0] + " " + periods[i][1]);
        }
    }

    @Test
    @DisplayName("TC-25: enrollment preview for an empty syllabus period is empty")
    void emptyEnrollmentPreviewHasNoSubjects() throws SQLException {
        StudentRegistrationHarness.Profile profile = app.profile("2023-00301");
        StudentRegistrationHarness.Term next =
                StudentRegistrationHarness.nextTerm(profile.year(), profile.semester());

        assertTrue(app.preview(next.year(), "No Such Semester").isEmpty());
    }

    @Test
    @DisplayName("TC-23 / DEF-09: repeat enrollment is blocked")
    void repeatEnrollmentIsRejected() throws SQLException {
        StudentRegistrationHarness.Term term =
                new StudentRegistrationHarness.Term("Year 3", "Summer (For Year 3 only)");
        assertTrue(app.attemptEnrollment("2023-00301", term, "12-19-2026")
                .databaseWriteSucceeded());

        StudentRegistrationHarness.EnrollmentOutcome repeat =
                app.attemptEnrollment("2023-00301", term, "12-20-2026");

        assertFalse(repeat.databaseWriteSucceeded());
        assertEquals(0, repeat.updatedRows());
    }

    @Test
    @DisplayName("TC-58 / DEF-02: enrollment for missing student is not reported successful")
    void missingStudentEnrollmentIsNotSuccessful() throws SQLException {
        StudentRegistrationHarness.EnrollmentOutcome outcome = app.attemptEnrollment(
                "2099-99999", new StudentRegistrationHarness.Term(
                        "Year 1", "2nd Semester"), "12-19-2026");

        assertFalse(outcome.successReported());
        assertEquals(0, outcome.updatedRows());
    }

    private static Connection failingConnection(String failingMethod) {
        return (Connection) Proxy.newProxyInstance(
                Connection.class.getClassLoader(), new Class<?>[]{Connection.class},
                (proxy, method, args) -> {
                    if (failingMethod.equals(method.getName())) {
                        throw new SQLException("simulated database outage");
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
    }

    private static StudentRegistrationHarness.Student student(String id, String password,
            String lastName, String firstName, String middleName, String sex, String plmEmail,
            String personalEmail, String mobileNumber, String year, String semester) {
        return new StudentRegistrationHarness.Student(id, password, password,
                lastName, firstName, middleName, sex, plmEmail, personalEmail,
                mobileNumber, "12-19-2026", year, semester);
    }
}
