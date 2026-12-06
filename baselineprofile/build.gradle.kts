/*
 *
 *   Copyright 2023 Einstein Blanco
 *
 *   Licensed under the GNU General Public License v3.0 (the "License");
 *   you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *       https://www.gnu.org/licenses/gpl-3.0
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 *
 */

import groovy.json.JsonSlurper
import java.util.Locale
import kotlin.math.abs
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.test)
    alias(libs.plugins.androidx.baselineprofile)
}

android {
    namespace = "com.eblan.launcher.baselineprofile"
    compileSdk = 37

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    defaultConfig {
        minSdk = 29
        targetSdk = 36

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    targetProjectPath = ":app"
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

baselineProfile {
    useConnectedDevices = true
}

dependencies {
    implementation(libs.androidx.benchmark.macro.junit4)
    implementation(libs.androidx.test.ext.junit.ktx)
    implementation(libs.androidx.test.runner)
    implementation(libs.androidx.test.uiautomator)
}

androidComponents {
    onVariants { v ->
        val artifactsLoader = v.artifacts.getBuiltArtifactsLoader()
        v.instrumentationRunnerArguments.put(
            "targetAppId",
            v.testedApks.map { artifactsLoader.load(it)?.applicationId ?: "com.eblan.launcher" },
        )
    }
}

tasks.register("updateBenchmarkReadme") {
    group = "verification"
    description = "Updates the README.md Benchmarks table from the latest Macrobenchmark JSON output."

    val readmeFile = rootProject.layout.projectDirectory.file("README.md").asFile
    val searchRoots = listOf(
        rootProject.layout.projectDirectory.dir("benchmark-results").asFile,
        layout.buildDirectory.dir("outputs/connected_android_test_additional_output/benchmarkRelease/connected").get().asFile,
    )

    doLast {
        val jsonFile = searchRoots
            .filter { it.exists() }
            .flatMap { root -> root.walkTopDown().filter { it.isFile && it.name.endsWith("-benchmarkData.json") }.toList() }
            .maxByOrNull { it.lastModified() }
            ?: error("No *-benchmarkData.json found in benchmark-results/ or baselineprofile/build/outputs/.")

        fun Any?.asMap(): Map<*, *>? = this as? Map<*, *>
        fun Map<*, *>.doubleValue(key: String): Double = (this[key] as Number).toDouble()

        val root = JsonSlurper().parse(jsonFile).asMap()
            ?: error("Unexpected JSON format in ${jsonFile.absolutePath}")
        val sdk = (
            root["context"].asMap()
                ?.get("build").asMap()
                ?.get("version").asMap()
                ?.get("sdk") as? Number
            )?.toInt()
        val benchmarks = (root["benchmarks"] as? List<*>).orEmpty().filterIsInstance<Map<*, *>>()

        fun findMetrics(name: String): Pair<Int, Map<*, *>> {
            val entry = benchmarks.firstOrNull { it["name"] == name }
                ?: error("Missing benchmark '$name' in ${jsonFile.absolutePath}")
            val iterations = (entry["repeatIterations"] as? Number)?.toInt() ?: 0
            val ttid = entry["metrics"].asMap()?.get("timeToInitialDisplayMs").asMap()
                ?: error("Missing timeToInitialDisplayMs for '$name' in ${jsonFile.absolutePath}")
            return iterations to ttid
        }

        val (iterations, none) = findMetrics("startupCompilationNone")
        val (_, baseline) = findMetrics("startupCompilationBaselineProfiles")

        fun fmtMs(value: Double): String = String.format(Locale.US, "%.1f ms", value)
        fun fmtDelta(noneVal: Double, baseVal: Double): String {
            val diff = baseVal - noneVal
            val pct = (diff / noneVal) * 100.0
            val sign = if (diff <= 0.0) "−" else "+"
            return String.format(Locale.US, "**%s%.1f ms (%s%.1f%%)**", sign, abs(diff), sign, abs(pct))
        }

        val noneMin = none.doubleValue("minimum")
        val noneMed = none.doubleValue("median")
        val noneMax = none.doubleValue("maximum")
        val baseMin = baseline.doubleValue("minimum")
        val baseMed = baseline.doubleValue("median")
        val baseMax = baseline.doubleValue("maximum")

        val meta = buildList {
            add("`timeToInitialDisplayMs`")
            if (iterations > 0) add("$iterations iterations")
            if (sdk != null) add("Android API $sdk")
        }.joinToString(", ")

        val block = buildString {
            appendLine("<!-- BENCHMARK:START -->")
            appendLine("Cold startup ($meta):")
            appendLine()
            appendLine("| Mode | Min | Median | Max |")
            appendLine("| :--- | :---: | :---: | :---: |")
            appendLine("| No Baseline Profile (`CompilationMode.None()`) | ${fmtMs(noneMin)} | **${fmtMs(noneMed)}** | ${fmtMs(noneMax)} |")
            appendLine("| With Baseline Profile (`CompilationMode.Partial(Require)`) | ${fmtMs(baseMin)} | **${fmtMs(baseMed)}** | ${fmtMs(baseMax)} |")
            appendLine("| **Improvement** | ${fmtDelta(noneMin, baseMin)} | ${fmtDelta(noneMed, baseMed)} | ${fmtDelta(noneMax, baseMax)} |")
            append("<!-- BENCHMARK:END -->")
        }

        val startMarker = "<!-- BENCHMARK:START -->"
        val endMarker = "<!-- BENCHMARK:END -->"
        val readme = readmeFile.readText()
        val startIdx = readme.indexOf(startMarker)
        val endIdx = readme.indexOf(endMarker)
        require(startIdx != -1 && endIdx != -1 && endIdx > startIdx) {
            "README.md must contain $startMarker and $endMarker markers."
        }

        val updated = readme.substring(0, startIdx) + block + readme.substring(endIdx + endMarker.length)
        readmeFile.writeText(updated)
        logger.lifecycle("Updated ${readmeFile.name} from ${jsonFile.name}")
    }
}
