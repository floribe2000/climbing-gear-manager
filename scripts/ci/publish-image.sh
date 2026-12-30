#!/usr/bin/env bash
# Builds the server image for amd64 and arm64 and pushes it as main-<commit> and, for the newest commit, as edge.
# Needs GITHUB_SHA, GITHUB_REPOSITORY, a login to the registry and a builder that can build for several platforms.
# Usage: scripts/ci/publish-image.sh IMAGE [more options for docker buildx build]
set -euo pipefail
cd "$(dirname "$0")/../.."
source scripts/ci/registries.sh

image=$1
shift
extra=("$@")

tags=(--tag "$image:main-$GITHUB_SHA")
# A second run of an older commit must not move edge back.
newest=$(git ls-remote origin refs/heads/main | cut -f1)
if [ "$newest" = "$GITHUB_SHA" ]; then tags+=(--tag "$image:edge"); fi

# The source label connects the package to this repository.
build() {
    docker buildx build --push \
        --file server/Dockerfile \
        --build-arg "REGISTRY=$1" \
        --platform linux/amd64,linux/arm64 \
        "${tags[@]}" \
        --label "org.opencontainers.image.source=https://github.com/$GITHUB_REPOSITORY" \
        --label "org.opencontainers.image.title=Climbing Gear Manager server" \
        --label "org.opencontainers.image.description=API and web app" \
        --label "org.opencontainers.image.version=main-$GITHUB_SHA" \
        --label "org.opencontainers.image.revision=$GITHUB_SHA" \
        "${extra[@]}" .
}

with_registry build
