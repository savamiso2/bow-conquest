plugins {
    java
}

group = "io.github.savamiso2"
version = "0.10.15"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/") { name = "papermc" }
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.3.build.+")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

// リソースパック（tools/build_pack.py で生成）を zip にして jar に同梱する
val packZip by tasks.registering(Zip::class) {
    from("resourcepack")
    archiveFileName.set("pack.zip")
    destinationDirectory.set(layout.buildDirectory.dir("pack"))
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

tasks {
    jar { archiveBaseName.set("BowHeist") }
    compileJava {
        options.encoding = "UTF-8"
        options.release.set(25)
        options.compilerArgs.add("-Xlint:deprecation")
    }
    processResources {
        filteringCharset = "UTF-8"
        inputs.property("version", project.version)
        filesMatching("plugin.yml") {
            expand("version" to project.version)
        }
        from(packZip)
    }
}
