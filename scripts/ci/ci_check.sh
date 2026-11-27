#!/usr/bin/env bash
set -e

# Ensure we can perform git operations
git config --global --add safe.directory "$PWD"

# ensures we can configure all tasks
./gradlew --stacktrace tasks

# actual static-analysis
./gradlew --stacktrace checkstyleMain --continue
