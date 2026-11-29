#!/usr/bin/env bash
set -e
cd -- "$(dirname -- "$0")"

compiler=javac
runtime=java
if [[ -n "${JAVA_HOME:-}" ]]; then
    compiler="$JAVA_HOME/bin/javac"
    runtime="$JAVA_HOME/bin/java"
fi

mkdir -p out
"$compiler" -encoding UTF-8 -d out src/ru/edu/pr07/*.java
"$runtime" -cp out ru.edu.pr07.SelfCheck "$@"
