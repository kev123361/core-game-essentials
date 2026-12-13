plugins {
    `java-library`
}

dependencies {
    api(project(":platform-core"))
    api(libs.gdx.core)
    api(libs.gdx.freetype)
    api(libs.gdx.controllers.core)

    testImplementation(project(":platform-testkit"))
    testRuntimeOnly(libs.junit.platform.launcher)
}
