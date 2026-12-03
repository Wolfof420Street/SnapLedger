plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.ktor)
    alias(libs.plugins.kover)
}

group = "com.wolf.snapledger"
version = "1.0.0"
application {
    mainClass = "com.wolf.snapledger.ApplicationKt"
}

dependencies {
    api(project(":core"))
    implementation(project(":sync-host"))
    implementation(libs.logback)
    implementation(libs.ktor.serverCore)
    implementation(libs.ktor.serverNetty)
    testImplementation(libs.ktor.serverTestHost)
    testImplementation(libs.kotlin.testJunit)
}
