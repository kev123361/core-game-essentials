plugins {
    `java-library`
}

dependencies {
    api(project(":platform-gdx"))
    api(libs.gdx.backend.lwjgl3)
    implementation(libs.gdx.controllers.desktop)
    implementation(libs.lwjgl.tinyfd)
    implementation(libs.logback.classic)

    runtimeOnly(libs.gdx.platform) {
        artifact { classifier = "natives-desktop" }
    }
    runtimeOnly(libs.gdx.freetype.platform) {
        artifact { classifier = "natives-desktop" }
    }
    runtimeOnly(libs.lwjgl.tinyfd) {
        artifact { classifier = "natives-linux" }
    }
    runtimeOnly(libs.lwjgl.tinyfd) {
        artifact { classifier = "natives-windows" }
    }

    testImplementation(project(":platform-testkit"))
    testRuntimeOnly(libs.junit.platform.launcher)
}
