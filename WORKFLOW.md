# Dev & Release Workflow

## Local Development

- Build/install debug side-by-side (`com.znarfm.bing.debug`, `*-debug`):
    ```bash
    ./gradlew installDebug
    ```
- Run unit tests:
    ```bash
    ./gradlew testDebugUnitTest
    ```
- Local release build (uses `upload-keystore.jks` if present, else debug key):
    ```bash
    ./gradlew assembleRelease
    ```
- Version on laptop auto-resolves from Git:
    - `versionCode` = `git rev-list --count HEAD` (min `44`)
    - `versionName` = `<latestTag>-dev` (plus `-debug` on debug builds)

## GitHub Releases (for repo owners - if you have Actions enabled)

`release.yml` triggers on any `v*` tag push (uses `fetch-depth: 0` + `-PversionName=${TAG#v}`):

- **Beta / Pre-release** (ignored by app auto-updater `/releases/latest`):
    - Keep current stable `X.Y.Z` prefix + `-beta.N` so users auto-update when next stable `vX.Y.(Z+1)` ships.
    ```bash
    git tag v2.5.10-beta.2
    git push origin v2.5.10-beta.2
    ```
- **Stable Release** (triggers app auto-updater):
    ```bash
    git tag v2.6.0
    git push origin v2.6.0
    ```
- **Manual fallback** (if a workflow run was cancelled/missed):
    ```bash
    gh workflow run release.yml --ref v2.5.10-beta.2
    ```
