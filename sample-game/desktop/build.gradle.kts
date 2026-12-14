import io.github.fourlastor.construo.Target

plugins {
    application
    alias(libs.plugins.construo)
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

val fatJar by tasks.registering(Jar::class) {
    archiveClassifier.set("all")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest {
        attributes["Main-Class"] = application.mainClass.get()
    }
    from(sourceSets.main.get().output)
    dependsOn(configurations.runtimeClasspath)
    from({
        configurations.runtimeClasspath.get()
            .filter { it.name.endsWith(".jar") }
            .map { zipTree(it) }
    })
    exclude(
        "META-INF/*.SF",
        "META-INF/*.DSA",
        "META-INF/*.RSA",
        "module-info.class",
        "META-INF/versions/*/module-info.class",
        "steam_appid.txt",
    )
}

construo {
    name.set("sample-game")
    humanName.set("Core Game Essentials Sample")
    jarTask.set("fatJar")
    mainClass.set(application.mainClass.get())

    jlink {
        // Derived via `jdeps --ignore-missing-deps --multi-release 21 --print-module-deps`
        // (includes jdk.unsupported required by LWJGL).
        modules.addAll(
            "java.base",
            "java.desktop",
            "java.naming",
            "java.sql",
            "jdk.unsupported",
        )
        guessModulesFromJar.set(false)
    }

    roast {
        vmArgs.addAll("-Xmx1G")
    }

    targets {
        create<Target.Linux>("linuxX64") {
            architecture.set(Target.Architecture.X86_64)
            jdkUrl.set(
                "https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jdk_x64_linux_hotspot_21.0.13.1_2.tar.gz"
            )
        }
        create<Target.Windows>("winX64") {
            architecture.set(Target.Architecture.X86_64)
            jdkUrl.set(
                "https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jdk_x64_windows_hotspot_21.0.13.1_2.zip"
            )
        }
    }
}
