#!/usr/bin/env bash
# Prints "true" if something that can break the app on a real device differs from the given base commit, "false" otherwise.
set -euo pipefail
cd "$(dirname "$0")/../.."

paths=(app/android client/src/androidMain client/schemas gradle/libs.versions.toml build-logic scripts/ci/emulator-tests.sh)
if git diff --quiet "$1...HEAD" -- "${paths[@]}"; then echo false; else echo true; fi
