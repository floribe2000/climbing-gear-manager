#!/usr/bin/env bash
# Lets this job act as a Google service account without a stored key (workload identity federation): writes a file
# that tells Google's libraries to fetch the identity token of this GitHub job and exchange it for a short-lived one.
# Contains the job's own request token, so the workflow deletes the file afterwards.
# Needs GCP_WIF_PROVIDER, PLAY_PUBLISHER_SA and a job with `id-token: write`.
# Usage: scripts/ci/google-credentials.sh FILE
set -euo pipefail

file=$1
: "${GCP_WIF_PROVIDER:?}" "${PLAY_PUBLISHER_SA:?}" "${ACTIONS_ID_TOKEN_REQUEST_URL:?}" "${ACTIONS_ID_TOKEN_REQUEST_TOKEN:?}"

# Values copied from the Google Cloud console often have the wrong form, and Google's own errors do not say so.
if [[ ! $GCP_WIF_PROVIDER =~ ^projects/[0-9]+/locations/global/workloadIdentityPools/[^/]+/providers/[^/]+$ ]]; then
    echo "::error::GCP_WIF_PROVIDER must look like projects/NUMBER/locations/global/workloadIdentityPools/POOL/providers/PROVIDER, with the project number instead of its name."
    exit 1
fi

umask 077
# From the environment and not as arguments, which other processes could read.
jq -n '
    "iam.googleapis.com/\(env.GCP_WIF_PROVIDER)" as $audience
    | {
        type: "external_account",
        audience: "//\($audience)",
        subject_token_type: "urn:ietf:params:oauth:token-type:jwt",
        token_url: "https://sts.googleapis.com/v1/token",
        service_account_impersonation_url:
            "https://iamcredentials.googleapis.com/v1/projects/-/serviceAccounts/\(env.PLAY_PUBLISHER_SA):generateAccessToken",
        credential_source: {
            url: "\(env.ACTIONS_ID_TOKEN_REQUEST_URL)&audience=\("https://\($audience)" | @uri)",
            headers: { Authorization: "Bearer \(env.ACTIONS_ID_TOKEN_REQUEST_TOKEN)" },
            format: { type: "json", subject_token_field_name: "value" }
        }
    }' > "$file"
