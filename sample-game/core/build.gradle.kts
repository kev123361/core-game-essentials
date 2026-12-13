plugins {
    `java-library`
}

dependencies {
    api(project(":platform-gdx"))

    testImplementation(project(":platform-testkit"))
    testRuntimeOnly(libs.junit.platform.launcher)
}
