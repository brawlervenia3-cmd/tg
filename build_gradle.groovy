// build.gradle
plugins {
    id 'fabric-loom' version '1.9-SNAPSHOT'
}

version = '1.0.0'
group   = 'com.mctelegrambot'

base { archivesName = 'mc-telegram-bot' }

dependencies {
    minecraft   "com.mojang:minecraft:1.21.4"
    mappings    "net.fabricmc:yarn:1.21.4+build.1:v2"
    modImplementation "net.fabricmc:fabric-loader:0.16.9"
    modImplementation "net.fabricmc.fabric-api:fabric-api:0.119.2+1.21.4"
}

processResources {
    inputs.property "version", version
    filesMatching("fabric.mod.json") { expand "version": version }
}

tasks.withType(JavaCompile).configureEach { it.options.release = 21 }

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

// ──────────────────────────────────────────────
// gradle.properties
// ──────────────────────────────────────────────
// org.gradle.jvmargs=-Xmx1G
// minecraft_version=1.21.4
// loader_version=0.16.9
