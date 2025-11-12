plugins {
    id("java")
}

group = "com.slime"
version = "1.0.0"

repositories {
    mavenCentral()
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.withType<JavaCompile> {
    options.compilerArgs.add("-Xlint:all")
    options.compilerArgs.add("-Xlint:-processing")
}

dependencies {
    // Burp Suite Montoya API
    compileOnly("net.portswigger.burp.extensions:montoya-api:2023.12.1")

    // Apache Commons for CSV escaping
    implementation("org.apache.commons:commons-text:1.14.0")
}

tasks.jar {
    manifest {
        attributes(
            "Implementation-Title" to "LoggerMinusMinus",
            "Implementation-Version" to version
        )
    }

    // Create fat JAR with dependencies
    from(configurations.runtimeClasspath.get().map { if (it.isDirectory) it else zipTree(it) })
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}
