#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out="$(mktemp -d)"
trap 'rm -rf "$out"' EXIT
javac --release 8 -d "$out" app/native/app/src/main/java/com/studyontv/tv/RoundQuestionPicker.java tests/native/RoundQuestionPickerTest.java
java -cp "$out" com.studyontv.tv.RoundQuestionPickerTest
node scripts/test-round-question-integration.mjs
