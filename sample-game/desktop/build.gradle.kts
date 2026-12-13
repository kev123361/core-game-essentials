plugins {
    application
}

application {
    mainClass.set("com.longdudegames.sample.desktop.SampleGameLauncher")
}

dependencies {
    implementation(project(":sample-game:core"))
    implementation(project(":platform-desktop"))

    testImplementation(project(":platform-testkit"))
    testRuntimeOnly(libs.junit.platform.launcher)
}
