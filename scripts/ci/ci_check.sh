#!/usr/bin/env bash
set -e

# ensures we can configure all tasks
./gradlew --stacktrace tasks
