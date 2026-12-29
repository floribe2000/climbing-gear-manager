#!/usr/bin/env bash
# Checks the GitHub workflows, including that they only use runners that are free for public repositories.
set -euo pipefail
cd "$(dirname "$0")/../.."

version=1.7.12
checksum=8aca8db96f1b94770f1b0d72b6dddcb1ebb8123cb3712530b08cc387b349a3d8
directory=$(mktemp -d)
trap 'rm -rf "$directory"' EXIT

archive="$directory/actionlint.tar.gz"
curl -fsSL -o "$archive" \
    "https://github.com/rhysd/actionlint/releases/download/v${version}/actionlint_${version}_linux_amd64.tar.gz"
echo "$checksum  $archive" | sha256sum --check --quiet
tar -xzf "$archive" -C "$directory" actionlint
"$directory/actionlint"

if grep -rnE '^\s*runs-on:' .github/workflows | grep -vE 'runs-on: (ubuntu-latest|ubuntu-24\.04-arm)\s*$'; then
    echo "Only ubuntu-latest and ubuntu-24.04-arm are allowed, see docs/CI.md §7." >&2
    exit 1
fi
