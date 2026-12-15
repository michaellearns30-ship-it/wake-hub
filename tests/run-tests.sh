#!/usr/bin/env bash
# Plain Java tests for the shared core. No Android SDK needed.
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$HERE/.." && pwd)"
JAVA_HOME="${JAVA_HOME:-/tmp/jdk}"
JSON_JAR="$HERE/.libs/json-20240303.jar"
BUILD="$HERE/.build"

if [ ! -f "$JSON_JAR" ]; then
  mkdir -p "$(dirname "$JSON_JAR")"
  curl -fsSL "https://repo.maven.apache.org/maven2/org/json/json/20240303/json-20240303.jar" -o "$JSON_JAR"
fi

rm -rf "$BUILD"
mkdir -p "$BUILD"
"$JAVA_HOME/bin/javac" --release 11 -encoding UTF-8 \
  -cp "$JSON_JAR" -d "$BUILD" \
  "$ROOT"/app/src/main/java/com/buffy/wakehub/core/*.java \
  "$HERE"/src/com/buffy/wakehub/tests/*.java
"$JAVA_HOME/bin/java" -Dwakehub.root="$ROOT" -cp "$BUILD:$JSON_JAR" com.buffy.wakehub.tests.TestMain
