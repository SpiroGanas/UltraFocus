import org.gradle.testing.jacoco.plugins.JacocoTaskExtension
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory

plugins {
    // Applied first so the JaCoCo extension exists on test tasks before they are configured below.
    jacoco
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
    alias(libs.plugins.ktlint)
    alias(libs.plugins.detekt)
}

android {
    namespace = "com.spiroganas.whattoignore"
    compileSdk {
        version =
            release(37) {
                minorApiLevel = 2
            }
    }

    defaultConfig {
        applicationId = "com.spiroganas.whattoignore"
        minSdk = 33
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            enableUnitTestCoverage = true
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    lint {
        abortOnError = true
        checkDependencies = true
        htmlReport = true
        xmlReport = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

ktlint {
    version.set(libs.versions.ktlint.cli)
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
    source.setFrom("src/main/java", "src/test/java", "src/androidTest/java")
}

// detekt 1.23 bundles its own Kotlin compiler; keep the project's newer Kotlin
// version from leaking into detekt's classpath.
configurations.matching { it.name == "detekt" }.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "org.jetbrains.kotlin") {
            useVersion(
                io.gitlab.arturbosch.detekt
                    .getSupportedKotlinVersion(),
            )
        }
    }
}

tasks.withType<Test>().configureEach {
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
    // Robolectric loads classes without a code-source location; count them too.
    extensions.configure(JacocoTaskExtension::class.java) {
        isIncludeNoLocationClasses = true
        excludes = listOf("jdk.internal.*")
    }
}

/**
 * Fails the build when line coverage of the given packages is below the
 * minimum. Room-generated `_Impl` classes are not counted.
 */
abstract class VerifyCoverageTask : DefaultTask() {
    @get:InputFile
    abstract val report: RegularFileProperty

    @get:Input
    abstract val packages: ListProperty<String>

    @get:Input
    abstract val minimum: Property<Double>

    @TaskAction
    fun verify() {
        val factory = DocumentBuilderFactory.newInstance()
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
        val document = factory.newDocumentBuilder().parse(report.get().asFile)
        val failures = mutableListOf<String>()
        for (prefix in packages.get()) {
            var covered = 0
            var missed = 0
            val packageNodes = document.getElementsByTagName("package")
            for (i in 0 until packageNodes.length) {
                val pkg = packageNodes.item(i) as Element
                val name = pkg.getAttribute("name")
                if (name != prefix && !name.startsWith("$prefix/")) continue
                val classes = pkg.getElementsByTagName("class")
                for (j in 0 until classes.length) {
                    val cls = classes.item(j) as Element
                    if (cls.getAttribute("name").contains("_Impl")) continue
                    val counters = cls.childNodes
                    for (k in 0 until counters.length) {
                        val counter = counters.item(k) as? Element ?: continue
                        if (counter.tagName == "counter" && counter.getAttribute("type") == "LINE") {
                            covered += counter.getAttribute("covered").toInt()
                            missed += counter.getAttribute("missed").toInt()
                        }
                    }
                }
            }
            val total = covered + missed
            val ratio = if (total == 0) 0.0 else covered.toDouble() / total
            val percent = "%.1f".format(ratio * 100)
            logger.lifecycle("Line coverage of $prefix: $percent% ($covered of $total lines)")
            if (ratio < minimum.get()) {
                failures += "$prefix is at $percent%, below ${minimum.get() * 100}%"
            }
        }
        if (failures.isNotEmpty()) throw GradleException("Coverage too low: ${failures.joinToString("; ")}")
    }
}

val verifyCoverage by tasks.registering(VerifyCoverageTask::class) {
    group = "verification"
    description = "Checks that core and data have at least 90% line coverage."
    dependsOn("createDebugUnitTestCoverageReport")
    report.set(layout.buildDirectory.file("reports/coverage/test/debug/report.xml"))
    packages.set(
        listOf(
            "com/spiroganas/whattoignore/core",
            "com/spiroganas/whattoignore/data",
        ),
    )
    minimum.set(0.90)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime)
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.kotlinx.serialization.bom))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.work.testing)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)

    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.uiautomator)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
}
