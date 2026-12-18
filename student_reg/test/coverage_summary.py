#!/usr/bin/env python3
import glob
import os
import sys
import xml.etree.ElementTree as ET


def percent(covered, missed):
    total = covered + missed
    return "N/A" if total == 0 else f"{100 * covered / total:.2f}%"


def counter_map(element):
    return {
        counter.attrib["type"]: (
            int(counter.attrib["covered"]),
            int(counter.attrib["missed"]),
        )
        for counter in element.findall("counter")
    }


def add_counts(target, source):
    for kind, (covered, missed) in source.items():
        old_covered, old_missed = target.get(kind, (0, 0))
        target[kind] = (old_covered + covered, old_missed + missed)


FAILURE_CONTEXT = {
    "at03EmptyCredentials": (
        "AT-03 / DEF-04",
        "empty credentials matched the deliberately seeded blank-ID record",
    ),
    "at04SqlInjectionRejected": (
        "AT-04 / DEF-01",
        "the login query accepted the SQL-injection payload",
    ),
    "at12DatabaseFailureDoesNotReportSuccess": (
        "AT-12 / DEF-02",
        "the enrollment handler reported success after a database failure",
    ),
    "wf03SqlInjectionAndDuplicateEnrollment": (
        "WF-03 / DEF-01 + duplicate-enrollment guard",
        "SQL injection was accepted and repeat enrollment was not blocked",
    ),
}


def describe_failure(testcase):
    failure = testcase.find("failure")
    if failure is None:
        failure = testcase.find("error")
    if failure is None:
        return ""
    test_name = testcase.attrib.get("name", "unknown").split("(")[0]
    context = FAILURE_CONTEXT.get(test_name)
    if context is not None:
        return f"{context[0]}: {context[1]}"
    message = failure.attrib.get("message", "").splitlines()[0]
    return f"{test_name}: {message}"


def main():
    reports_dir, coverage_xml = sys.argv[1:3]
    test_files = glob.glob(os.path.join(reports_dir, "TEST-*.xml"))
    suites = [ET.parse(path).getroot() for path in test_files]
    total = sum(int(suite.attrib.get("tests", 0)) for suite in suites)
    failures = sum(int(suite.attrib.get("failures", 0)) for suite in suites)
    errors = sum(int(suite.attrib.get("errors", 0)) for suite in suites)
    skipped = sum(int(suite.attrib.get("skipped", 0)) for suite in suites)
    passed = total - failures - errors - skipped
    runtime = sum(float(suite.attrib.get("time", 0)) for suite in suites)

    report = ET.parse(coverage_xml).getroot()
    overall = counter_map(report)
    app_filtered = {}
    app_filtered_classes = []

    for package in report.findall("package"):
        for class_node in package.findall("class"):
            class_name = class_node.attrib.get("name", "")
            is_faculty = class_name.endswith("/faculty_tab")
            methods = class_node.findall("method")
            included_method_counts = {}
            for method in methods:
                if method.attrib.get("name") == "initComponents":
                    continue
                method_counts = counter_map(method)
                if not is_faculty:
                    add_counts(included_method_counts, method_counts)

            if not is_faculty:
                add_counts(app_filtered, included_method_counts)
                app_filtered_classes.append(
                    (included_method_counts.get("INSTRUCTION", (0, 0))[0] > 0, True))

    filtered_class_covered = sum(1 for covered, _ in app_filtered_classes if covered)
    filtered_class_missed = len(app_filtered_classes) - filtered_class_covered

    print("\nJUnit 5 test summary")
    print("| Total | Passed | Failed | Skipped | Runtime |")
    print("|---:|---:|---:|---:|---:|")
    print(f"| {total} | {passed} | {failures + errors} | {skipped} | {runtime:.3f}s |")

    if failures + errors:
        print("\nFailures")
        for suite in suites:
            for testcase in suite.findall("testcase"):
                failure = describe_failure(testcase)
                if failure:
                    print(f"- {failure}")

    def show(label, counts, classes=None):
        instruction = counts.get("INSTRUCTION", (0, 0))
        branch = counts.get("BRANCH", (0, 0))
        method = counts.get("METHOD", (0, 0))
        if classes is None:
            class_cov = counts.get("CLASS", (0, 0))
        else:
            class_cov = classes
        print(
            f"| {label} | {percent(*instruction)} | {percent(*branch)} | "
            f"{percent(*method)} | {percent(*class_cov)} |"
        )

    print("\nJaCoCo coverage")
    print("| Scope | Instruction (statement) | Branch | Method | Class |")
    print("|---|---:|---:|---:|---:|")
    show("Production application (all classes)", overall)
    show("Production excluding initComponents and faculty_tab", app_filtered,
         (filtered_class_covered, filtered_class_missed))
    print(f"\nHTML report: coverage-report/index.html")
    print("Caveat: the suite exercises shared production JDBC/progression logic; "
          "Swing frame creation, modal dialogs, and UI navigation are not covered.")


if __name__ == "__main__":
    main()
