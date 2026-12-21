#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "$0")/.." && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
src="$root/app/native/app/src/main/java/com/studyontv/tv"
args=(-source 8 -target 8 -d "$work" "$src/ParentGestureState.java" "$src/ParentGestureThrottle.java" "$root/tests/native/ParentGestureStateTest.java")
if command -v javac >/dev/null; then javac "${args[@]}"
elif [[ -n "${ECJ_JAR:-}" ]]; then java -jar "$ECJ_JAR" "${args[@]}"
else echo "Requires JDK javac (or ECJ_JAR compiler)." >&2; exit 1; fi
java -cp "$work" com.studyontv.tv.ParentGestureStateTest
