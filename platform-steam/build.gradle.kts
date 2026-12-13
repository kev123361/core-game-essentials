plugins {
    `java-library`
}

dependencies {
    api(project(":platform-core"))
    implementation(libs.steamworks4j)

    testImplementation(project(":platform-testkit"))
    testRuntimeOnly(libs.junit.platform.launcher)
}
