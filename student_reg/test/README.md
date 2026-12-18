# JUnit and JaCoCo characterization suite

Run `./run-tests.sh` from any directory. The script downloads the pinned
JUnit Platform Console, H2, and JaCoCo JARs into `test/.deps/`, compiles the
Java 17 application and test sources without changing the NetBeans Ant build,
runs 12 acceptance tests plus 3 workflows, and writes the HTML JaCoCo report
to `coverage-report/`.

The original Swing handlers hard-code a MySQL connection and display modal
dialogs, so the suite deliberately does not instantiate the frames or require
a live MySQL server. `StudentRegistrationLogic` contains the small JDBC and
progression operations now called by the handlers; `StudentRegistrationHarness`
is a test adapter that delegates to that same production logic. Tests use an
isolated H2 database in MySQL compatibility mode, seeded by `db/test_seed.sql`;
AT-12 uses an injected failing JDBC connection. This is not live-MySQL or
modal-UI integration coverage.

The production diff is limited to delegating login lookup, registration
password matching/insertion, profile read/update/subject lookup, and enrollment
progression/subject lookup/update to `StudentRegistrationLogic`. Generated
Swing `initComponents()` methods are untouched. Existing SQL concatenation
and unconditional enrollment-success feedback are intentionally retained so
the expected defect tests continue to fail.

The schema follows the 18-position `student_registration` insert and result-set
indices in the source. `mobile_number` and `last_edit` are used because those
names appear in the profile/enrollment UPDATE statements. `bscpe_syllabus`
uses the seven referenced positions: generated key, year, semester, code,
title, units, and prerequisite. The intentionally empty-ID fixture exists only
to expose the missing empty-credential validation (DEF-04).

AT-03, AT-04, AT-12, and WF-03 assert expected behavior and are expected to
fail against the currently characterized implementation for DEF-04, DEF-01,
DEF-02, and DEF-01 / missing duplicate-enrollment protection, respectively.
AT-09 passes against the schema inferred from the source; no independent
database dump was available to confirm whether DEF-08 is present in the
original deployment.

The expanded profile-update check located the DEF-08 uncertainty: `doneActionPerformed()`
calls `StudentRegistrationLogic.updateContact()`, whose SQL updates `personal_email`,
`mobile_number`, and `last_edit`. The positional registration insert places the
contact value in column 13, and the profile read also reads column 13; neither
statement reveals that column's deployed name. The inferred test schema names it
`mobile_number`, under which AT-09 persists successfully. No application DDL or
live MySQL schema is present to confirm that name for a real deployment. The
repository README's illustrative schema instead calls the column
`contact_number`, which makes a mismatch plausible but is not authoritative DDL.
If the deployment column has another name, the update will throw; the frame
catches that exception, prints only `Error in connecting to database`, and
proceeds without showing an update failure to the user.

The extended scenarios intentionally assert rejection for blank required
fields, malformed emails, invalid contact updates, non-student roles, invalid
registration term combinations, repeat enrollment, and zero-row enrollment.
Failures characterize current behavior; they do not fix or mask defects.

The JaCoCo report includes compiled application classes only. The coverage
summary reports the complete application and a second figure filtering
generated `initComponents()` methods and `faculty_tab`. Swing frame creation,
modal dialogs, and remaining UI navigation are not exercised.
