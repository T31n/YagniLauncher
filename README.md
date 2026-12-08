<div align = "center">

<img width="100" src="app/src/main/ic_launcher-playstore.png" alt="YagniLauncher" align="center">

# Yagni Launcher

Stock Android Launcher From Scratch

![GitHub Release](https://img.shields.io/github/v/release/JackEblan/YagniLauncher?style=for-the-badge&color=mediumseagreen)
![IzzyOnDroid Version](https://img.shields.io/f-droid/v/com.eblan.launcher?baseUrl=https%3A%2F%2Fapt.izzysoft.de%2Ffdroid&style=for-the-badge&label=IzzyOnDroid&color=mediumseagreen)
![F-Droid Version](https://img.shields.io/f-droid/v/com.eblan.launcher?style=for-the-badge&color=mediumseagreen)
![GitHub License](https://img.shields.io/github/license/JackEblan/YagniLauncher?style=for-the-badge&color=mediumseagreen)
![GitHub Downloads (all assets, all releases)](https://img.shields.io/github/downloads/JackEblan/YagniLauncher/total?style=for-the-badge&color=mediumseagreen)
![Lines Of Code](https://img.shields.io/endpoint?url=https%3A%2F%2Fghloc.dev%2Fapi%2FJackEblan%2FYagniLauncher%2Fbadge%3Fformat%3Dhuman%26filter%3Dsrc%2Fmain%2Fkotlin&style=for-the-badge&color=mediumseagreen)

[<img src="https://gitlab.com/IzzyOnDroid/repo/-/raw/master/assets/IzzyOnDroid.png" alt="Get it on IzzyOnDroid" height="80">](https://apt.izzysoft.de/packages/com.eblan.launcher)
[<img src="https://fdroid.gitlab.io/artwork/badge/get-it-on.png" alt="Get it on F-Droid" height="80">](https://f-droid.org/en/packages/com.eblan.launcher/)

</div>

> [!WARNING]
> This is an Alpha Stage Build. Expect bugs, instability, and incomplete features. Development on new features is a bit slower right now because I'm focusing on solidifying the core architecture and code quality.

## About The Project

Closed-source launchers are locking features behind paywalls and adding trackers. My goal is to offer powerful features with no compromises on privacy.

**YAGNI ("You Aren't Gonna Need It")** is a principle which arose from extreme programming (XP) that states a programmer should not add functionality until deemed necessary.

## Built From Scratch

Yagni matches and extends stock functionality without the bloat.

**Stack**
- Kotlin and Jetpack Compose for the UI
- Hilt for dependency injection
- Room and Proto DataStore for storage
- Kotlin Coroutines and Serialization

**Small and efficient**
- 🪶 Small APK size
- 🔋 Efficient — minimal resource and battery use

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

See [Yagni Launcher Architecture](docs/ARCHITECTURE.md) for module structure and architectural conventions.

## Benchmarks

<!-- BENCHMARK:START -->
Cold startup (10 iterations, Android API 37):

**Time to Initial Display (`timeToInitialDisplayMs`)**

| Mode | Min | Median | Max |
| :--- | :---: | :---: | :---: |
| No Baseline Profile (`CompilationMode.None()`) | 496.3 ms | **555.4 ms** | 594.1 ms |
| With Baseline Profile (`CompilationMode.Partial(Require)`) | 452.2 ms | **495.0 ms** | 545.2 ms |
| **Improvement** | **−44.1 ms (−8.9%)** | **−60.4 ms (−10.9%)** | **−48.9 ms (−8.2%)** |

**Time to Full Display (`timeToFullDisplayMs`)**

| Mode | Min | Median | Max |
| :--- | :---: | :---: | :---: |
| No Baseline Profile (`CompilationMode.None()`) | 969.8 ms | **1044.9 ms** | 1087.5 ms |
| With Baseline Profile (`CompilationMode.Partial(Require)`) | 667.0 ms | **743.5 ms** | 1024.5 ms |
| **Improvement** | **−302.8 ms (−31.2%)** | **−301.4 ms (−28.8%)** | **−63.0 ms (−5.8%)** |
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

## Release

### Pre-release (local device)

- **Baseline Profile & Benchmarks**: If major UI or startup paths changed, regenerate the Baseline Profile (and optionally refresh the benchmark table) before releasing — see [Benchmarks](#benchmarks).

### Publishing

Releases are handled by [`.github/workflows/Release.yml`](.github/workflows/Release.yml) and can be triggered in three ways:

1. **[Release Web UI](https://t31n.github.io/YagniLauncher/)** (`release/web/`, deployed to GitHub Pages by [`.github/workflows/Pages.yml`](.github/workflows/Pages.yml)): enter a fine-grained GitHub PAT (`Actions: Read & write`, `Contents: Read-only`), fill in the version name, version code, and changelog, and trigger the release (or preview with **Dry run**).
2. **GitHub Actions (`workflow_dispatch`)**: manually run the **Release** workflow with `version_name`, `version_code`, and `changelog`.
3. **Git tag**: push a `v*` tag directly.

The workflow validates inputs, bumps versions and Fastlane changelogs, runs `./gradlew :app:assembleRelease` (automatically bundling the committed Baseline Profile), signs the APK, uploads `mapping.txt`, creates the tag, and publishes the GitHub Release.

## License

**Yagni Launcher** is licensed under the GNU General Public License v3.0. See [LICENSE](LICENSE) for more information.
