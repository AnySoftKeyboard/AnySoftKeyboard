---
name: update-sdk-levels
description: Guide for upgrading Android minSdk, compileSdk, or targetSdk levels in AnySoftKeyboard, covering source-of-truth configs, obsolete API/resource cleanup, Robolectric tests, changelogs, external Android docs, and CI failure triage.
user-invocable: true
---

# Updating Android SDK Levels

Start by identifying which SDK level(s) are changing (`minSdk`, `compileSdk`, and/or `targetSdk`), then follow the matching checklist below.

> **Repository rules:** Do not run Gradle `build` (use `lintDebug`, `testDebugUnitTest`, `assembleDebug`). Do not add new 3rd-party dependencies without approval.

## 1. Consult External Documentation First

Before editing code, review the relevant Android and tooling docs for the target API level(s):

- **Behavior changes (`targetSdk`):**
  - `https://developer.android.com/about/versions/<major>/behavior-changes-<api>` (targeting the new API level)
  - `https://developer.android.com/about/versions/<major>/behavior-changes-all` (all apps)
- **API diffs & deprecations (`compileSdk` and `minSdk`):**
  - `https://developer.android.com/sdk/api_diff/<api>/changes`
  - `https://developer.android.com/tools/releases/platforms`
  - `https://apilevels.com/` (API ↔ version ↔ codename mapping and global device distribution)
- **Google Play policy (`targetSdk`):**
  - `https://developer.android.com/google/play/requirements/target-sdk`
- **Tooling compatibility:**
  - AGP release notes (supported `compileSdk`, Gradle, JDK): `https://developer.android.com/build/releases/gradle-plugin`
  - Robolectric releases (supported SDK levels): `https://github.com/robolectric/robolectric/releases`

## 2. Source-of-Truth Config Files

`gradle/libs.versions.toml` is the single source of truth for SDK versions (wired via `gradle/root_all_projects_ext.gradle` and `gradle/android_general.gradle`). Do **not** hardcode SDK numbers in `CONTRIBUTING.md`.

### All SDK bumps

- `gradle/libs.versions.toml`: update `sdkMinimum`, `sdkTarget`, `sdkCompile`, and (if needed) `androidBuildTools`.

### `minSdk` bump

- `ime/app/src/test/resources/robolectric.properties`: bump `sdk=<new_min_sdk>`.
- `ime/app/src/testAllAddOns/resources/robolectric.properties`: bump `sdk=<new_min_sdk>`.
- Optional: `scripts/robolectric_jars_versions.txt` (used by `.github/actions/setup-robolectric/action.yml` and managed by `scripts/update_robolectric_jars_versions.sh`). Removing old SDK jars triggers `ROOT_SHARED_RE` in `.github/workflows/ci-pr.yml`.

### `compileSdk` / `targetSdk` bump

- `ime/base-test/src/main/java/com/anysoftkeyboard/test/TestUtils.java`: update `LATEST_STABLE_API_LEVEL` (and review `LATEST_WINDOW_SUPPORTING_API_LEVEL`).
- `scripts/robolectric_jars_versions.txt`: ensure the new API jar entry exists for CI caching.
- `ime/app/src/test/java/com/menny/android/anysoftkeyboard/AnyApplicationDeviceSpecificAllSdkTest.java` and `ime/app/src/test/java/com/anysoftkeyboard/AnySoftKeyboardStartUpAllSdkTest.java`: extend the expected class arrays so every API index up to `LATEST_STABLE_API_LEVEL` is covered.
- Emoji layouts: `.github/workflows/update_emoji_layouts.yml` reads `sdkTarget` from `gradle/libs.versions.toml` and outputs to `ime/addons/quick_text/src/main/res/xml-v${TARGET_API}` (see `emojis/BUILD.bazel`).

## 3. Expected Code & Resource Changes

### `minSdk` bump

1. **Remove obsolete SDK checks & annotations (`ObsoleteSdkInt`):**
   - Search for `SDK_INT` comparisons and `@RequiresApi` annotations `<= <new_min_sdk>`.
   - Delete dead `else` / pre-`minSdk` branches and unused `Build` / `RequiresApi` imports.
2. **Merge obsolete `-vNN` resource folders (`NN <= <new_min_sdk>`):**
   - Find them with `find ime addons api -type d \( -name "*-v[0-9]*" \) | grep -v "/build/"`.
   - Copy contents over the base folder (e.g., `animator-v24/` → `animator/`, `xml-v24/` → `xml/`, `values-v22/` → `values/`) and delete the `-vNN` folder.
3. **Watch for `UnusedResources` after merging `-vNN` folders:**
   - Merging `ime/addons/quick_text/src/main/res/xml-vNN/` into `xml/` can orphan older XML files, untranslated strings in `values/quick_text_strings_dont_translate.xml`, and translated strings in `values/quick_text_strings.xml`.
   - When deleting a string from `values/`, also remove its entries from all localized `values-*/quick_text_strings.xml` files to avoid `ExtraTranslation` issues.
   - Verify no remaining exact-word references (`git grep -w`) before deleting.
4. **Be careful with `devicespecific/` classes:**
   - Only make a pre-`minSdk` class `abstract` if no active API level instantiates it. For example, when bumping to API 24, `PressVibratorV1` was still needed on API 24–25 until `DeviceSpecificV26`.
   - Check `AnyApplicationDeviceSpecificAllSdkTest` to verify which concrete classes are instantiated at each API level.
5. **Check manual addon manifests/strings:**
   - `addons/gradle/pack_apk.gradle` overrides `manifest.srcFile` with a generated manifest using `@string/app_name` from `title.txt`. Leftover manual `AndroidManifest.xml` / `strings.xml` files can fail `UnusedResources`.
6. **Review comments mentioning the old `minSdk`:**
   - Search for `"minSdk is <old>"` (e.g., `ime/dictionaries/` guards around `List#sort`, `Map#getOrDefault`, `Map#putIfAbsent`, `Map#computeIfAbsent`).
7. **Update Robolectric tests:**
   - Search with `git grep -n "sdk=<old>\|sdk = <old>\|OLDEST_SDK\|maxSdk = <old>\|VERSION_CODES\.<OLD>" ime/ addons/ api/`.
   - Remove obsolete pre-`minSdk` shard classes (e.g., `Shard1Test` with `minSdk = OLDEST_SDK, maxSdk = <old>`) and duplicate pre-`minSdk` test methods.
   - Bump remaining `@Config(sdk = Build.VERSION_CODES.<OLD>)` annotations to `<NEW>` (and remove redundant `@TargetApi(<OLD>)`).
   - Update hardcoded counts/expectations affected by merged `-vNN` resources (commonly `AnyPopupKeyboardAppTest`, `QuickTextKeyFactoryTest`, `QuickTextPagerViewTest`, and `AnySoftKeyboardKeyboardTagsSearcherTest`).

### `compileSdk` / `targetSdk` bump

1. **Audit IME-sensitive behavior changes:** edge-to-edge / `WindowInsets`, predictive back, broadcast receiver export flags, clipboard access, runtime permissions, foreground services, and 16 KB memory page sizes.
2. **Add versioned platform hooks if needed:** add `DeviceSpecificV<NN>` (and `PressVibratorV<NN>` / `ClipboardV<NN>` as appropriate) and wire it into `AnyApplication.createDeviceSpecificImplementation()`.
3. **Address new deprecations and stricter nullability/API annotations** reported by compilation and lint.

## 4. Changelogs & Release Notes

For `minSdk` bumps (and notable `targetSdk` milestones):

- `ime/releaseinfo/src/main/java/com/anysoftkeyboard/releaseinfo/VersionChangeLogs.java`: add a line to the latest `VersionChangeLog` entry (e.g., `"Minimum Android version N (7.0, API level 24)."`).
- `ime/app/src/main/play/release-notes/en-US/alpha.txt`: add the same concise note (respect Google Play's 500-character limit).
- If addon APKs are affected and being published, check their release notes as well.

## 5. Expected CI Failures & Diagnosis

| Check                                   | Common Failure                                                                             | Cause & Fix                                                                                                           |
| --------------------------------------- | ------------------------------------------------------------------------------------------ | --------------------------------------------------------------------------------------------------------------------- |
| `ci-pr/lint-debug`                      | `ObsoleteSdkInt` error                                                                     | Redundant `SDK_INT` check, `@RequiresApi(<= minSdk)`, or `-vNN` folder.                                               |
| `ci-pr/lint-debug`                      | `UnusedResources` error                                                                    | Orphaned XML/strings after merging `-vNN` folders, or unused manual addon manifest/strings.                           |
| `ci-pr/lint-debug`                      | `NewApi` / `InlinedApi`                                                                    | API newer than `minSdk` used without a version guard after raising `compileSdk`.                                      |
| `ci-pr/tests (app)` / `tests (non_app)` | `PackageParserException: Requires newer sdk version #<new> (current version is #<old>)`    | `robolectric.properties` or a `@Config(sdk = ...)` still targets `<old>`.                                             |
| `ci-pr/tests (app)`                     | `IllegalArgumentException: minSdk=<new> is greater than maxSdk=<old>`                      | Sharded `@Config(minSdk = ..., maxSdk = ...)` range still includes APIs below `minSdk`.                               |
| `ci-pr/tests (app)`                     | `IndexOutOfBoundsException` in `*AllSdkTest`                                               | `LATEST_STABLE_API_LEVEL` increased without extending `mExpected*Class` lists.                                        |
| `ci-pr/tests (app)`                     | `Window Context should have been attached to a DisplayArea` / `WindowInsets` errors        | Known Robolectric limitations on newer APIs; check `Assume.assumeTrue` guards in `AnySoftKeyboardStartUpAllSdkTest`.  |
| `ci-pr/tests (app)`                     | Mismatched counts / emoji order in quick-text tests                                        | Resources merged from `-vNN` changed key counts, tab counts, or tag search results.                                   |
| `ime:app:compileDebugJavaWithJavac`     | `cannot find symbol R.animator` (or other `R.<type>`) right after removing a `-vNN` folder | Stale Gradle build cache for `packageDebugResources` / `generateDebugRFile`. Re-run with `--no-build-cache`.          |
| `ci-pr/tests (non_app)`                 | Stops at first failing module (e.g., `:ime:base`)                                          | Hides failures in downstream modules (`:ime:permissions`, `:ime:pixel`, `:ime:prefs`). Run locally with `--continue`. |

## 6. Verification Checklist

1. **Lint across all modules** (add `--no-build-cache` if you merged/deleted `-vNN` resource folders):
   ```bash
   ./gradlew lintDebug --continue --no-daemon
   ```
2. **Unit tests** (run with `--continue` so all failures surface in one pass; `:ime:app` tests must be run with `--tests` during iteration, or full suite before finishing SDK bumps):
   ```bash
   ./gradlew :ime:base:testDebugUnitTest :ime:permissions:testDebugUnitTest :ime:pixel:testDebugUnitTest :ime:prefs:testDebugUnitTest :ime:releaseinfo:testDebugUnitTest :ime:app:testDebugUnitTest --continue --no-daemon
   ```
3. **Format & lint auto-fixers:**
   ```bash
   bazel run //:format
   ```
   (Ensure `ANDROID_HOME` is set to your Android SDK path if not already exported.)
4. **Optional build sanity check:**
   ```bash
   ./gradlew :ime:app:assembleDebug
   ```
5. **After pushing PR:** check CI with `gh pr checks <pr-number>`.

## 7. Past Reference Commits

- `169e6f62b` — `[LLM] Migrate minimum Android API level from 21 to 23`
- `c9eaab685` — `[LLM] Upgrade Android SDK compile to 37 and target to 36`
- `c959905f4` — `[LLM] Fix lintDebug errors for minSdk 24 and unused resources`
- `15ef366f5` — `[LLM] Update Robolectric tests and release notes for minSdk 24`
