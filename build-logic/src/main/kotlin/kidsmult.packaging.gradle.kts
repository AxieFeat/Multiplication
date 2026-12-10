import org.gradle.api.GradleException
import org.gradle.api.plugins.JavaApplication
import org.gradle.api.tasks.Exec
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.bundling.Zip
import org.gradle.jvm.toolchain.JavaToolchainService
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Locale

/**
 * Cross-platform native desktop packaging convention plugin using JDK's built-in {@code jlink}
 * (minimal stripped JVM runtime) and {@code jpackage} (.exe / .app / Linux binary + installers).
 *
 * <p>Tasks added to the application module:
 * <ul>
 *   <li>{@code buildMinimalRuntime} — builds a stripped, zip-9 compressed custom JDK runtime</li>
 *   <li>{@code packageAppImage} — creates a self-contained portable native executable bundle</li>
 *   <li>{@code packagePortableZip} — zips the portable native bundle for easy distribution</li>
 *   <li>{@code packageInstaller} — builds an OS-native installer (.exe/.msi, .dmg/.pkg, .deb/.rpm)</li>
 * </ul>
 */
plugins {
    id("java")
    id("application")
}

val osName = System.getProperty("os.name").lowercase(Locale.ROOT)
val rawArch = System.getProperty("os.arch").lowercase(Locale.ROOT)
val osArch = when (rawArch) {
    "x86_64", "amd64" -> "amd64"
    "aarch64", "arm64" -> "arm64"
    else -> rawArch
}
val isWindows = osName.contains("win")
val isMac = osName.contains("mac") || osName.contains("darwin")
val osTag = when {
    isWindows -> "windows"
    isMac -> "macos"
    else -> "linux"
}
val exeSuffix = if (isWindows) ".exe" else ""

val appName = providers.gradleProperty("appName").orElse("KidsMultiplication")
val appVendor = providers.gradleProperty("appVendor").orElse("ax1e")
val appVersion = providers.gradleProperty("appVersion").orElse(
    provider {
        val raw = project.version.toString().substringBefore('-')
        if (raw.matches(Regex("\\d+(\\.\\d+){0,2}"))) raw else "1.0.0"
    }
)
val winConsole = providers.gradleProperty("winConsole").map { it.equals("true", ignoreCase = true) }.orElse(false)
val installerType = providers.gradleProperty("installerType").orElse(
    when {
        isWindows -> "exe"
        isMac -> "dmg"
        else -> "deb"
    }
)

/**
 * Minimal JDK modules required by KidsMultiplication + DeskUI + JavaFX 21 (controls/graphics/base).
 * Excludes java.desktop, java.xml, java.sql, java.management, jdk.compiler, etc. to keep
 * disk footprint (~65 MB uncompressed / ~27 MB zip) and RAM usage (~90-140 MB) minimal.
 */
val minimalJdkModules = listOf(
    "java.base",
    "java.logging",
    "jdk.unsupported"
)

val lightweightJvmArgs = listOf(
    "-Xms24m",
    "-Xmx160m",
    "-XX:+UseSerialGC",
    "-XX:MinHeapFreeRatio=10",
    "-XX:MaxHeapFreeRatio=25",
    "-XX:MaxMetaspaceSize=96m",
    "-XX:ReservedCodeCacheSize=48m",
    "-Dfile.encoding=UTF-8"
)

val packagingRoot = layout.buildDirectory.dir("packaging")
val inputDir = packagingRoot.map { it.dir("input") }
val runtimeDir = packagingRoot.map { it.dir("runtime") }
val distDir = packagingRoot.map { it.dir("dist") }
val installerDir = packagingRoot.map { it.dir("installer") }

val toolchains = extensions.getByType<JavaToolchainService>()
val javaExt = extensions.getByType<JavaPluginExtension>()
val appExt = extensions.getByType<JavaApplication>()

fun jdkTool(toolName: String): File {
    val jdkHome = toolchains.launcherFor(javaExt.toolchain).get().metadata.installationPath.asFile
    val tool = File(jdkHome, "bin/$toolName$exeSuffix")
    if (!tool.isFile) {
        throw GradleException("JDK tool not found: ${tool.absolutePath}")
    }
    return tool
}

val preparePackageInput = tasks.register<Sync>("preparePackageInput") {
    group = "distribution"
    description = "Collects application JAR and runtime dependencies for jpackage."
    dependsOn(tasks.named("jar"))
    from(tasks.named("jar"))
    from(configurations.named("runtimeClasspath"))
    into(inputDir)
}

val buildMinimalRuntime = tasks.register<Exec>("buildMinimalRuntime") {
    group = "distribution"
    description = "Builds a stripped, compressed minimal JVM runtime using jlink."
    inputs.property("modules", minimalJdkModules)
    inputs.property("javaVersion", javaExt.toolchain.languageVersion.map { it.asInt() })
    outputs.dir(runtimeDir)

    doFirst {
        val out = runtimeDir.get().asFile
        if (out.exists()) out.deleteRecursively()
        executable = jdkTool("jlink").absolutePath
        args = listOf(
            "--add-modules", minimalJdkModules.joinToString(","),
            "--strip-debug",
            "--no-header-files",
            "--no-man-pages",
            "--compress=zip-9",
            "--output", out.absolutePath
        )
    }
}

val packageAppImage = tasks.register<Exec>("packageAppImage") {
    group = "distribution"
    description = "Packages a self-contained native executable bundle (.exe / .app / Linux bin) with minimal JVM."
    dependsOn(preparePackageInput, buildMinimalRuntime)
    inputs.dir(inputDir)
    inputs.dir(runtimeDir)
    inputs.property("appName", appName)
    inputs.property("appVersion", appVersion)
    inputs.property("appVendor", appVendor)
    inputs.property("jvmArgs", lightweightJvmArgs)
    inputs.property("winConsole", winConsole)
    outputs.dir(distDir)

    doFirst {
        val dest = distDir.get().asFile
        if (dest.exists()) dest.deleteRecursively()
        dest.mkdirs()

        val mainJarName = tasks.named("jar").get().outputs.files.singleFile.name
        val mainClassName = appExt.mainClass.orNull
            ?: throw GradleException("application.mainClass must be configured before packaging")

        val cmdArgs = mutableListOf(
            "--type", "app-image",
            "--name", appName.get(),
            "--app-version", appVersion.get(),
            "--vendor", appVendor.get(),
            "--input", inputDir.get().asFile.absolutePath,
            "--main-jar", mainJarName,
            "--main-class", mainClassName,
            "--runtime-image", runtimeDir.get().asFile.absolutePath,
            "--dest", dest.absolutePath
        )

        val iconExt = when {
            isWindows -> "ico"
            isMac -> "icns"
            else -> "png"
        }
        val iconFile = project.file("src/main/packaging/icon.$iconExt")
        if (iconFile.isFile) {
            cmdArgs.addAll(listOf("--icon", iconFile.absolutePath))
        }

        if (isWindows && winConsole.get()) {
            cmdArgs.add("--win-console")
        }

        lightweightJvmArgs.forEach { opt ->
            cmdArgs.add("--java-options")
            cmdArgs.add(opt)
        }

        executable = jdkTool("jpackage").absolutePath
        args = cmdArgs
    }
}

val packagePortableZip = tasks.register<Zip>("packagePortableZip") {
    group = "distribution"
    description = "Creates a portable .zip archive containing the native executable and minimal JVM runtime."
    dependsOn(packageAppImage)
    from(distDir)
    destinationDirectory.set(packagingRoot)
    archiveFileName.set(
        appName.zip(appVersion) { name, ver -> "$name-$ver-$osTag-$osArch-portable.zip" }
    )
}

val packageInstaller = tasks.register<Exec>("packageInstaller") {
    group = "distribution"
    description = "Builds an OS-native installer (.exe/.msi on Windows, .dmg/.pkg on macOS, .deb/.rpm on Linux)."
    dependsOn(packageAppImage)
    inputs.dir(distDir)
    inputs.property("installerType", installerType)
    inputs.property("appName", appName)
    inputs.property("appVersion", appVersion)
    inputs.property("appVendor", appVendor)
    outputs.dir(installerDir)

    doFirst {
        val dest = installerDir.get().asFile
        if (dest.exists()) dest.deleteRecursively()
        dest.mkdirs()

        val imagePath = File(distDir.get().asFile, appName.get() + if (isMac) ".app" else "")
        val cmdArgs = mutableListOf(
            "--type", installerType.get(),
            "--name", appName.get(),
            "--app-version", appVersion.get(),
            "--vendor", appVendor.get(),
            "--app-image", imagePath.absolutePath,
            "--dest", dest.absolutePath
        )

        val iconExt = when {
            isWindows -> "ico"
            isMac -> "icns"
            else -> "png"
        }
        val iconFile = project.file("src/main/packaging/icon.$iconExt")
        if (iconFile.isFile) {
            cmdArgs.addAll(listOf("--icon", iconFile.absolutePath))
        }

        if (isWindows) {
            cmdArgs.addAll(listOf("--win-dir-chooser", "--win-menu", "--win-shortcut", "--win-per-user-install"))
        } else if (isMac) {
            cmdArgs.addAll(listOf("--mac-package-name", appName.get()))
        } else {
            cmdArgs.addAll(listOf("--linux-shortcut", "--linux-menu-group", "Education"))
        }

        executable = jdkTool("jpackage").absolutePath
        args = cmdArgs
    }

    doLast {
        val dest = installerDir.get().asFile
        val ext = installerType.get()
        val produced = dest.listFiles()?.firstOrNull { it.isFile && it.extension.equals(ext, ignoreCase = true) }
        if (produced != null) {
            val targetName = "${appName.get()}-${appVersion.get()}-$osTag-$osArch-installer.$ext"
            val target = File(dest, targetName)
            if (produced != target) {
                produced.renameTo(target)
            }
        }
    }
}

val packageSingleFile = tasks.register("packageSingleFile") {
    group = "distribution"
    description = "Packages the app + minimal JVM into a single standalone executable file (.exe on Windows, self-extracting binary on Linux/macOS)."
    dependsOn(packagePortableZip)

    val zipFileProvider = packagePortableZip.flatMap { it.archiveFile }
    val outFileProvider = packagingRoot.flatMap { root ->
        appName.zip(appVersion) { name, ver ->
            val ext = when {
                isWindows -> ".exe"
                isMac -> ".command"
                else -> ".run"
            }
            root.file("$name-$ver-$osTag-$osArch-portable$ext")
        }
    }

    inputs.file(zipFileProvider)
    inputs.property("appName", appName)
    inputs.property("appVersion", appVersion)
    outputs.file(outFileProvider)

    doLast {
        val zipFile = zipFileProvider.get().asFile
        val outFile = outFileProvider.get().asFile
        val name = appName.get()
        val digest = MessageDigest.getInstance("SHA-256")
        zipFile.inputStream().use { input ->
            val buf = ByteArray(65536)
            var n: Int
            while (input.read(buf).also { n = it } != -1) {
                digest.update(buf, 0, n)
            }
        }
        val hash = digest.digest().take(6).joinToString("") { "%02x".format(it) }

        if (isWindows) {
            val frameworkDir = File("C:/Windows/Microsoft.NET/Framework64/v4.0.30319")
            val csc = File(frameworkDir, "csc.exe")
            if (!csc.isFile) {
                throw GradleException("Windows C# compiler not found at ${csc.absolutePath}")
            }
            val workDir = File(packagingRoot.get().asFile, "single-file").apply { mkdirs() }
            val csFile = File(workDir, "SingleFileLauncher.cs")
            val escapedName = name.replace("\\", "\\\\").replace("\"", "\\\"")
            csFile.writeText(
                """
                using System;
                using System.Diagnostics;
                using System.IO;
                using System.IO.Compression;
                using System.Reflection;
                using System.Threading;
                using System.Windows.Forms;

                internal static class SingleFileLauncher {
                    private const string AppName = "$escapedName";
                    private const string BundleHash = "$hash";

                    [STAThread]
                    private static void Main(string[] args) {
                        try {
                            string cacheRoot = Path.Combine(
                                Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
                                AppName);
                            string bundleDir = Path.Combine(cacheRoot, "bundle-" + BundleHash);
                            string targetExe = Path.Combine(bundleDir, AppName, AppName + ".exe");

                            if (!File.Exists(targetExe)) {
                                Directory.CreateDirectory(cacheRoot);
                                using (var mutex = new Mutex(false, "Local\\" + AppName + "_Extract_" + BundleHash)) {
                                    bool acquired = false;
                                    try {
                                        acquired = mutex.WaitOne(TimeSpan.FromSeconds(60));
                                    } catch (AbandonedMutexException) {
                                        acquired = true;
                                    }
                                    try {
                                        if (!File.Exists(targetExe)) {
                                            string tmpDir = Path.Combine(cacheRoot, "tmp-" + BundleHash + "-" + Process.GetCurrentProcess().Id);
                                            if (Directory.Exists(tmpDir)) Directory.Delete(tmpDir, true);
                                            Directory.CreateDirectory(tmpDir);
                                            using (Stream res = Assembly.GetExecutingAssembly().GetManifestResourceStream("bundle.zip")) {
                                                if (res == null) throw new InvalidOperationException("Embedded bundle.zip not found.");
                                                using (var archive = new ZipArchive(res, ZipArchiveMode.Read)) {
                                                    archive.ExtractToDirectory(tmpDir);
                                                }
                                            }
                                            if (Directory.Exists(bundleDir)) {
                                                Directory.Delete(tmpDir, true);
                                            } else {
                                                Directory.Move(tmpDir, bundleDir);
                                            }
                                            CleanOldBundles(cacheRoot, "bundle-" + BundleHash);
                                        }
                                    } finally {
                                        if (acquired) mutex.ReleaseMutex();
                                    }
                                }
                            }

                            var psi = new ProcessStartInfo(targetExe);
                            psi.UseShellExecute = false;
                            psi.WorkingDirectory = Path.GetDirectoryName(targetExe);
                            if (args.Length > 0) {
                                var quoted = new string[args.Length];
                                for (int i = 0; i < args.Length; i++) {
                                    quoted[i] = "\"" + args[i].Replace("\"", "\\\"") + "\"";
                                }
                                psi.Arguments = string.Join(" ", quoted);
                            }
                            Process.Start(psi);
                        } catch (Exception ex) {
                            MessageBox.Show(
                                "Failed to launch " + AppName + ":\n" + ex.Message,
                                AppName,
                                MessageBoxButtons.OK,
                                MessageBoxIcon.Error);
                        }
                    }

                    private static void CleanOldBundles(string cacheRoot, string keepName) {
                        try {
                            foreach (string dir in Directory.GetDirectories(cacheRoot, "bundle-*")) {
                                if (!string.Equals(Path.GetFileName(dir), keepName, StringComparison.OrdinalIgnoreCase)) {
                                    try { Directory.Delete(dir, true); } catch { }
                                }
                            }
                        } catch { }
                    }
                }
                """.trimIndent(),
                Charsets.UTF_8
            )

            val cscArgs = mutableListOf(
                csc.absolutePath,
                "/nologo",
                "/optimize+",
                "/target:winexe",
                "/platform:x64",
                "/r:${File(frameworkDir, "System.IO.Compression.dll").absolutePath}",
                "/r:${File(frameworkDir, "System.IO.Compression.FileSystem.dll").absolutePath}",
                "/r:${File(frameworkDir, "System.Windows.Forms.dll").absolutePath}",
                "/resource:${zipFile.absolutePath},bundle.zip",
                "/out:${outFile.absolutePath}"
            )
            val iconFile = project.file("src/main/packaging/icon.ico")
            if (iconFile.isFile) {
                cscArgs.add("/win32icon:${iconFile.absolutePath}")
            }
            cscArgs.add(csFile.absolutePath)

            val proc = ProcessBuilder(cscArgs).redirectErrorStream(true).start()
            val output = proc.inputStream.bufferedReader().readText()
            val exitCode = proc.waitFor()
            if (exitCode != 0) {
                throw GradleException("Single-file .exe compilation failed (exit $exitCode):\n$output")
            }
        } else {
            val binaryRelPath = if (isMac) {
                "$name.app/Contents/MacOS/$name"
            } else {
                "$name/bin/$name"
            }
            val stub = """
                #!/usr/bin/env sh
                set -e
                CACHE_ROOT="${'$'}{XDG_CACHE_HOME:-${'$'}HOME/.cache}/$name"
                BUNDLE_DIR="${'$'}CACHE_ROOT/bundle-$hash"
                TARGET="${'$'}BUNDLE_DIR/$binaryRelPath"
                if [ ! -x "${'$'}TARGET" ]; then
                    mkdir -p "${'$'}CACHE_ROOT"
                    TMP_DIR="${'$'}CACHE_ROOT/tmp-$hash-${'$'}${'$'}"
                    rm -rf "${'$'}TMP_DIR"
                    mkdir -p "${'$'}TMP_DIR"
                    unzip -qo "${'$'}0" -d "${'$'}TMP_DIR" || true
                    mv "${'$'}TMP_DIR" "${'$'}BUNDLE_DIR" 2>/dev/null || rm -rf "${'$'}TMP_DIR"
                    chmod +x "${'$'}TARGET"
                fi
                exec "${'$'}TARGET" "${'$'}@"
                exit 0
                
            """.trimIndent()
            FileOutputStream(outFile).use { fos ->
                fos.write(stub.toByteArray(Charsets.UTF_8))
                zipFile.inputStream().use { it.copyTo(fos) }
            }
            outFile.setExecutable(true, false)
        }
    }
}
