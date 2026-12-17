import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Plain Kotlin: the law model, search and the integrity tests need no Android.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    testImplementation(libs.junit)
}

tasks.test {
    useJUnit()
    systemProperty("repo.root", rootDir.absolutePath)
    // The tests read these files, so a change to them must re-run the tests.
    inputs.dir(rootProject.file("legal-sources"))
    inputs.dir(rootProject.file("app/src/main/assets"))
}
