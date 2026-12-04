#!/bin/sh
# Prints the number of tests that ran, from the JUnit result files.
# Run it after a Gradle test task.
cd "$(dirname "$0")/.." || exit 1
find . -path '*/build/test-results/*' -name '*.xml' -print0 |
    xargs -0 grep -ho 'testsuite name="[^"]*" tests="[0-9]*" skipped="[0-9]*" failures="[0-9]*" errors="[0-9]*"' |
    awk -F'"' '{ t += $4; s += $6; f += $8; e += $10 } END { printf "tests=%d skipped=%d failures=%d errors=%d\n", t, s, f, e }'
