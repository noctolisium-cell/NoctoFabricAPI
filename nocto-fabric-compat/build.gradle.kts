plugins {
    `java-library`
    `maven-publish`
}

group = rootProject.property("maven_group").toString()
version = rootProject.version

base {
    archivesName.set("NoctoFabricAPI-fabric-compat")
}

val noctoLoaderVersion: String = run {
    val coreProps = rootProject.projectDir.parentFile.resolve("NoctoFabric/gradle.properties")
    if (coreProps.isFile) {
        coreProps.readLines(Charsets.UTF_8)
            .firstOrNull { it.trim().startsWith("core_version=") }
            ?.substringAfter("core_version=")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "0.2.0-alpha"
    } else {
        "0.2.0-alpha"
    }
}

repositories {
    mavenLocal()
    mavenCentral()
}

dependencies {
    implementation("com.noctolisium.noctofabric:nocto-loader:$noctoLoaderVersion")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("org.slf4j:slf4j-api:2.0.16")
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

tasks.named<Jar>("jar") {
    from(rootProject.file("LICENSE")) {
        rename { "${it}_${base.archivesName.get()}" }
    }
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            artifactId = "nocto-fabric-compat"
        }
    }
}
