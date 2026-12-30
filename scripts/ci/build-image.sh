#!/usr/bin/env bash
# Builds the server image for this machine from what Gradle has built.
# Usage: scripts/ci/build-image.sh TAG
set -euo pipefail
cd "$(dirname "$0")/../.."
source scripts/ci/registries.sh

tag=$1
build() { docker build --file server/Dockerfile --build-arg "REGISTRY=$1" --tag "$tag" .; }

with_registry build
