package student_reg;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Small test adapter that invokes the same logic used by the Swing handlers. */
final class StudentRegistrationHarness {
    private final Connection connection;

    StudentRegistrationHarness(Connection connection) {
        this.connection = connection;
    }

    boolean login(String id, String password) throws SQLException {
        return StudentRegistrationLogic.authenticate(connection, id, password).recordFound();
    }

    boolean register(Student student) throws SQLException {
        if (!StudentRegistrationLogic.passwordsMatch(
                student.password(), student.confirmPassword())) {
            return false;
        }
        StudentRegistrationLogic.Registration registration =
                new StudentRegistrationLogic.Registration(student.id(), student.password(),
                        student.lastName(), student.firstName(), student.middleName(),
                        student.sex(), student.plmEmail(), student.personalEmail(),
                        student.mobileNumber(), student.lastEdit(), student.year(),
                        student.semester());
        return StudentRegistrationLogic.register(connection, registration) == 1;
    }

    Profile profile(String id) throws SQLException {
        StudentRegistrationLogic.Profile profile =
                StudentRegistrationLogic.readProfile(connection, id);
        if (profile == null) {
            return null;
        }
        return new Profile(profile.id(), profile.lastName(), profile.firstName(),
                profile.middleName(), profile.sex(), profile.course(), profile.plmEmail(),
                profile.personalEmail(), profile.mobileNumber(), profile.year(),
                profile.semester(), profile.enrollYear(), profile.enrollSemester(),
                profile.status());
    }

    int updateContact(String id, String email, String mobileNumber, String lastEdit)
            throws SQLException {
        return StudentRegistrationLogic.updateContact(
                connection, id, email, mobileNumber, lastEdit);
    }

    static Term nextTerm(String currentYear, String currentSemester) {
        StudentRegistrationLogic.Term term =
                StudentRegistrationLogic.nextTerm(currentYear, currentSemester);
        return new Term(term.year(), term.semester());
    }

    List<Subject> preview(String year, String semester) throws SQLException {
        List<Subject> subjects = new ArrayList<>();
        for (StudentRegistrationLogic.Subject subject
                : StudentRegistrationLogic.previewSubjects(connection, year, semester)) {
            subjects.add(new Subject(subject.code(), subject.title(),
                    subject.units(), subject.prerequisite()));
        }
        return subjects;
    }

    EnrollmentOutcome attemptEnrollment(String id, Term term, String lastEdit)
            throws SQLException {
        StudentRegistrationLogic.EnrollmentOutcome outcome =
                StudentRegistrationLogic.attemptEnrollment(connection, id,
                        new StudentRegistrationLogic.Term(term.year(), term.semester()), lastEdit);
        return new EnrollmentOutcome(outcome.databaseWriteSucceeded(),
                outcome.successReported(), outcome.updatedRows());
    }

    record Student(String id, String password, String confirmPassword, String lastName,
            String firstName, String middleName, String sex, String plmEmail,
            String personalEmail, String mobileNumber, String lastEdit,
            String year, String semester) { }

    record Profile(String id, String lastName, String firstName, String middleName,
            String sex, String course, String plmEmail, String personalEmail,
            String mobileNumber, String year, String semester, String enrollYear,
            String enrollSemester, String status) { }

    record Term(String year, String semester) { }

    record Subject(String code, String title, String units, String prerequisite) { }

    record EnrollmentOutcome(boolean databaseWriteSucceeded, boolean successReported,
            int updatedRows) { }
}
