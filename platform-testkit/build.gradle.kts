plugins {
    `java-library`
}

dependencies {
    api(project(":platform-core"))
    api(platform(libs.junit.bom))
    api(libs.junit.jupiter)
    api(libs.assertj.core)
    api(libs.mockito.core)
    api(libs.mockito.junit.jupiter)

    testRuntimeOnly(libs.junit.platform.launcher)
}
