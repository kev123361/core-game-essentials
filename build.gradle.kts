import com.diffplug.gradle.spotless.SpotlessExtension
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication

plugins {
    alias(libs.plugins.spotless) apply false
}

val publishableModules = setOf(
    "platform-core",
    "platform-gdx",
    "platform-desktop",
    "platform-steam",
    "platform-testkit",
)

subprojects {
    group = "com.github.kev123361.core-game-essentials"
    version = property("projectVersion").toString()

    repositories {
        mavenCentral()
    }

    plugins.withType<JavaPlugin> {
        extensions.configure<JavaPluginExtension> {
            toolchain {
                languageVersion.set(JavaLanguageVersion.of(21))
            }
            if (project.name in publishableModules) {
                withSourcesJar()
            }
        }

        tasks.withType<JavaCompile>().configureEach {
            options.encoding = "UTF-8"
            options.compilerArgs.addAll(listOf("-parameters", "-Xlint:unchecked", "-Xlint:deprecation"))
        }

        tasks.withType<Test>().configureEach {
            useJUnitPlatform()
            testLogging {
                events("passed", "skipped", "failed")
            }
        }

        apply(plugin = "com.diffplug.spotless")
        extensions.configure<SpotlessExtension> {
            java {
                googleJavaFormat()
                removeUnusedImports()
                trimTrailingWhitespace()
                endWithNewline()
            }
        }
    }

    if (project.name in publishableModules) {
        apply(plugin = "maven-publish")
        plugins.withType<JavaPlugin> {
            extensions.configure<PublishingExtension> {
                publications {
                    create<MavenPublication>("mavenJava") {
                        from(components["java"])
                        pom {
                            name.set(project.name)
                            description.set("Core Game Essentials (${project.name}) by Long Dude Games")
                            url.set("https://github.com/kev123361/core-game-essentials")
                            licenses {
                                license {
                                    name.set("Apache License, Version 2.0")
                                    url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
