import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `kotlin-dsl`
}

group = "com.eyeson.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    compileOnly(libs.gradle.plugin)
    compileOnly(libs.kotlin.gradle.plugin)
    compileOnly(libs.ksp.gradle.plugin)
}


gradlePlugin {
    plugins {
        register("applicationConventionPlugin") {
            id = libs.plugins.eyeson.application.get().pluginId
            implementationClass = "ApplicationConventionPlugin"
        }
        register("libraryConventionPlugin") {
            id = libs.plugins.eyeson.library.get().pluginId
            implementationClass = "LibraryConventionPlugin"
        }
    }
}

// Android Studio's "Clean and Assemble Project with Tests" runs clean and testClasses of this
// included build together. Gradle then treats clean and compileTestKotlin as conflicting and
// starts neither ("Unable to make progress running work"); an explicit order breaks the tie.
tasks.named("compileTestKotlin") {
    mustRunAfter(tasks.named("clean"))
}
