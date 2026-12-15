plugins {
    java
    id("io.papermc.paperweight.userdev") version "2.0.0-beta.19"
}
group = "ru.misbots"
version = "1.1.0"
repositories { mavenCentral(); maven("https://repo.papermc.io/repository/maven-public/") }
dependencies {
    paperweight.paperDevBundle("1.21.11-R0.1-SNAPSHOT")
    compileOnly("net.luckperms:api:5.4")
}
java { toolchain.languageVersion.set(JavaLanguageVersion.of(21)) }
tasks.jar { archiveFileName.set("MisBots-${project.version}.jar") }
tasks.assemble { dependsOn(tasks.jar) }
