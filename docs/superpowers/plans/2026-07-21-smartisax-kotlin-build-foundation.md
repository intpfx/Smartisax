# Smartisax Kotlin Build Foundation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Establish a reproducible Gradle/Kotlin/Material build for the existing SmartisaxShell, preserve its APK contract, and migrate the first production interface to Kotlin.

**Architecture:** Keep current Java runtime and Web Dock behavior intact while adding a side-by-side Android Gradle Plugin build. Lock source/APK contracts with tests, prove legacy/Gradle parity, then convert the smallest interface to verify mixed Java/Kotlin compilation before larger subsystem plans.

**Tech Stack:** Gradle 8.13, AGP 8.13.2, Kotlin 2.3.21, JDK 21, compileSdk 35, minSdk/targetSdk 30, Material 1.14.0, AppCompat 1.7.1, Lifecycle 2.9.4, RecyclerView 1.4.0, coroutines 1.11.0, Python unittest, Bun, WebRTC AAR 125.6422.07.

## Global Constraints

- Work only in `${HOME}/Documents/Smartisax/.worktrees/smartisax-bugfix-staged` on `codex/kotlin-native-dock`.
- Preserve minSdk/targetSdk 30; compileSdk 35 must not change the targetSdk contract.
- Run Gradle with `/opt/homebrew/opt/openjdk@21`, not the current JDK 26.
- Pin stable versions; forbid `+`, alpha, beta, RC, and SNAPSHOT dependencies.
- Preserve Portal, Agent, WebRTC, Binder, package, permission, component, and signing contracts.
- Do not change Dock UI/behavior in this phase.
- Do not touch the physical phone or perform any install/flash/reboot/erase/uninstall/data cleanup.
- Use TDD and end every task with focused verification, `git diff --check`, and a commit.
- Java source count starts at 16 and must be exactly 15 after Task 5.
- Approved design: `docs/superpowers/specs/2026-07-21-smartisax-kotlin-native-dock-design.md`.

## Program Decomposition

This is Phase 1. Later independently reviewed plans, in order, are:

1. `smartisax-kotlin-platform-controls`: split `ShellBridge`; migrate controls, heading,
   Wireless ADB, Binder/root/settings/input/capture helpers; retain a Kotlin web facade.
2. `smartisax-kotlin-agent-accessibility`: migrate Agent and Accessibility components.
3. `smartisax-kotlin-portal-webrtc`: migrate Portal, projection, and WebRTC components.
4. `smartisax-native-dock-map-shell`: add the Material Bottom Sheet, map-only WebView,
   typed state flow, localization/accessibility, and remove Web Dock code.
5. `smartisax-kotlin-final-integration`: prove zero project Java, run offline gates, then
   request explicit authorization for device installation/performance testing.

Each later plan is written against the preceding phase's tested code. Do not combine them.

Phase 1 coverage is explicit: Task 1 locks current behavior, Tasks 2–4 establish the pinned
build/APK evidence chain, and Task 5 proves the first Kotlin production boundary. Native UI,
platform controllers, Agent, Portal/WebRTC, zero-Java completion, and real-device performance
are intentionally owned by the five named follow-up plans rather than omitted.

---

### Task 1: Lock the current Smartisax source contract

**Files:**
- Create: `tools/r2-smartisax-kotlin-migration-baseline.py`
- Create: `tests/test_r2_smartisax_kotlin_migration_baseline.py`

**Interfaces:**
- Consumes: current manifest, Java sources, shell assets, and `ShellBridge` annotations.
- Produces: `collect_baseline(repo: Path) -> dict[str, object]` plus a JSON CLI report.

- [ ] **Step 1: Write the failing test**

```python
import importlib.util
import json
import pathlib
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "tools/r2-smartisax-kotlin-migration-baseline.py"


def load_module():
    spec = importlib.util.spec_from_file_location("smartisax_baseline", SCRIPT)
    module = importlib.util.module_from_spec(spec)
    assert spec.loader is not None
    spec.loader.exec_module(module)
    return module


class SmartisaxKotlinMigrationBaselineTest(unittest.TestCase):
    def test_current_source_contract(self):
        baseline = load_module().collect_baseline(ROOT)
        self.assertEqual(baseline["manifest"], {
            "package": "com.smartisax.browser", "version_name": "0.7.19",
            "version_code": 70, "min_sdk": 30, "target_sdk": 30,
        })
        self.assertEqual(baseline["java"]["file_count"], 16)
        self.assertEqual(baseline["java"]["line_count"], 10315)
        self.assertEqual(baseline["javascript_interfaces"], [
            "disablePortal", "disablePortalAutoStart", "disableWirelessAdb",
            "enablePortal", "enablePortalAutoStart", "enableWirelessAdb",
            "getAgentStatus", "getHeadingStatus", "getPortalStatus",
            "getQuickToggleStatus", "getSystemThemeStatus", "getWirelessAdbStatus",
            "saveAgentConfig", "setQuickBrightness", "setSystemThemeMode",
            "startAgent", "stopAgent", "toggleQuickControl",
        ])
        self.assertIn("apps/SmartisaxShell/assets-src/shell.ts", baseline["sha256"])
        json.dumps(baseline, sort_keys=True)
```

- [ ] **Step 2: Verify the expected failure**

```bash
python3 -m unittest tests.test_r2_smartisax_kotlin_migration_baseline -v
```

Expected: `FileNotFoundError` for the missing collector.

- [ ] **Step 3: Implement the collector**

```python
#!/usr/bin/env python3
import argparse, hashlib, json, pathlib, re
import xml.etree.ElementTree as ET

ANDROID = "{http://schemas.android.com/apk/res/android}"
INTERFACE = re.compile(r"@JavascriptInterface\s+public\s+(?:String|void)\s+(\w+)\s*\(")


def sha256(path: pathlib.Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def collect_baseline(repo: pathlib.Path) -> dict[str, object]:
    app = repo / "apps/SmartisaxShell"
    manifest_path = app / "AndroidManifest.xml"
    manifest = ET.parse(manifest_path).getroot()
    sdk = manifest.find("uses-sdk")
    if sdk is None:
        raise ValueError("manifest missing uses-sdk")
    java = sorted((app / "src").rglob("*.java"))
    bridge = (app / "src/com/smartisax/browser/ShellBridge.java").read_text("utf-8")
    inputs = [manifest_path, app / "assets-src/shell.ts", app / "assets/shell/index.html",
              app / "assets/shell/shell.css", *java]
    return {
        "manifest": {
            "package": manifest.attrib["package"],
            "version_name": manifest.attrib[ANDROID + "versionName"],
            "version_code": int(manifest.attrib[ANDROID + "versionCode"]),
            "min_sdk": int(sdk.attrib[ANDROID + "minSdkVersion"]),
            "target_sdk": int(sdk.attrib[ANDROID + "targetSdkVersion"]),
        },
        "java": {"file_count": len(java), "line_count": sum(
            len(path.read_text("utf-8").splitlines()) for path in java)},
        "javascript_interfaces": sorted(INTERFACE.findall(bridge)),
        "sha256": {str(path.relative_to(repo)): sha256(path) for path in inputs},
    }


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", type=pathlib.Path, default=pathlib.Path(__file__).parents[1])
    parser.add_argument("--output", type=pathlib.Path)
    args = parser.parse_args()
    text = json.dumps(collect_baseline(args.repo.resolve()), indent=2, sort_keys=True) + "\n"
    if args.output:
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(text, "utf-8")
    else:
        print(text, end="")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
```

- [ ] **Step 4: Run focused verification and record ignored evidence**

```bash
python3 -m unittest tests.test_r2_smartisax_kotlin_migration_baseline -v
python3 tools/r2-smartisax-kotlin-migration-baseline.py \
  --output hard-rom/inspect/kotlin-native-dock/source-baseline.json
git diff --check
```

Expected: test passes and JSON reports 16 files, 10,315 lines, and 18 bridge methods.

- [ ] **Step 5: Commit**

```bash
git add tools/r2-smartisax-kotlin-migration-baseline.py \
  tests/test_r2_smartisax_kotlin_migration_baseline.py
git commit -m "test(shell): lock Kotlin migration baseline"
```

---

### Task 2: Add the pinned Gradle/Kotlin toolchain

**Files:**
- Modify: `.gitignore`
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`
- Create: `gradle/libs.versions.toml`
- Generate: `gradlew`, `gradlew.bat`, `gradle/wrapper/*`
- Modify: `tests/test_r2_smartisax_kotlin_migration_baseline.py`

**Interfaces:**
- Consumes: official Gradle distribution, JDK 21, Google Maven, Maven Central.
- Produces: fixed `./gradlew` and version catalog for Task 3.

- [ ] **Step 1: Add a failing toolchain contract test**

```python
    def test_gradle_toolchain_is_pinned(self):
        wrapper = (ROOT / "gradle/wrapper/gradle-wrapper.properties").read_text("utf-8")
        catalog = (ROOT / "gradle/libs.versions.toml").read_text("utf-8")
        properties = (ROOT / "gradle.properties").read_text("utf-8")
        self.assertIn("gradle-8.13-bin.zip", wrapper)
        self.assertIn(
            "distributionSha256Sum=20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78",
            wrapper,
        )
        self.assertIn('agp = "8.13.2"', catalog)
        self.assertIn('kotlin = "2.3.21"', catalog)
        self.assertIn('material = "1.14.0"', catalog)
        self.assertNotRegex(catalog, r'version\s*=\s*"[^\"]*\+[^\"]*"')
        self.assertIn("org.gradle.java.home=/opt/homebrew/opt/openjdk@21", properties)
```

- [ ] **Step 2: Verify failure**

```bash
python3 -m unittest tests.test_r2_smartisax_kotlin_migration_baseline -v
```

Expected: missing wrapper/catalog error.

- [ ] **Step 3: Create Gradle configuration**

`settings.gradle.kts`:

```kotlin
pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "Smartisax"
include(":apps:SmartisaxShell")
```

`build.gradle.kts`:

```kotlin
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
}
```

`gradle.properties`:

```properties
org.gradle.caching=true
org.gradle.configuration-cache=true
org.gradle.daemon=false
org.gradle.java.home=/opt/homebrew/opt/openjdk@21
org.gradle.jvmargs=-Xmx4g -Dfile.encoding=UTF-8
android.useAndroidX=true
android.nonTransitiveRClass=true
kotlin.code.style=official
```

`gradle/libs.versions.toml`:

```toml
[versions]
agp = "8.13.2"
kotlin = "2.3.21"
material = "1.14.0"
appcompat = "1.7.1"
core = "1.16.0"
lifecycle = "2.9.4"
recyclerview = "1.4.0"
coroutines = "1.11.0"
junit = "4.13.2"
robolectric = "4.16.1"
androidx-test-core = "1.7.0"
androidx-test-ext = "1.3.0"
androidx-test-runner = "1.7.0"
espresso = "3.7.0"

[libraries]
material = { module = "com.google.android.material:material", version.ref = "material" }
appcompat = { module = "androidx.appcompat:appcompat", version.ref = "appcompat" }
core-ktx = { module = "androidx.core:core-ktx", version.ref = "core" }
lifecycle-runtime-ktx = { module = "androidx.lifecycle:lifecycle-runtime-ktx", version.ref = "lifecycle" }
lifecycle-viewmodel-ktx = { module = "androidx.lifecycle:lifecycle-viewmodel-ktx", version.ref = "lifecycle" }
recyclerview = { module = "androidx.recyclerview:recyclerview", version.ref = "recyclerview" }
coroutines-android = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-android", version.ref = "coroutines" }
coroutines-test = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-test", version.ref = "coroutines" }
junit = { module = "junit:junit", version.ref = "junit" }
robolectric = { module = "org.robolectric:robolectric", version.ref = "robolectric" }
androidx-test-core = { module = "androidx.test:core-ktx", version.ref = "androidx-test-core" }
androidx-test-ext-junit = { module = "androidx.test.ext:junit-ktx", version.ref = "androidx-test-ext" }
androidx-test-runner = { module = "androidx.test:runner", version.ref = "androidx-test-runner" }
espresso-core = { module = "androidx.test.espresso:espresso-core", version.ref = "espresso" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
```

- [ ] **Step 4: Generate the wrapper from a verified official ZIP**

```bash
foundation_tmp="$(mktemp -d)"
curl -fsSL https://services.gradle.org/distributions/gradle-8.13-bin.zip \
  -o "$foundation_tmp/gradle-8.13-bin.zip"
curl -fsSL https://services.gradle.org/distributions/gradle-8.13-bin.zip.sha256 \
  -o "$foundation_tmp/gradle-8.13-bin.zip.sha256"
test "$(shasum -a 256 "$foundation_tmp/gradle-8.13-bin.zip" | awk '{print $1}')" = \
  "$(tr -d '[:space:]' < "$foundation_tmp/gradle-8.13-bin.zip.sha256")"
unzip -q "$foundation_tmp/gradle-8.13-bin.zip" -d "$foundation_tmp"
JAVA_HOME=/opt/homebrew/opt/openjdk@21 "$foundation_tmp/gradle-8.13/bin/gradle" \
  wrapper --gradle-version 8.13 --distribution-type bin
./gradlew --version
```

After generation, use `apply_patch` to add this exact line to
`gradle/wrapper/gradle-wrapper.properties`:

```properties
distributionSha256Sum=20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78
```

Run `./gradlew --version` again. Expected: Gradle 8.13 on JVM 21 with wrapper
distribution checksum enforcement. Do not commit the ZIP.

- [ ] **Step 5: Ignore local state, verify, and commit**

Append to `.gitignore`:

```gitignore
# Gradle/Kotlin local state
.gradle/
.kotlin/
local.properties
```

Then run:

```bash
python3 -m unittest tests.test_r2_smartisax_kotlin_migration_baseline -v
git diff --check
git add .gitignore settings.gradle.kts build.gradle.kts gradle.properties \
  gradle/libs.versions.toml gradlew gradlew.bat gradle/wrapper \
  tests/test_r2_smartisax_kotlin_migration_baseline.py
git commit -m "build(shell): add pinned Kotlin Android toolchain"
```

---

### Task 3: Configure a side-by-side Android application build

**Files:**
- Create: `apps/SmartisaxShell/build.gradle.kts`
- Create: `apps/SmartisaxShell/proguard-rules.pro`
- Generate: `apps/SmartisaxShell/gradle.lockfile`
- Generate: `gradle/verification-metadata.xml`
- Modify: `tests/test_r2_smartisax_kotlin_migration_baseline.py`

**Interfaces:**
- Consumes: version catalog, existing manifest/res/assets/src trees, WebRTC AAR, Bun, and APK key.
- Produces: `assembleRelease`, `testDebugUnitTest`, `lintDebug`, and signed release APK.

- [ ] **Step 1: Add the failing module contract test**

Add `import xml.etree.ElementTree as ET` and
`ANDROID = "{http://schemas.android.com/apk/res/android}"`, then add:

```python
    def test_android_module_preserves_runtime_contract(self):
        build = (ROOT / "apps/SmartisaxShell/build.gradle.kts").read_text("utf-8")
        manifest = ET.parse(ROOT / "apps/SmartisaxShell/AndroidManifest.xml").getroot()
        for expected in (
            "compileSdk = 35", "minSdk = 30", "targetSdk = 30",
            'applicationId = "com.smartisax.browser"', 'java.srcDirs("src")',
            'kotlin.srcDir("src")', 'assets.srcDirs("assets")',
            "webrtc-sdk-android-125.6422.07.aar", "generateShellAssets",
        ):
            self.assertIn(expected, build)
        sdk = manifest.find("uses-sdk")
        self.assertIsNotNone(sdk)
        self.assertEqual(sdk.attrib[ANDROID + "minSdkVersion"], "30")
        self.assertEqual(sdk.attrib[ANDROID + "targetSdkVersion"], "30")
        self.assertTrue((ROOT / "apps/SmartisaxShell/gradle.lockfile").is_file())
        self.assertTrue((ROOT / "gradle/verification-metadata.xml").is_file())
```

- [ ] **Step 2: Verify failure**

```bash
python3 -m unittest tests.test_r2_smartisax_kotlin_migration_baseline -v
```

Expected: missing `apps/SmartisaxShell/build.gradle.kts`.

- [ ] **Step 3: Preserve the legacy manifest contract**

Do not edit `AndroidManifest.xml` in this phase. Keep package, version, minSdk, targetSdk,
permissions, components, filters, and metadata so the legacy builder remains a valid
comparison. The Gradle `defaultConfig` in Step 4 must repeat exactly the same values.

- [ ] **Step 4: Create the module build**

```kotlin
// apps/SmartisaxShell/build.gradle.kts
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

val keyPass = providers.environmentVariable("SMARTISAX_KEY_PASS")
    .orElse("SmartisaxApk2026")

android {
    namespace = "com.smartisax.browser"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.smartisax.browser"
        minSdk = 30
        targetSdk = 30
        versionCode = 70
        versionName = "0.7.19"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    signingConfigs {
        create("release") {
            storeFile = rootProject.file("hard-rom/keys/smartisax_apk.jks")
            storePassword = keyPass.get()
            keyAlias = "smartisax-apk"
            keyPassword = keyPass.get()
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }
    buildTypes {
        debug { applicationIdSuffix = ".debug" }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro")
        }
    }
    sourceSets["main"].apply {
        manifest.srcFile("AndroidManifest.xml")
        java.srcDirs("src")
        res.srcDirs("res")
        assets.srcDirs("assets")
    }
    sourceSets["test"].java.srcDirs("test")
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    buildFeatures { buildConfig = false; viewBinding = true }
    packaging { jniLibs.useLegacyPackaging = false }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_1_8)
        allWarningsAsErrors.set(true)
    }
    sourceSets["main"].kotlin.srcDir("src")
    sourceSets["test"].kotlin.srcDir("test")
}

val bun = providers.environmentVariable("BUN").orElse("/opt/homebrew/bin/bun")
val generateShellAssets by tasks.registering(Exec::class) {
    workingDir(rootProject.projectDir)
    inputs.file("assets-src/shell.ts")
    inputs.files(fileTree("assets/shell/vendor"))
    outputs.file("assets/shell/shell.js")
    commandLine(bun.get(), "build", "apps/SmartisaxShell/assets-src/shell.ts",
        "--outfile", "apps/SmartisaxShell/assets/shell/shell.js",
        "--format", "iife", "--target", "browser")
}
tasks.named("preBuild").configure { dependsOn(generateShellAssets) }

dependencies {
    implementation(files(rootProject.file(
        "third_party/webrtc-sdk/android/125.6422.07/webrtc-sdk-android-125.6422.07.aar")))
    implementation(libs.material)
    implementation(libs.appcompat)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.viewmodel.ktx)
    implementation(libs.recyclerview)
    implementation(libs.coroutines.android)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.coroutines.test)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.espresso.core)
}

dependencyLocking {
    lockAllConfigurations()
}
```

Create `proguard-rules.pro`:

```proguard
# R8 is disabled during behavior-equivalent Kotlin migration.
# Add keep rules only with a separately reviewed shrinking change.
```

- [ ] **Step 5: Run the Gradle gates**

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@21
export ANDROID_SDK_ROOT="$PWD/third_party/android-sdk"
test -f hard-rom/keys/smartisax_apk.jks || tools/r2-build-smartisax-shell.sh
./gradlew --no-daemon :apps:SmartisaxShell:dependencies \
  --configuration releaseRuntimeClasspath --write-locks \
  --write-verification-metadata sha256
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest
./gradlew --no-daemon :apps:SmartisaxShell:assembleRelease
```

Expected: exit 0 and signed APK at
`apps/SmartisaxShell/build/outputs/apk/release/SmartisaxShell-release.apk`.

- [ ] **Step 6: Verify and commit**

```bash
python3 -m unittest tests.test_r2_smartisax_kotlin_migration_baseline -v
git diff --check
git add apps/SmartisaxShell/build.gradle.kts apps/SmartisaxShell/proguard-rules.pro \
  apps/SmartisaxShell/gradle.lockfile gradle/verification-metadata.xml \
  tests/test_r2_smartisax_kotlin_migration_baseline.py
git commit -m "build(shell): add side-by-side Android Gradle build"
```

---

### Task 4: Verify the Gradle APK and preserve the legacy comparison path

**Files:**
- Rename: `tools/r2-build-smartisax-shell.sh` to `tools/r2-build-smartisax-shell-legacy-java.sh`
- Create: `tools/r2-build-smartisax-shell.sh`
- Create: `tools/r2-build-smartisax-shell-gradle.sh`
- Create: `tools/r2-verify-smartisax-apk.py`
- Create: `tests/test_r2_verify_smartisax_apk.py`

**Interfaces:**
- Consumes: Gradle APK, current key, apksigner, zipalign, AAPT2, and legacy builder.
- Produces: canonical APK, SHA manifest, `verify_apk()`, and backend selector.

- [ ] **Step 1: Write failing verifier tests**

```python
import importlib.util, pathlib, tempfile, unittest, zipfile

ROOT = pathlib.Path(__file__).resolve().parents[1]
SCRIPT = ROOT / "tools/r2-verify-smartisax-apk.py"


def load_module():
    spec = importlib.util.spec_from_file_location("smartisax_apk_verify", SCRIPT)
    module = importlib.util.module_from_spec(spec)
    assert spec.loader is not None
    spec.loader.exec_module(module)
    return module


class SmartisaxApkVerifierTest(unittest.TestCase):
    def test_rejects_compressed_resources_arsc(self):
        module = load_module()
        with tempfile.TemporaryDirectory() as directory:
            apk = pathlib.Path(directory) / "bad.apk"
            with zipfile.ZipFile(apk, "w") as archive:
                archive.writestr("resources.arsc", b"arsc", zipfile.ZIP_DEFLATED)
                archive.writestr("classes.dex", b"dex")
                archive.writestr("assets/shell/index.html", b"html")
                archive.writestr("assets/shell/shell.js", b"js")
                archive.writestr("lib/arm64-v8a/libjingle_peerconnection_so.so", b"so")
                archive.writestr("lib/armeabi-v7a/libjingle_peerconnection_so.so", b"so")
            with self.assertRaisesRegex(ValueError, "resources.arsc must be STORED"):
                module.verify_zip_contract(apk)

    def test_requires_both_webrtc_abis(self):
        module = load_module()
        with tempfile.TemporaryDirectory() as directory:
            apk = pathlib.Path(directory) / "missing.apk"
            with zipfile.ZipFile(apk, "w") as archive:
                archive.writestr("resources.arsc", b"arsc", zipfile.ZIP_STORED)
                archive.writestr("classes.dex", b"dex")
                archive.writestr("assets/shell/index.html", b"html")
                archive.writestr("assets/shell/shell.js", b"js")
                archive.writestr("lib/arm64-v8a/libjingle_peerconnection_so.so", b"so")
            with self.assertRaisesRegex(ValueError, "armeabi-v7a"):
                module.verify_zip_contract(apk)
```

- [ ] **Step 2: Verify failure**

```bash
python3 -m unittest tests.test_r2_verify_smartisax_apk -v
```

Expected: missing verifier error.

- [ ] **Step 3: Implement the verifier**

```python
#!/usr/bin/env python3
import argparse, json, pathlib, re, struct, subprocess, zipfile

REQUIRED = {
    "classes.dex", "resources.arsc", "assets/shell/index.html",
    "assets/shell/shell.js",
    "lib/arm64-v8a/libjingle_peerconnection_so.so",
    "lib/armeabi-v7a/libjingle_peerconnection_so.so",
}


def data_offset(stream, info: zipfile.ZipInfo) -> int:
    stream.seek(info.header_offset)
    header = stream.read(30)
    if len(header) != 30:
        raise ValueError(f"truncated local header: {info.filename}")
    signature, *_unused, name_len, extra_len = struct.unpack("<IHHHHHIIIHH", header)
    if signature != 0x04034B50:
        raise ValueError(f"bad local header: {info.filename}")
    return info.header_offset + 30 + name_len + extra_len


def verify_zip_contract(apk: pathlib.Path) -> dict[str, object]:
    with apk.open("rb") as stream, zipfile.ZipFile(apk) as archive:
        names = set(archive.namelist())
        missing = sorted(REQUIRED - names)
        if missing:
            raise ValueError("missing APK entries: " + ", ".join(missing))
        arsc = archive.getinfo("resources.arsc")
        if arsc.compress_type != zipfile.ZIP_STORED:
            raise ValueError("resources.arsc must be STORED")
        offset = data_offset(stream, arsc)
        if offset % 4:
            raise ValueError(f"resources.arsc must be 4-byte aligned: {offset}")
        return {"entry_count": len(names), "resources_arsc_offset": offset}


def verify_apk(apk: pathlib.Path, aapt2: pathlib.Path) -> dict[str, object]:
    result = verify_zip_contract(apk)
    badging = subprocess.check_output([str(aapt2), "dump", "badging", str(apk)], text=True)
    patterns = [
        r"package: name='com\.smartisax\.browser' versionCode='70' versionName='0\.7\.19'",
        r"sdkVersion:'30'", r"targetSdkVersion:'30'",
        r"launchable-activity: name='com\.smartisax\.browser\.ShellActivity'",
    ]
    for pattern in patterns:
        if re.search(pattern, badging) is None:
            raise ValueError(f"APK badging contract missing: {pattern}")
    result.update(package="com.smartisax.browser", version_code=70, version_name="0.7.19")
    return result


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("apk", type=pathlib.Path)
    parser.add_argument("--aapt2", type=pathlib.Path, required=True)
    args = parser.parse_args()
    print(json.dumps(verify_apk(args.apk, args.aapt2), indent=2, sort_keys=True))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
```

- [ ] **Step 4: Preserve the legacy builder and create the dispatcher**

Run `git mv tools/r2-build-smartisax-shell.sh tools/r2-build-smartisax-shell-legacy-java.sh`,
then create:

```bash
#!/usr/bin/env bash
set -euo pipefail
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
case "${SMARTISAX_BUILD_BACKEND:-gradle}" in
  gradle) exec "${ROOT_DIR}/tools/r2-build-smartisax-shell-gradle.sh" "$@" ;;
  legacy-java)
    if find "${ROOT_DIR}/apps/SmartisaxShell/src" -name '*.kt' -print -quit | grep -q .; then
      echo "legacy-java cannot compile Kotlin; use the pre-conversion commit" >&2
      exit 2
    fi
    exec "${ROOT_DIR}/tools/r2-build-smartisax-shell-legacy-java.sh" "$@"
    ;;
  *) echo "SMARTISAX_BUILD_BACKEND must be gradle or legacy-java" >&2; exit 2 ;;
esac
```

- [ ] **Step 5: Add the Gradle build wrapper**

```bash
#!/usr/bin/env bash
set -euo pipefail
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@21}"
ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-${ROOT_DIR}/third_party/android-sdk}"
AAPT2="${AAPT2:-${ROOT_DIR}/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/aapt2}"
ZIPALIGN="${ZIPALIGN:-${ROOT_DIR}/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/zipalign}"
APKSIGNER="${APKSIGNER:-${ROOT_DIR}/third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/apksigner}"
KEYTOOL="${KEYTOOL:-${JAVA_HOME}/bin/keytool}"
KEYSTORE="${ROOT_DIR}/hard-rom/keys/smartisax_apk.jks"
KEY_PASS="${SMARTISAX_KEY_PASS:-SmartisaxApk2026}"
SOURCE_APK="${ROOT_DIR}/apps/SmartisaxShell/build/outputs/apk/release/SmartisaxShell-release.apk"
OUT_DIR="${ROOT_DIR}/hard-rom/build/apk"
OUT_APK="${OUT_DIR}/SmartisaxShell.apk"
MANIFEST="${OUT_DIR}/SmartisaxShell.SHA256SUMS.txt"

mkdir -p "$OUT_DIR" "$(dirname "$KEYSTORE")"
if [ ! -f "$KEYSTORE" ]; then
  "$KEYTOOL" -genkeypair -keystore "$KEYSTORE" -storepass "$KEY_PASS" \
    -keypass "$KEY_PASS" -alias smartisax-apk -keyalg RSA -keysize 4096 \
    -validity 7300 -dname 'CN=Smartisax APK, OU=ROM, O=Smartisax, L=Beijing, ST=Beijing, C=CN'
  chmod 600 "$KEYSTORE"
fi
export JAVA_HOME ANDROID_SDK_ROOT SMARTISAX_KEY_PASS="$KEY_PASS"
"${ROOT_DIR}/gradlew" --no-daemon :apps:SmartisaxShell:clean :apps:SmartisaxShell:assembleRelease
cp "$SOURCE_APK" "$OUT_APK"
JAVA_HOME="$JAVA_HOME" "$APKSIGNER" verify --min-sdk-version 30 "$OUT_APK"
"$ZIPALIGN" -c -p 4 "$OUT_APK"
python3 "${ROOT_DIR}/tools/r2-verify-smartisax-apk.py" "$OUT_APK" --aapt2 "$AAPT2"
{
  echo "apk=${OUT_APK}"
  echo "build_backend=gradle"
  echo "gradle=8.13"
  echo "agp=8.13.2"
  echo "kotlin=2.3.21"
  echo "jdk=$(${JAVA_HOME}/bin/java -version 2>&1 | head -n 1)"
  shasum -a 256 "$OUT_APK" "${ROOT_DIR}/apps/SmartisaxShell/assets/shell/shell.js" \
    "${ROOT_DIR}/third_party/webrtc-sdk/android/125.6422.07/webrtc-sdk-android-125.6422.07.aar"
} > "$MANIFEST"
echo "Built: ${OUT_APK}"
echo "Manifest: ${MANIFEST}"
```

Run:

```bash
chmod +x tools/r2-build-smartisax-shell.sh \
  tools/r2-build-smartisax-shell-gradle.sh \
  tools/r2-build-smartisax-shell-legacy-java.sh \
  tools/r2-verify-smartisax-apk.py
```

- [ ] **Step 6: Compare both build contracts before Kotlin conversion**

```bash
SMARTISAX_BUILD_BACKEND=legacy-java tools/r2-build-smartisax-shell.sh
cp hard-rom/build/apk/SmartisaxShell.apk hard-rom/build/apk/SmartisaxShell-legacy.apk
SMARTISAX_BUILD_BACKEND=gradle tools/r2-build-smartisax-shell.sh
cp hard-rom/build/apk/SmartisaxShell.apk hard-rom/build/apk/SmartisaxShell-gradle.apk
for apk in hard-rom/build/apk/SmartisaxShell-{legacy,gradle}.apk; do
  python3 tools/r2-verify-smartisax-apk.py "$apk" \
    --aapt2 third_party/android-build-tools/build-tools_r35.0.1_macosx/android-15/aapt2
done
python3 tools/r2-agent0-offline-tests.py
```

Expected: both APKs pass package/version/SDK/resource/assets/ABI checks and Agent offline
tests retain their PASS marker. Byte equality is not required.

- [ ] **Step 7: Verify and commit**

```bash
python3 -m unittest tests.test_r2_verify_smartisax_apk \
  tests.test_r2_smartisax_kotlin_migration_baseline -v
git diff --check
git add tools/r2-build-smartisax-shell.sh tools/r2-build-smartisax-shell-gradle.sh \
  tools/r2-build-smartisax-shell-legacy-java.sh tools/r2-verify-smartisax-apk.py \
  tests/test_r2_verify_smartisax_apk.py
git commit -m "build(shell): verify Gradle APK contract"
```

---

### Task 5: Prove production mixed Java/Kotlin migration

**Files:**
- Delete: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.java`
- Create: `apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt`
- Create: `apps/SmartisaxShell/test/com/smartisax/browser/KotlinMigrationContractTest.kt`
- Modify: `tests/test_r2_smartisax_kotlin_migration_baseline.py`

**Interfaces:**
- Consumes: Java implementations in `SmartisaxAgentProviders` and `StepRequest`.
- Produces: Java-compatible `id()`, `needsVision()`, and checked-exception `plan()`.

- [ ] **Step 1: Add failing source and compatibility tests**

In `test_current_source_contract`, change the migration-state assertions to:

```python
        self.assertEqual(baseline["java"]["file_count"], 15)
        self.assertEqual(baseline["java"]["line_count"], 10306)
```

The initial 16/10,315 evidence remains in the ignored Phase 1 baseline JSON and the Task 1
commit. Then add to the Python test:

```python
    def test_first_production_interface_is_kotlin(self):
        source = ROOT / "apps/SmartisaxShell/src/com/smartisax/browser"
        self.assertFalse((source / "SmartisaxAgentProvider.java").exists())
        self.assertTrue((source / "SmartisaxAgentProvider.kt").exists())
        self.assertEqual(len(list(source.glob("*.java"))), 15)
```

Create the Kotlin test:

```kotlin
package com.smartisax.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KotlinMigrationContractTest {
    @Test
    fun agentProviderRetainsJavaVisibleContract() {
        val type = SmartisaxAgentProvider::class.java
        assertEquals(String::class.java, type.getMethod("id").returnType)
        assertEquals(Boolean::class.javaPrimitiveType, type.getMethod("needsVision").returnType)
        val plan = type.getMethod("plan", SmartisaxAgentRuntime.StepRequest::class.java)
        assertEquals(SmartisaxAgentAction::class.java, plan.returnType)
        assertTrue(plan.exceptionTypes.contains(Exception::class.java))
    }
}
```

- [ ] **Step 2: Verify the source test fails and the old Java contract test passes**

```bash
python3 -m unittest tests.test_r2_smartisax_kotlin_migration_baseline -v
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest \
  --tests com.smartisax.browser.KotlinMigrationContractTest
```

Expected: Python fails because Java still exists; reflection passes against the old Java
interface, establishing the interoperability contract to preserve.

- [ ] **Step 3: Replace the interface with Kotlin**

```kotlin
package com.smartisax.browser

internal interface SmartisaxAgentProvider {
    fun id(): String

    fun needsVision(): Boolean

    @Throws(Exception::class)
    fun plan(request: SmartisaxAgentRuntime.StepRequest): SmartisaxAgentAction
}
```

Delete the Java file. Do not change Java implementations or runtime behavior.

- [ ] **Step 4: Run focused and full Phase 1 gates**

```bash
python3 -m unittest tests.test_r2_smartisax_kotlin_migration_baseline \
  tests.test_r2_verify_smartisax_apk -v
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest
./gradlew --no-daemon :apps:SmartisaxShell:lintDebug
tools/r2-build-smartisax-shell.sh
python3 tools/r2-agent0-offline-tests.py
SMARTISAX_BUILD_BACKEND=legacy-java tools/r2-build-smartisax-shell.sh; test $? -eq 2
git diff --check
```

Expected: tests/lint/build/offline Agent gates pass; canonical APK verifies; Java count is
15; legacy backend fails fast only because Kotlin now exists.

- [ ] **Step 5: Commit**

```bash
git add apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.java \
  apps/SmartisaxShell/src/com/smartisax/browser/SmartisaxAgentProvider.kt \
  apps/SmartisaxShell/test/com/smartisax/browser/KotlinMigrationContractTest.kt \
  tests/test_r2_smartisax_kotlin_migration_baseline.py
git commit -m "refactor(shell): begin production Kotlin migration"
```

---

## Phase 1 Completion Gate

Run:

```bash
git status --short --branch
python3 -m unittest tests.test_r2_smartisax_kotlin_migration_baseline \
  tests.test_r2_verify_smartisax_apk -v
./gradlew --no-daemon :apps:SmartisaxShell:testDebugUnitTest
./gradlew --no-daemon :apps:SmartisaxShell:lintDebug
tools/r2-build-smartisax-shell.sh
python3 tools/r2-agent0-offline-tests.py
git diff --check
```

Required evidence:

- clean `codex/kotlin-native-dock` worktree
- Gradle 8.13, AGP 8.13.2, Kotlin 2.3.21, JDK 21 in the local manifest
- signed package `com.smartisax.browser`, version 0.7.19/70, min/target 30
- both WebRTC ABIs and shell assets present
- Java source count exactly 15
- unit tests, lint, APK checks, Agent offline tests all pass
- no device interaction

If any gate fails, repair Phase 1 before writing/executing the platform-controls plan.
