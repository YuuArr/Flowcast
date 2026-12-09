plugins {
    `java-test-fixtures`
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

kotlin { jvmToolchain(21) }

dependencies {
    api(libs.kotlinx.serialization.json)
    api(libs.coroutines.core)
    api(libs.okhttp)
    implementation(libs.anthropic.java)
    testImplementation(libs.junit)
    testImplementation(libs.mockwebserver)
}
