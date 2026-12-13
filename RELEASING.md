# Releasing

Every push to `master` that passes CI is released automatically as the next patch version.

## How a release happens

After the `build`, `intellij-plugin`, `plugin-verifier` and `release-scripts` jobs pass on a push to `master`, the
`release / …` jobs run. They live in [`.github/workflows/release.yml`](.github/workflows/release.yml), which
[`ci.yml`](.github/workflows/ci.yml) calls one run at a time, so two releases never publish side by side:

1. **prepare** ([`prepare-release.sh`](.github/scripts/prepare-release.sh)):
   - Picks the version: the highest `vX.Y.Z` tag with its patch number bumped (`v1.0.9` → `1.0.10`), or
     `1.0.0` for the very first release.
   - Updates [`CHANGELOG.md`](CHANGELOG.md): the entries under `## [Unreleased]` move under the new
     version. When `Unreleased` is empty (a Dependabot merge, say), the commit subjects since the
     previous release are listed instead.
   - Commits `Release vX.Y.Z [skip ci]` on top of the tested commit, tags it `vX.Y.Z`, and pushes both
     to `master` in one atomic push.
   - If `master` moved on while CI was running, it skips: the newer push's own run releases everything.
2. **Maven Central**: the annotations, javac plugin and Gradle plugin jars (with sources, javadoc and
   signatures).
3. **Gradle Plugin Portal**: the `com.etk2000.import-alias` plugin. The plugin pulls the javac and
   annotations jars from Central at its own version, so this only runs when the Maven Central job
   uploaded that version, and first waits (up to an hour) until the jars can be downloaded from Central.
4. **JetBrains Marketplace**: the IntelliJ plugin. Its "What's new" notes are the version's
   `CHANGELOG.md` section.
5. **GitHub Release**: the jars and the IntelliJ plugin zip, with the changelog section as notes. It
   still happens when the Marketplace rejects an upload, as long as the zip was built.
6. **JitPack**: requests the tag's build so a failure shows up in CI rather than for the first user.

All the publish jobs build from the release tag with `-PreleaseVersion=X.Y.Z`. Builds without that
property, local ones included, get the version `0.0.0-SNAPSHOT`.

Until its secrets exist, each publish job skips its upload and leaves a notice on the run instead, so
you can switch destinations on one at a time. The exception is the Gradle Plugin Portal, which also needs
Maven Central set up (it leaves a warning otherwise).

### Writing changelog entries

Add a bullet under `## [Unreleased]` in the same PR as the change. Leave it out for changes users won't
notice; the release then lists the commit subjects instead.

### When a release job fails

Use **Re-run failed jobs** on the workflow run. The prepare step sees that the commit was already released
and reuses that version, so nothing is tagged twice. Avoid re-running the Maven Central job after it
succeeded: Central never accepts the same version twice.

## One-time setup

Secrets go in **Settings → Secrets and variables → Actions → New repository secret**. Variables are on
the **Variables** tab of the same page.

### 0. GitHub

1. Make the repository public. JitPack is only free for public repos, and the Gradle Plugin Portal and
   the JetBrains Marketplace review expect a public source link.
2. The prepare job pushes the release commit and tag to `master` with the workflow's own token. If you add
   branch protection or a ruleset to `master` that blocks direct pushes, give GitHub Actions a bypass, or
   the prepare job fails with "pushing vX.Y.Z to origin/master was rejected".

### 1. Maven Central

1. Sign in at <https://central.sonatype.com> (signing in with GitHub is easiest).
2. Claim the `com.etk2000` namespace: avatar menu → **View Namespaces** → **Register New Namespace** →
   `com.etk2000`. The portal shows a verification key.
   - Add a DNS **TXT** record on `etk2000.com` whose value is that key.
   - Wait until it is visible (`dig +short TXT etk2000.com`), then click **Verify Namespace**. Don't
     click Verify before the record is visible: failed lookups are cached for a while.
   - You can delete the TXT record once the namespace is verified.
3. Create a signing key. Central requires every file to be signed, and the public key must be on a public
   keyserver:

   ```bash
   gpg --quick-gen-key "Eytan Novick (release signing) <you@example.com>" rsa4096 sign 3y   # asks for a passphrase
   gpg --list-secret-keys --keyid-format long                             # note the key id
   gpg --keyserver keyserver.ubuntu.com --send-keys <KEY_ID>
   gpg --keyserver keys.openpgp.org --send-keys <KEY_ID>
   gpg --export-secret-keys --armor <KEY_ID>                              # the value of SIGNING_KEY
   ```

   If `--send-keys` fails (e.g. `keyserver send failed: Invalid argument`), upload the public key over HTTPS
   instead. keys.openpgp.org replies with a link that emails you to confirm the address:

   ```bash
   gpg --armor --export <KEY_ID> | curl -sS --data-urlencode keytext@- https://keyserver.ubuntu.com/pks/add
   gpg --export <KEY_ID> | curl -sS -T - https://keys.openpgp.org
   ```

   Back up the key and passphrase in your password manager, along with the revocation certificate gpg
   wrote to `~/.gnupg/openpgp-revocs.d/<fingerprint>.rev`. Losing the key means you can't sign with it
   again; the revocation certificate lets you mark it untrusted if it leaks.

   **Before the key expires** (set a reminder), extend it, then re-publish it and refresh the secret.
   Signatures made before expiry stay valid; releases fail to sign once it lapses.

   ```bash
   gpg --quick-set-expire <FINGERPRINT> 3y
   gpg --keyserver keyserver.ubuntu.com --send-keys <KEY_ID>
   gpg --keyserver keys.openpgp.org --send-keys <KEY_ID>
   gpg --export-secret-keys --armor <KEY_ID>    # paste into the SIGNING_KEY secret again
   ```
4. Generate a user token at <https://central.sonatype.com/usertoken> → **Generate User Token**. It shows
   a username and a password once.
5. Add these secrets:

   | Secret | Value |
   |---|---|
   | `MAVEN_CENTRAL_USERNAME` | token username |
   | `MAVEN_CENTRAL_PASSWORD` | token password |
   | `SIGNING_KEY` | the whole `--armor` output, including the `BEGIN`/`END` lines |
   | `SIGNING_KEY_PASSWORD` | the key's passphrase |

   After a release, the artifacts appear under <https://central.sonatype.com/publishing/deployments>
   within minutes, but can take a while longer to become resolvable from Maven Central.

### 2. Gradle Plugin Portal

1. Sign in at <https://plugins.gradle.org> (with GitHub).
2. Profile → **API Keys** → copy the key and the secret.
3. Add the secrets `GRADLE_PUBLISH_KEY` and `GRADLE_PUBLISH_SECRET`.
4. The first publish of a plugin is reviewed by hand. Plugin ids under a domain you own
   (`com.etk2000.*`) need proof of the domain as a DNS TXT record; the reviewers give you the value.

### 3. JetBrains Marketplace

The Marketplace only accepts the very first version of a plugin as a manual upload, so the order matters:

1. Create a JetBrains account and sign in at <https://plugins.jetbrains.com>. Create a vendor profile when
   asked.
2. Get the plugin zip: from the first GitHub Release (`java-import-aliasing-intellij-plugin-1.0.0.zip`), or
   build it locally from the release tag. A release build takes its "What's new" notes from its own
   `CHANGELOG.md` section, which only exists from the tag on:

   ```bash
   git switch --detach v1.0.0
   ./gradlew -p java-import-aliasing-intellij-plugin buildPlugin -PreleaseVersion=1.0.0
   # → java-import-aliasing-intellij-plugin/build/distributions/
   git switch -
   ```

3. Avatar menu → **Upload plugin**: pick the zip, license `LGPL-3.0-or-later` with a link to this repo's
   source, and tags. Accept the developer agreement and submit. JetBrains reviews new plugins before they
   go public.
4. Avatar menu → **My Tokens** → **Generate Token** (<https://plugins.jetbrains.com/author/me/tokens>), then
   add it as the `JETBRAINS_MARKETPLACE_TOKEN` secret. From then on every release uploads automatically.
5. Optional: sign the plugin yourself. The Marketplace also signs plugins on its side, so this isn't
   required.

   ```bash
   openssl genpkey -aes-256-cbc -algorithm RSA -out private_encrypted.pem -pkeyopt rsa_keygen_bits:4096
   openssl rsa -in private_encrypted.pem -out private.pem
   openssl req -key private.pem -new -x509 -days 365 -out chain.crt
   ```

   Add `JETBRAINS_CERTIFICATE_CHAIN` (contents of `chain.crt`), `JETBRAINS_PRIVATE_KEY` (contents of
   `private_encrypted.pem`) and `JETBRAINS_PRIVATE_KEY_PASSWORD` (its passphrase). The certificate
   expires after the `-days` you chose, so it has to be renewed.

The listing's icon is `java-import-aliasing-intellij-plugin/src/main/resources/META-INF/pluginIcon.svg`,
with `pluginIcon_dark.svg` for dark themes.

### 4. JitPack

JitPack builds a tag the first time anyone requests it, using [`jitpack.yml`](jitpack.yml). No account is
needed.

1. Once the repository is public, add the repository **variable** `JITPACK_ENABLED` = `true`. The release
   then requests each new tag's build and fails the job if JitPack can't build it.
2. Optionally sign in at <https://jitpack.io> with GitHub to see build logs.

## Checking things locally

```bash
bash .github/scripts/test-release-scripts.sh       # the version/changelog/push logic
./gradlew publishPluginToMavenLocal -PreleaseVersion=1.2.3 -Dmaven.repo.local=/some/scratch/dir
./gradlew -p plugin :java-import-aliasing-gradle-plugin:publishPlugins --validate-only   # needs the portal keys
```
