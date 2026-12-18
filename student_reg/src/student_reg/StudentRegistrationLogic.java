package student_reg;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC operations shared by the Swing handlers and the automated tests.
 * Existing SQL behavior is retained for characterization; known defects are
 * intentionally not corrected in this test-enablement change.
 */
public final class StudentRegistrationLogic {
    private StudentRegistrationLogic() {
    }

    public static LoginResult authenticate(Connection connection, String id, String password)
            throws SQLException {
        String sql = "select * from student_registration where id='" + id
                + "' and password='" + password + "'";
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            return result.next()
                    ? new LoginResult(true, result.getInt(3))
                    : new LoginResult(false, 0);
        }
    }

    public static boolean passwordsMatch(String password, String confirmation) {
        return password.equals(confirmation);
    }

    public static int register(Connection connection, Registration registration)
            throws SQLException {
        String sql = "insert into student_registration values('"
                + registration.id() + "','" + registration.password() + "',1,'"
                + registration.lastName() + "','" + registration.firstName() + "','"
                + registration.middleName() + "','" + registration.sex()
                + "','BSCpE', 'CET',0,'"
                + registration.plmEmail() + "','" + registration.personalEmail() + "','"
                + registration.mobileNumber() + "','" + registration.lastEdit() + "','"
                + registration.year() + "','" + registration.semester() + "',null,null)";
        try (Statement statement = connection.createStatement()) {
            return statement.executeUpdate(sql);
        }
    }

    public static Profile readProfile(Connection connection, String id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT * FROM student_registration WHERE id=?")) {
            statement.setString(1, id);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }
                int enrollingStatus = result.getInt(10);
                String status = enrollingStatus == 0 ? "Not Enrolled"
                        : enrollingStatus == 1 ? "Enrolled" : null;
                return new Profile(
                        result.getString(1), result.getString(2), result.getString(4),
                        result.getString(5), result.getString(6), result.getString(7),
                        result.getString(8),
                        result.getString(11), result.getString(12), result.getString(13),
                        result.getString(15), result.getString(16), result.getString(17),
                        result.getString(18), status,
                        result.getInt(3));
            }
        }
    }

    public static int updateContact(Connection connection, String id, String email,
                                    String mobileNumber, String lastEdit) throws SQLException {
        String sql = "UPDATE student_registration set personal_email='" + email
                + "',mobile_number='" + mobileNumber + "',last_edit='" + lastEdit
                + "' WHERE id='" + id + "'";
        try (Statement statement = connection.createStatement()) {
            return statement.executeUpdate(sql);
        }
    }

    public static Term nextTerm(String currentYear, String currentSemester) {
        String[] years = {"Year 1", "Year 2", "Year 3", "Year 4"};
        if (currentSemester.equals("Summer (For Year 3 only)")) {
            return new Term("Year 4", "1st Semester");
        } else if (currentSemester.equals("2nd Semester")
                && currentYear.equals("Year 3") == false
                && currentYear.equals("Year 4") == false) {
            for (int i = 0; i < years.length; i++) {
                if (years[i].equals(currentYear)) {
                    return new Term(years[i + 1], "1st Semester");
                }
            }
        } else if (currentYear.equals("Year 4")
                && currentSemester.equals("2nd Semester")) {
            return new Term("Graduated", "N/A");
        } else if (currentYear.equals("Year 3")
                && currentSemester.equals("2nd Semester")) {
            return new Term("Year 3", "Summer (For Year 3 only)");
        } else {
            return new Term(currentYear, "2nd Semester");
        }
        return new Term("--", "--");
    }

    public static List<Subject> previewSubjects(Connection connection, String year,
                                                String semester) throws SQLException {
        List<Subject> subjects = new ArrayList<>();
        String sql = "select * from bscpe_syllabus where year = '" + year
                + "' AND semester ='" + semester + "';";
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            while (result.next()) {
                subjects.add(new Subject(result.getString(4), result.getString(5),
                        result.getString(6), result.getString(7)));
            }
        }
        return subjects;
    }

    public static EnrollmentOutcome attemptEnrollment(Connection connection, String id,
            Term term, String lastEdit) {
        String sql = "UPDATE student_registration set enroll_year='" + term.year()
                + "',enroll_sem='" + term.semester() + "',last_edit='" + lastEdit
                + "',enrolling_status=1 WHERE id='" + id + "'";
        try (Statement statement = connection.createStatement()) {
            int updatedRows = statement.executeUpdate(sql);
            return new EnrollmentOutcome(true, true, updatedRows);
        } catch (SQLException failure) {
            System.out.println("Error in connecting to database");
            return new EnrollmentOutcome(false, true, 0);
        }
    }

    public record LoginResult(boolean recordFound, int accessType) { }

    public record Registration(String id, String password, String lastName,
            String firstName, String middleName, String sex, String plmEmail,
            String personalEmail, String mobileNumber, String lastEdit,
            String year, String semester) { }

    public record Profile(String id, String password, String lastName, String firstName,
            String middleName, String sex, String course, String plmEmail, String personalEmail,
            String mobileNumber, String year, String semester, String enrollYear,
            String enrollSemester, String status, int accessType) { }

    public record Term(String year, String semester) { }

    public record Subject(String code, String title, String units, String prerequisite) { }

    public record EnrollmentOutcome(boolean databaseWriteSucceeded, boolean successReported,
            int updatedRows) { }
}
