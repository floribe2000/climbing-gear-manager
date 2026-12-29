#!/usr/bin/env bash
# Prints "true" if Android code differs from the given base commit, "false" otherwise.
set -euo pipefail
cd "$(dirname "$0")/../.."

if git diff --quiet "$1...HEAD" -- app/android client/src/androidMain; then echo false; else echo true; fi
