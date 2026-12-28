<div align = "center">

<img width="100" src="app/src/main/ic_launcher-playstore.png" alt="YagniLauncher" align="center">

# Yagni Launcher

A privacy-first, lightweight Android launcher. Kotlin and Jetpack Compose first

![GitHub Release](https://img.shields.io/github/v/release/JackEblan/YagniLauncher?style=for-the-badge&color=mediumseagreen)
![IzzyOnDroid Version](https://img.shields.io/f-droid/v/com.eblan.launcher?baseUrl=https%3A%2F%2Fapt.izzysoft.de%2Ffdroid&style=for-the-badge&label=IzzyOnDroid&color=mediumseagreen)
![F-Droid Version](https://img.shields.io/f-droid/v/com.eblan.launcher?style=for-the-badge&color=mediumseagreen)
![GitHub License](https://img.shields.io/github/license/JackEblan/YagniLauncher?style=for-the-badge&color=mediumseagreen)
![GitHub Downloads (all assets, all releases)](https://img.shields.io/github/downloads/JackEblan/YagniLauncher/total?style=for-the-badge&color=mediumseagreen)
![Lines Of Code](https://img.shields.io/endpoint?url=https%3A%2F%2Fghloc.dev%2Fapi%2FJackEblan%2FYagniLauncher%2Fbadge%3Fformat%3Dhuman%26filter%3Dsrc%2Fmain%2Fkotlin&style=for-the-badge&color=mediumseagreen)


</div>

> [!WARNING]
> This is an Alpha Stage Build. Expect bugs, instability, and incomplete features. Development on new features is a bit slower right now because I'm focusing on solidifying the core architecture and code quality.

## Why Yagni?

Many launchers lock good features behind paywalls or include trackers. Yagni gives you a fast, clean home screen with powerful features and no compromises on privacy.

The name comes from **YAGNI, "You Aren't Gonna Need It,"** a principle from extreme programming: don't add features until they're actually needed.

## Features

- 🪶 Small APK size
- 🔋 Efficient, with minimal resource and battery use
- 🔒 Privacy first, with no trackers
- 🧩 Matches stock launcher functionality without the bloat

## Install

[<img src="https://gitlab.com/IzzyOnDroid/repo/-/raw/master/assets/IzzyOnDroid.png" alt="Get it on IzzyOnDroid" height="80">](https://apt.izzysoft.de/packages/com.eblan.launcher)
[<img src="https://fdroid.gitlab.io/artwork/badge/get-it-on.png" alt="Get it on F-Droid" height="80">](https://f-droid.org/en/packages/com.eblan.launcher/)

## Screenshots

<div style="width:100%; display:flex; justify-content:space-between;">

[<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.jpg" width=19% alt="1">](fastlane/metadata/android/en-US/images/phoneScreenshots/1.jpg)
[<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.jpg" width=19% alt="2">](fastlane/metadata/android/en-US/images/phoneScreenshots/2.jpg)
[<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.jpg" width=19% alt="3">](fastlane/metadata/android/en-US/images/phoneScreenshots/3.jpg)
[<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.jpg" width=19% alt="4">](fastlane/metadata/android/en-US/images/phoneScreenshots/4.jpg)
[<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.jpg" width=19% alt="5">](fastlane/metadata/android/en-US/images/phoneScreenshots/5.jpg)
[<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6.jpg" width=19% alt="6">](fastlane/metadata/android/en-US/images/phoneScreenshots/6.jpg)
[<img src="fastlane/metadata/android/en-US/images/phoneScreenshots/7.jpg" width=19% alt="7">](fastlane/metadata/android/en-US/images/phoneScreenshots/7.jpg)

</div>

## Documentation

- [Build your own launcher (tutorial)](docs/HOW_TO_MAKE_YOUR_LAUNCHER.md)
- [Architecture](docs/ARCHITECTURE.md): module structure and conventions

<details>
<summary><b>For developers: Benchmarks & Baseline Profile</b></summary>

## Benchmarks

<!-- BENCHMARK:START -->
Cold startup (10 iterations, Android API 37):

**Time to Initial Display (`timeToInitialDisplayMs`)**

| Mode | Min | Median | Max |
| :--- | :---: | :---: | :---: |
| No Baseline Profile (`CompilationMode.None()`) | 475.7 ms | **516.4 ms** | 600.9 ms |
| With Baseline Profile (`CompilationMode.Partial(Require)`) | 432.4 ms | **455.3 ms** | 504.6 ms |
| **Improvement** | **−43.3 ms (−9.1%)** | **−61.1 ms (−11.8%)** | **−96.3 ms (−16.0%)** |

**Time to Full Display (`timeToFullDisplayMs`)**

| Mode | Min | Median | Max |
| :--- | :---: | :---: | :---: |
| No Baseline Profile (`CompilationMode.None()`) | 839.2 ms | **900.4 ms** | 986.8 ms |
| With Baseline Profile (`CompilationMode.Partial(Require)`) | 603.2 ms | **659.2 ms** | 782.7 ms |
| **Improvement** | **−236.0 ms (−28.1%)** | **−241.2 ms (−26.8%)** | **−204.2 ms (−20.7%)** |
<!-- BENCHMARK:END -->

### 1. Updating the Baseline Profile

Regenerate the Baseline Profile before benchmarking (or before a release) whenever startup paths, major UI, dependencies, or [`BaselineProfileGenerator`](baselineprofile/src/main/kotlin/com/eblan/launcher/baselineprofile/BaselineProfileGenerator.kt) have changed. Make sure Yagni Launcher is **not** set as the device's default home launcher, since both profile generation and benchmarks press Home between cold-start iterations:

```bash
./gradlew :app:generateReleaseBaselineProfile
```

This updates `app/src/release/generated/baselineProfiles/` (`baseline-prof.txt` and `startup-prof.txt`), which are bundled into `release` and `benchmarkRelease` APKs. Commit the updated files, or skip this step if you are only re-running benchmarks on unchanged code.

### 2. Running `StartupBenchmarks`

Ensure Yagni Launcher is **not** the default home launcher, and rebuild/reinstall `benchmarkRelease` if you regenerated the Baseline Profile above.

On most Android devices, select the `benchmarkRelease` build variant and run [`StartupBenchmarks`](baselineprofile/src/main/kotlin/com/eblan/launcher/baselineprofile/StartupBenchmarks.kt) from Android Studio, or run:

```bash
./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.eblan.launcher.baselineprofile.StartupBenchmarks
```

On Xiaomi/HyperOS devices (which throttle `DROP_SHADER_CACHE` broadcasts and reset autostart when Gradle uninstalls the target app):

1. Build and install both APKs (keep the screen unlocked for USB install prompts):
   ```bash
   ./gradlew :app:installBenchmarkRelease :baselineprofile:assembleBenchmarkRelease
   adb install -r baselineprofile/build/outputs/apk/benchmarkRelease/baselineprofile-benchmarkRelease.apk
   ```
2. On the device, enable **Settings → Apps → Yagni Launcher → Background autostart** (and **Battery → No restrictions**).
3. Run the benchmark via `am instrument` (keeps the app and autostart setting intact):
   ```bash
   adb shell am instrument -w -r \
     -e class com.eblan.launcher.baselineprofile.StartupBenchmarks \
     -e targetAppId com.eblan.launcher \
     -e androidx.benchmark.dropShaders.enable false \
     com.eblan.launcher.baselineprofile/androidx.test.runner.AndroidJUnitRunner
   ```
4. Pull the JSON results and Perfetto traces to inspect in Android Studio or [ui.perfetto.dev](https://ui.perfetto.dev):
   ```bash
   adb pull /storage/emulated/0/Android/media/com.eblan.launcher.baselineprofile/ ./benchmark-results/
   ```

### 3. Updating the README table

After running `StartupBenchmarks` (either via Gradle or after `adb pull` into `benchmark-results/`), update the table above automatically:

```bash
python3 release/scripts/update_benchmark_readme.py
```

</details>

<details>
<summary><b>For developers: Release process</b></summary>

## Release

### Pre-release (local device)

- **Baseline Profile & Benchmarks**: If major UI or startup paths changed, regenerate the Baseline Profile (and optionally refresh the benchmark table) before releasing — see [Benchmarks](#benchmarks).

### Publishing

Releases are handled by [`.github/workflows/Release.yml`](.github/workflows/Release.yml) and can be triggered in three ways:

1. **[Release Web UI](https://t31n.github.io/YagniLauncher/)** (`release/web/`, deployed to GitHub Pages by [`.github/workflows/Pages.yml`](.github/workflows/Pages.yml)): enter a fine-grained GitHub PAT (`Actions: Read & write`, `Contents: Read-only`), fill in the version name, version code, and changelog, and trigger the release (or preview with **Dry run**).
2. **GitHub Actions (`workflow_dispatch`)**: manually run the **Release** workflow with `version_name`, `version_code`, and `changelog`.
3. **Git tag**: push a `v*` tag directly.

The workflow validates inputs, bumps versions and Fastlane changelogs, runs `./gradlew :app:assembleRelease` (automatically bundling the committed Baseline Profile), signs the APK, uploads `mapping.txt`, creates the tag, and publishes the GitHub Release.

</details>

## License



**Yagni Launcher** is licensed under the GNU General Public License v3.0. See [LICENSE](LICENSE) for more information.
