#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$PROJECT_DIR"

TOOLS_DIR="$PROJECT_DIR/test/.deps"
BUILD_DIR="$PROJECT_DIR/test/.build"
APP_CLASSES="$BUILD_DIR/app-classes"
LOGIC_CLASSES="$BUILD_DIR/logic-classes"
TEST_CLASSES="$BUILD_DIR/test-classes"
REPORT_DIR="$PROJECT_DIR/coverage-report"

JUNIT_VERSION=1.10.2
JACOCO_VERSION=0.8.13
H2_VERSION=2.3.232
JUNIT_JAR="$TOOLS_DIR/junit-platform-console-standalone-$JUNIT_VERSION.jar"
H2_JAR="$TOOLS_DIR/h2-$H2_VERSION.jar"
JACOCO_AGENT="$TOOLS_DIR/org.jacoco.agent-$JACOCO_VERSION-runtime.jar"
JACOCO_CLI="$TOOLS_DIR/org.jacoco.cli-$JACOCO_VERSION-nodeps.jar"

download_if_missing() {
    local url="$1"
    local target="$2"
    if [[ ! -s "$target" ]]; then
        mkdir -p "$(dirname "$target")"
        curl --fail --location --retry 3 "$url" --output "$target"
    fi
}

MAVEN_CENTRAL=https://repo.maven.apache.org/maven2
download_if_missing \
    "$MAVEN_CENTRAL/org/junit/platform/junit-platform-console-standalone/$JUNIT_VERSION/junit-platform-console-standalone-$JUNIT_VERSION.jar" \
    "$JUNIT_JAR"
download_if_missing \
    "$MAVEN_CENTRAL/com/h2database/h2/$H2_VERSION/h2-$H2_VERSION.jar" \
    "$H2_JAR"
download_if_missing \
    "$MAVEN_CENTRAL/org/jacoco/org.jacoco.agent/$JACOCO_VERSION/org.jacoco.agent-$JACOCO_VERSION-runtime.jar" \
    "$JACOCO_AGENT"
download_if_missing \
    "$MAVEN_CENTRAL/org/jacoco/org.jacoco.cli/$JACOCO_VERSION/org.jacoco.cli-$JACOCO_VERSION-nodeps.jar" \
    "$JACOCO_CLI"

rm -rf "$BUILD_DIR"
mkdir -p "$APP_CLASSES" "$LOGIC_CLASSES" "$TEST_CLASSES" "$REPORT_DIR"

mapfile -d '' APP_SOURCES < <(find src -type f -name '*.java' -print0)
javac --release 17 -encoding UTF-8 -d "$APP_CLASSES" "${APP_SOURCES[@]}"

javac --release 17 -encoding UTF-8 -cp "$APP_CLASSES" -d "$LOGIC_CLASSES" \
    test/student_reg/StudentRegistrationHarness.java
javac --release 17 -encoding UTF-8 \
    -cp "$JUNIT_JAR:$H2_JAR:$APP_CLASSES:$LOGIC_CLASSES" \
    -d "$TEST_CLASSES" \
    test/student_reg/FunctionalAcceptanceTests.java \
    test/student_reg/ExtendedScenarioTests.java

set +e
java "-javaagent:$JACOCO_AGENT=destfile=$BUILD_DIR/jacoco.exec,append=false" \
    -jar "$JUNIT_JAR" execute \
    --class-path "$H2_JAR:$APP_CLASSES:$LOGIC_CLASSES:$TEST_CLASSES" \
    --select-class student_reg.FunctionalAcceptanceTests \
    --select-class student_reg.ExtendedScenarioTests \
    --reports-dir "$BUILD_DIR/junit-reports" \
    --details tree
TEST_EXIT=$?
set -e

java -jar "$JACOCO_CLI" report "$BUILD_DIR/jacoco.exec" \
    --classfiles "$APP_CLASSES" \
    --sourcefiles src \
    --sourcefiles test \
    --html "$REPORT_DIR" \
    --xml "$REPORT_DIR/jacoco.xml"

python3 test/coverage_summary.py \
    "$BUILD_DIR/junit-reports" "$REPORT_DIR/jacoco.xml"

exit "$TEST_EXIT"
