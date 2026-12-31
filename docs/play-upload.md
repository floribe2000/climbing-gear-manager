# Play upload setup

What has to be set up once so that every build of the app on `main` reaches the internal testers
(`docs/CI.md` §3). No Google key is stored in GitHub: Google trusts the identity token that GitHub issues for each job
(workload identity federation), and only for this repository, its `main` branch and the `play-internal` environment.

The Play app has to exist already, with a first release that was uploaded by hand to the internal testing track and
rolled out, and with a list of testers for that track.

## 1. Google Cloud

Run this in [Cloud Shell](https://shell.cloud.google.com), or locally with `gcloud`. Any project works, and nothing here
costs money. Skip what exists already.

```bash
PROJECT_ID=your-project-id
REPOSITORY_ID=1171064185   # floribe2000/climbing-gear-manager, from https://api.github.com/repos/OWNER/NAME

gcloud config set project "$PROJECT_ID"
PROJECT_NUMBER=$(gcloud projects describe "$PROJECT_ID" --format='value(projectNumber)')

gcloud services enable androidpublisher.googleapis.com iam.googleapis.com \
  iamcredentials.googleapis.com sts.googleapis.com

# The account that uploads. It needs no role in the project and no key.
gcloud iam service-accounts create play-publisher --display-name="Play upload"
SERVICE_ACCOUNT="play-publisher@$PROJECT_ID.iam.gserviceaccount.com"

# Accepts the identity tokens of GitHub Actions, but only for the upload job of this repository.
gcloud iam workload-identity-pools create github --location=global --display-name="GitHub Actions"
gcloud iam workload-identity-pools providers create-oidc climbing-gear \
  --location=global --workload-identity-pool=github \
  --issuer-uri=https://token.actions.githubusercontent.com \
  --attribute-mapping="google.subject=assertion.sub,attribute.repository_id=assertion.repository_id" \
  --attribute-condition="assertion.repository_id == '$REPOSITORY_ID' && assertion.environment == 'play-internal' && assertion.ref == 'refs/heads/main'"

# Lets that job act as the service account.
gcloud iam service-accounts add-iam-policy-binding "$SERVICE_ACCOUNT" \
  --role=roles/iam.workloadIdentityUser \
  --member="principalSet://iam.googleapis.com/projects/$PROJECT_NUMBER/locations/global/workloadIdentityPools/github/attribute.repository_id/$REPOSITORY_ID"

# The values for step 3.
echo "GCP_WIF_PROVIDER=projects/$PROJECT_NUMBER/locations/global/workloadIdentityPools/github/providers/climbing-gear"
echo "PLAY_PUBLISHER_SA=$SERVICE_ACCOUNT"
```

The condition uses the repository's number, because a name can be taken over by someone else after a rename.

**If a pool and provider exist already,** compare their condition and mapping with the ones above. The binding trusts
every provider of the pool, so all of them need such a condition; if other things use the pool, create one of its own.
Put the name of the provider in `GCP_WIF_PROVIDER`, and leave its *allowed audiences* at the default:

```bash
gcloud iam workload-identity-pools list --location=global
gcloud iam workload-identity-pools providers list --location=global --workload-identity-pool=POOL
```

When releases from tags are added (`docs/CI.md` §4), the condition and the `play-internal` environment
also have to allow the tags `v…`.

## 2. Play Console

1. Open [Users and permissions](https://play.google.com/console/developers/users-and-permissions) and invite a new user
   with the address of the service account (`PLAY_PUBLISHER_SA`).
2. Give no account permissions. Under the app permissions, add only this app, with **Release apps to testing tracks**
   and read access to the app information. The account can then not release to production.
3. Send the invitation. Nobody has to accept it.

## 3. GitHub

Under [Settings > Secrets and variables > Actions > Variables](https://github.com/floribe2000/climbing-gear-manager/settings/variables/actions),
create the repository variables `GCP_WIF_PROVIDER` and `PLAY_PUBLISHER_SA` with the values from step 1. They are not
secret. Under [Actions > General](https://github.com/floribe2000/climbing-gear-manager/settings/actions), the allowed actions
have to include `google-github-actions/auth@*`.

## 4. Check

Re-run the job `play-internal` in the newest run of
[Android alpha](https://github.com/floribe2000/climbing-gear-manager/actions/workflows/android-alpha.yml), or merge a
change to the app. The new version then appears under *Internal testing* in the Play Console.

| Error | Meaning |
|---|---|
| `invalid_target` | `GCP_WIF_PROVIDER` is wrong, or the pool or provider was deleted |
| `unauthorized_client`, "rejected by the attribute condition" | The provider's condition does not match this repository, branch or environment |
| `Permission 'iam.serviceAccounts.getAccessToken' denied` | The binding of the service account is missing or names another repository. New bindings need a few minutes |
| "The caller does not have permission" | The service account has no access to the app in the Play Console, or got it only recently |
| "Only releases with status draft may be created on draft app" | Play still treats the app as a draft: roll out the first internal release, and finish what the app's dashboard asks for |
| "Version code … has already been used" | This build was uploaded already. Only repeat the newest run |
