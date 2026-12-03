# Build, verify and publish

## 1. Build a release candidate locally

```bash
python3 build_apk.py
```

The script builds a signed APK in `dist/PocketNotes.apk` and runs `apksigner verify`. For this personal sideloading project, use the same existing signing key for every distributed upgrade. The current build uses a local development key with a default keystore password; keep the key outside the repository, back it up securely, and do not publish it. For broader production distribution, establish dedicated release signing before first public distribution; changing the signing certificate prevents seamless upgrades from previous builds.

## 2. Smoke test the APK

- Install over the previous build and confirm existing notes are retained.
- Check background colour and opacity at 100%, 50%, and 0%.
- Check all eight typefaces in the editor and widget, including multiline text and resizing.
- Toggle checklist items; test double-tap and pencil editing.
- Confirm autosave, adaptive icon masks and widget deletion with a disposable widget.
- Test the legacy Android 8–11 path before claiming it is device-verified.

## 3. Publish on GitHub

Commit the tested source and documentation, push the main branch, then create a version tag pointing to the tested source (if the tag already exists, do not move it).

For v1.10.0, attach the **locally tested** `dist/PocketNotes.apk` to a GitHub Release using the web interface or authenticated GitHub CLI:

```bash
gh release create v1.10.0 dist/PocketNotes.apk \
  --verify-tag --title 'Pocket Notes v1.10.0' \
  --notes-file docs/release-v1.10.0.md
```

The app reports versionName `1.10` and versionCode `11`; `v1.10.0` is the Git release tag.

## CI builds are not public upgrade releases

The existing GitHub Actions workflow compiles and verifies APKs on pushes to main/master and on manual runs. The `PocketNotes-APK` artifact is useful for build checks. Clean runners generate their own development signing keys, so these artifacts cannot reliably upgrade installations signed with another key. Do not substitute CI artifacts for the locally signed release APK.

Never commit `*.keystore`, `*.jks`, APK binaries, local SDK paths or authentication tokens. Before describing the project as open source, choose and add a source-code licence. The bundled fonts have their own licences.
