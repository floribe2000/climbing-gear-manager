# Sourced by the image scripts. Every registry limits anonymous downloads per address, and GitHub's runners share
# theirs, so each step tries the next one. All three serve the same official images.
registries=(public.ecr.aws/docker/library mirror.gcr.io/library docker.io/library)

# Runs a command with each registry as its last argument until it succeeds.
with_registry() {
    local registry
    for registry in "${registries[@]}"; do
        if "$@" "$registry"; then return 0; fi
        echo "Failed with images from $registry." >&2
    done
    return 1
}
