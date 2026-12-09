import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.jvm.tasks.Jar

/**
 * Base Gradle convention plugin for KidsMultiplication modules.
 */
plugins {
    id("java-library")
}

java {
    toolchain {
        languageVersion.set(
            JavaLanguageVersion.of(
                rootProject.findProperty("javaVersion").toString().toIntOrNull()
                    ?: throw IllegalStateException("Java version not specified")
            )
        )
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.compilerArgs.add("-parameters")
}

tasks.withType<Jar>().configureEach {
    val moduleSuffix = project.name.removePrefix("kids-multiplication-").replace('-', '.')
    manifest {
        attributes("Automatic-Module-Name" to "xyz.ax1e.multiplication.$moduleSuffix")
    }
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    testImplementation(libs.findLibrary("junit-jupiter").get())
    testRuntimeOnly(libs.findLibrary("junit-platform-launcher").get())
}

tasks.test {
    useJUnitPlatform()
}
