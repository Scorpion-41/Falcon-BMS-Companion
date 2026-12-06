import org.jetbrains.compose.desktop.application.dsl.TargetFormat

// BMS 2D Modernization Mod: a program that restyles Falcon BMS's 2D interface (menus, campaign/TE screens, the 2D map)
// on the pilot's PC, from the pilot's own install and every add-on theater in it, with Apply / Restore. Released apart
// from BMS Companion. See PLAN.md.
plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

/** The version, from Product.kt (one source). */
val modVersion = Regex("""VERSION = "([^"]+)"""")
    .find(file("src/main/kotlin/com/bmscompanion/bms2d/Product.kt").readText())?.groupValues?.get(1) ?: error("VERSION missing")

kotlin { jvmToolchain(17) }

dependencies {
    // Skia (through Compose for Desktop) draws every new picture; Compose draws the program's window
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
}

compose.desktop {
    application {
        mainClass = "com.bmscompanion.bms2d.AppKt"
        jvmArgs += listOf("-Xmx3g")
        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "BMS 2D Modernization Mod"
            packageVersion = modVersion
            description = "A modern look for Falcon BMS's 2D interface"
            vendor = "BMS 2D Modernization Mod"
            modules("java.desktop", "java.prefs", "jdk.unsupported")
            windows {
                iconFile.set(project.file("installer/app.ico"))
                menuGroup = "BMS 2D Modernization Mod"
                upgradeUuid = "6f1c3a52-9d4e-4b7a-8a61-2d5c0e9b7f13"
                dirChooser = true
                shortcut = true
                menu = true
                // per machine, as BMS Companion: an update replaces the installed copy (see pc/finish-msi.ps1)
                perUserInstall = false
            }
        }
    }
}

// The developer tools (inventory, renders, checks): ./gradlew :bms2d:bms2d --args="<command> …"
tasks.register<JavaExec>("bms2d") {
    group = "bms2d"
    description = "Runs the BMS 2D tools: ./gradlew :bms2d:bms2d --args=\"<command> …\""
    classpath = sourceSets["main"].runtimeClasspath
    mainClass.set("com.bmscompanion.bms2d.MainKt")
    workingDir = rootDir
    jvmArgs((System.getenv("BMS2D_XMX") ?: "-Xmx3g"))
}

// A portable copy beside the installer: the app image zipped
tasks.register<Zip>("portableZip") {
    group = "bms2d"
    dependsOn("createDistributable")
    from(layout.buildDirectory.dir("compose/binaries/main/app"))
    archiveFileName.set("BMS 2D Modernization Mod $modVersion portable.zip")
    destinationDirectory.set(layout.buildDirectory.dir("release"))
}

// The finished installer gets the mod's artwork, the version in every dialog, closes a running copy and replaces an
// installed one (any version) instead of refusing: pc/finish-msi.ps1, shared with BMS Companion, with -App naming ours.
val finishMsi by tasks.registering {
    val script = rootProject.layout.projectDirectory.file("pc/finish-msi.ps1").asFile
    val art = layout.projectDirectory.dir("installer").asFile
    val msiDir = layout.buildDirectory.dir("compose/binaries/main/msi")
    doLast {
        val msi = File(msiDir.get().asFile, "BMS 2D Modernization Mod-$modVersion.msi")
        if (!msi.isFile) { logger.lifecycle("no installer to finish"); return@doLast }
        val run = ProcessBuilder("powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", script.absolutePath,
            "-Msi", msi.absolutePath, "-Banner", File(art, "banner.bmp").absolutePath, "-Dialog", File(art, "dialog.bmp").absolutePath,
            "-App", "BMS 2D Modernization Mod").redirectErrorStream(true).start()
        val output = run.inputStream.bufferedReader().use { it.readText() }.trim()
        check(run.waitFor() == 0) { "the installer could not be finished:\n$output" }
        output.lines().forEach { logger.lifecycle(it) }
    }
}
tasks.matching { it.name == "packageMsi" }.configureEach { finalizedBy(finishMsi) }

// BMS Companion's landmarks (borders, towns, names) for the drawn 2D maps: copied from the app's data at build time
val geoResources = layout.buildDirectory.dir("generated/geo")
val copyGeo = tasks.register<Copy>("copyGeo") {
    from(rootProject.file("app/src/main/assets/data/geo")) { include("*.json") }
    into(geoResources.map { it.dir("geo") })
}
sourceSets["main"].resources.srcDir(geoResources)
tasks.named("processResources") { dependsOn(copyGeo) }
