import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication

plugins {
    `java-library`
    alias(libs.plugins.fabric.loom)
    `maven-publish`
}

val rawApiVersion = property("api_version").toString().trim()
val isBuildTask = gradle.startParameter.taskNames.any { name ->
    val shortName = if (name.contains(':')) name.substringAfterLast(':') else name
    shortName in setOf("build", "jar", "assemble")
}

var currentApiVersion = rawApiVersion
if (isBuildTask && !project.hasProperty("noBump")) {
    val match = Regex("""^(\d+)\.(\d+)\.(\d+)(.*)$""").matchEntire(currentApiVersion)
    if (match != null) {
        var major = match.groupValues[1].toInt()
        var minor = match.groupValues[2].toInt()
        var patch = match.groupValues[3].toInt()
        val suffix = match.groupValues[4]

        when (project.findProperty("bump")?.toString()?.lowercase() ?: "patch") {
            "major" -> {
                major++
                minor = 0
                patch = 0
            }
            "minor" -> {
                minor++
                patch = 0
            }
            else -> {
                patch++
                if (patch >= 10) {
                    patch = 0
                    minor++
                    if (minor >= 10) {
                        minor = 0
                        major++
                    }
                }
            }
        }

        val nextVersion = "$major.$minor.$patch$suffix"
        val propsFile = file("gradle.properties")
        val propsText = propsFile.readText(Charsets.UTF_8)
        val updatedText = propsText.replaceFirst(Regex("(?m)^api_version=.*$"), "api_version=$nextVersion")
        if (updatedText != propsText) {
            propsFile.writeText(updatedText, Charsets.UTF_8)
        }
        currentApiVersion = nextVersion
        logger.lifecycle("Auto-bumped api_version -> $currentApiVersion")
    }
}

val noctoMavenDirPath = providers.gradleProperty("noctoMavenDir")
    .orElse(providers.environmentVariable("NOCTO_MAVEN_DIR"))
    .orElse(rootProject.file("../NoctoMaven").absolutePath)

group = property("maven_group").toString()
version = currentApiVersion

base {
    archivesName.set(property("archives_base_name").toString())
}

repositories {
    mavenLocal()
    maven {
        name = "NoctoFabric"
        url = uri("https://noctolisium-cell.github.io/maven/")
    }
    mavenCentral()
    maven {
        name = "Fabric"
        url = uri("https://maven.fabricmc.net/")
    }
}

dependencies {
    minecraft(libs.minecraft)
    implementation(libs.fabric.loader)
    api("com.noctolisium.noctofabric:nocto-api:0.3.8-beta")
    include("com.noctolisium.noctofabric:nocto-api:0.3.8-beta")
}

java {
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
    withSourcesJar()
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(25)
}

tasks.named<ProcessResources>("processResources") {
    val apiVer = project.version.toString()
    val mcVer = libs.versions.minecraft.get()
    val loaderVer = libs.versions.fabric.loader.get()

    inputs.property("version", apiVer)
    inputs.property("minecraft_version", mcVer)
    inputs.property("loader_version", loaderVer)

    filesMatching(listOf("fabric.mod.json", "NoctoFabricMod.json")) {
        expand(
            "version" to apiVer,
            "minecraft_version" to mcVer,
            "loader_version" to loaderVer
        )
    }
}

val cleanOldJars = tasks.register("cleanOldJars") {
    group = "cleanup"
    description = "Оставляет только 3 последние версии JAR в build/libs всех модулей NoctoFabricAPI"
    doLast {
        allprojects.forEach { proj ->
            val libsDir = proj.layout.buildDirectory.dir("libs").get().asFile
            if (!libsDir.isDirectory) return@forEach
            val jars = libsDir.listFiles { f -> f.isFile && f.name.endsWith(".jar", ignoreCase = true) }
                ?: return@forEach
            jars.groupBy { f ->
                val n = f.name.lowercase()
                when {
                    n.endsWith("-sources.jar") -> "-sources.jar"
                    n.endsWith("-javadoc.jar") -> "-javadoc.jar"
                    else -> ".jar"
                }
            }.values.forEach { group ->
                group.sortedWith(
                    compareByDescending<File> { it.lastModified() }
                        .thenByDescending { it.name }
                ).drop(3).forEach { oldJar ->
                    if (oldJar.delete()) {
                        logger.lifecycle("[Cleanup] Removed old JAR: ${proj.name}/build/libs/${oldJar.name}")
                    }
                }
            }
        }
    }
}

allprojects {
    tasks.matching { it.name == "build" || it.name == "jar" }.configureEach {
        finalizedBy(cleanOldJars)
    }
}

tasks.named<Jar>("jar") {
    from(file("LICENSE")) {
        rename { "${it}_${base.archivesName.get()}" }
    }
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "noctofabric-api"
        }
    }
}

allprojects {
    plugins.withId("maven-publish") {
        extensions.configure<PublishingExtension> {
            repositories {
                maven {
                    name = "noctoPages"
                    url = uri(rootProject.file(noctoMavenDirPath.get()))
                }
            }
            publications.withType<MavenPublication>().configureEach {
                pom {
                    name.set(project.name)
                    description.set("NoctoFabricAPI standalone zero-Fabric-API runtime library (${project.name})")
                    url.set("https://github.com/noctolisium-cell/NoctoFabricAPI")
                    licenses {
                        license {
                            name.set("MIT License")
                        }
                    }
                    developers {
                        developer {
                            id.set("noctolisium")
                            name.set("Noctolisium Team")
                            email.set("noctolisium@gmail.com")
                        }
                    }
                }
            }
        }
    }
}
