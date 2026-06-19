plugins {
    java
    id("com.modrinth.minotaur") version "2.8.7"
}

group = "me.hkxzr"
version = "1.0.0"

repositories {
    mavenCentral()
    maven {
        name = "papermc"
        url = uri("https://repo.papermc.io/repository/maven-public/")
    }
}

dependencies {
    // ── IMPORTANT ──────────────────────────────────────────────────────────────
    // Set this to match YOUR server version.
    // 26.1.2 is the latest STABLE Paper as of June 2026.
    // If your server runs 26.2, change this to "26.2.build.+" once Paper marks it
    // stable. Always keep ".build.+" on the end so Gradle grabs the newest build of
    // that exact version (plain "26.1.+" could jump to a breaking version).
    compileOnly("io.papermc.paper:paper-api:26.1.2.build.+")
}

java {
    // Minecraft 26.1+ / Paper require Java 25.
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks.processResources {
    // Lets you write ${version} inside plugin.yml and have Gradle fill it in.
    val props = mapOf("version" to version)
    inputs.properties(props)
    filesMatching("plugin.yml") {
        expand(props)
    }
}

// ── Publishing to Modrinth ───────────────────────────────────────────────────
// Publish a new version with:   ./gradlew modrinth
//
// Your API token is read from the MODRINTH_TOKEN environment variable (or a
// "modrinthToken" property in ~/.gradle/gradle.properties). NEVER hardcode it
// here or commit it. Set it just before publishing, e.g. in PowerShell:
//     $env:MODRINTH_TOKEN = "mrp_xxx"; .\gradlew.bat modrinth
//
// One-time setup: create the project on modrinth.com, then paste its ID/slug
// into projectId below, and set gameVersions to the Minecraft version(s) your
// server runs (must be versions Modrinth recognises).
modrinth {
    token.set(
        providers.environmentVariable("MODRINTH_TOKEN")
            .orElse(providers.gradleProperty("modrinthToken"))
    )
    projectId.set("smprules")              // project slug on Modrinth
    versionNumber.set(version.toString())  // 1.0.0, from the version above
    versionType.set("release")             // release | beta | alpha
    uploadFile.set(tasks.named("jar"))     // the built plugin jar
    gameVersions.addAll("1.21.4")          // <-- set to your server's MC version(s)
    loaders.add("paper")
    detectLoaders.set(false)               // we declare the loader explicitly
    changelog.set("Initial release.")
}
