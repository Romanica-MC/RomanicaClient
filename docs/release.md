# Releasing Romanica Client

GitHub Actions is permanently off for this org (owner decision 2026-10-30, free-plan
minutes exhausted — see the header of `.github/workflows/ci.yml`). All checks run locally
via `scripts/local-check.sh` instead. Do not re-enable any workflow to work around this.

`.github/workflows/release.yml` and `.github/workflows/release-check.yml` still exist in
the repo but do not run while Actions is off. Pushing a tag publishes nothing by itself;
a release is made by hand with the steps below, on `main` only.

## Manual release steps

1. **Bump the version on `main` first.** Set `version=` in `gradle.properties` to the
   release version (e.g. `0.2.0-beta.28`) and add a `### <version>` section to
   `CHANGELOG.md` with one `- ` bullet per user-facing change directly under the heading
   (move the relevant `Unreleased` bullets into it). Commit as
   `chore: version <version>`. The version must land before the build and the tag —
   beta.24 shipped reporting `0.1.0-alpha.1` because the bump landed after the build.

2. **Run the local gate** (macOS/Linux, or Git Bash on Windows):

   ```bash
   bash scripts/local-check.sh
   ```

   This runs `./gradlew :latest:build`, the DPAPI token-storage tests with a no-skip
   guard, and the full client gametest suite (`:latest:runClientGameTest`). It must end
   with `LOCAL CHECK: ALL GREEN`. The script does not itself verify the gametest count,
   so also check that every registered gametest ran (a zero-test run must never pass):

   ```bash
   expected=$(python3 -c 'import json,sys; print(len(json.load(open(sys.argv[1]))["entrypoints"]["fabric-client-gametest"]))' versions/latest/src/test/resources/fabric.mod.json)
   executed=$(grep -c . versions/latest/build/run/clientGameTest/gametests-executed.txt || true)
   echo "executed=$executed expected=$expected"
   ```

   `executed` must equal `expected` and be at least 1.

3. **Build the release jar** and confirm there is exactly one non-sources jar:

   ```bash
   ./gradlew :latest:build
   ls versions/latest/build/libs/*.jar   # ignore *-sources.jar
   ```

4. **Check the jar reports the tag's version before uploading anything** (this is the
   check `release-check.yml` used to do; beta.24 is why it exists):

   ```bash
   bash scripts/check-release-version.sh v<version> versions/latest/build/libs/<jar>
   ```

   It needs `unzip` and `python3`/`python` on PATH. A `MISMATCH` line means stop: fix the
   version, rebuild, and re-run from step 2. Equivalently, read it by hand with
   `unzip -p <jar> fabric.mod.json` and compare the `version` field minus its `+<mc>`
   suffix against the tag minus its leading `v`.

5. **Tag the release commit on `main`** and push both:

   ```bash
   git tag v<version> <commit>
   git push origin main
   git push origin v<version>
   ```

6. **Create the GitHub release by hand and upload the checked jar.** Use the new
   `CHANGELOG.md` section's bullets as the release notes:

   ```bash
   sha256sum versions/latest/build/libs/<jar>
   gh release create v<version> versions/latest/build/libs/<jar> \
     --title "Romanica Client <version>" \
     --notes-file <file-containing-the-changelog-section-bullets>
   ```

   Upload the exact jar checked in step 4 under its built name; do not rename or rebuild
   after the check.

7. **Re-check the uploaded asset**, mirroring the old `assets-match-tag` job:

   ```bash
   gh release download v<version> --pattern '*.jar' --dir /tmp/romanica-release-check
   bash scripts/check-release-version.sh v<version> /tmp/romanica-release-check/*.jar
   ```

   (Exclude any `*-sources.jar` from the arguments, as in step 4.)

8. **Pin the jar in the launcher distribution index** (RomanicaLauncher's
   `scripts/generate-distro.cjs`), only after steps 2, 4 and 7 pass. Do not tag, release
   or update the index before that evidence exists (see `AGENTS.md`).

## If Actions is ever re-enabled

Treat the workflow files as stale until reviewed — they were written when Actions ran:

- `release.yml` triggers on `v*` tag pushes and on manual dispatch from `main` (deriving
  the tag from `gradle.properties`). If re-enabled, pushing a tag would build, run the
  gametest count gate, and **publish automatically** with
  `gh release create --generate-notes` — GitHub-generated notes from merged PRs/commits,
  which ignore `CHANGELOG.md`. That differs from the manual notes above; reconcile the
  two before letting it publish again.
- `release-check.yml` would also run on tag pushes (fresh build + version check) and on
  release publish/edit (download assets + version check), duplicating `release.yml`'s
  checks.
- `ci.yml` would resume on every push/PR to `main`. Its "disabled on purpose" header is
  only a comment — nothing in the YAML itself disables a workflow; the disablement lives
  at the org/account level. Re-enabling minutes would turn all three workflows back on,
  including their Ubuntu/SDL-offscreen gametest assumptions.

Re-enabling is an owner decision, not a release shortcut.
