#!/bin/bash
# Runs the tests and draws every screen into out/screens, on a computer and without Android: ./test.sh
# Needs a JDK 17 or newer, and JUnit 4 with Hamcrest: set JUNIT to both files, separated by a colon.
set -e
cd "$(dirname "$0")"
[ -n "$JUNIT" ] || JUNIT=$(ls /opt/gradle/lib/junit-4*.jar /usr/share/java/junit4.jar tools/lib/junit-4*.jar 2>/dev/null | head -1):$(ls /opt/gradle/lib/hamcrest-core-*.jar /usr/share/java/hamcrest*.jar tools/lib/hamcrest-core-*.jar 2>/dev/null | head -1)
B=$(mktemp -d); trap 'rm -rf "$B"' EXIT
javac -nowarn -d "$B" -cp "$JUNIT" $(find app/src/main/java -name '*.java' -not -path '*/stereo/*' -not -path '*/phone/*' -not -path '*/common/*') $(find app/src/test/java -name '*.java')
java -cp "$B:$JUNIT" org.junit.runner.JUnitCore $(cd app/src/test/java && find . -name '*Test.java' | sed 's|^\./||; s|/|.|g; s|\.java$||')
rm -rf out/screens
java -Djava.awt.headless=true -cp "$B" app.punchplay.ui.Pictures out/screens
java -Djava.awt.headless=true -cp "$B" app.punchplay.ui.PhonePictures out/screens
java -Djava.awt.headless=true -cp "$B" app.punchplay.ui.Pictures "$B/wide" 1280 720 >/dev/null && echo "Also at 1280 x 720"
