plugins {
    kotlin("jvm") version "2.3.0"
    application
    antlr
}

repositories {
    mavenCentral()
}

dependencies {
    implementation(kotlin("stdlib"))
    implementation(project(":solver"))
    implementation("org.antlr:antlr4:4.13.1")
    antlr("org.antlr:antlr4:4.13.1")

    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.8.1")
}

kotlin {
    jvmToolchain(11)
}

tasks.named("compileKotlin") {
    dependsOn(tasks.named("generateGrammarSource"))
}

tasks.named("compileTestKotlin") {
    dependsOn(tasks.named("generateTestGrammarSource"))
}

tasks.test {
    useJUnitPlatform()
}

application {
    mainClass = "org.ucfs.sv.MainKt"
}
