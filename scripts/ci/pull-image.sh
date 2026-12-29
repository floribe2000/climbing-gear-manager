#!/usr/bin/env bash
# Downloads an official image and names it as if it came from the first registry, where the tests look for it.
# Usage: scripts/ci/pull-image.sh postgres:18.7
set -euo pipefail
source "$(dirname "$0")/registries.sh"

image=$1
pull() { docker pull --quiet "$1/$image" && docker tag "$1/$image" "${registries[0]}/$image"; }

with_registry pull
