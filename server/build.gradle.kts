plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
}
kotlin {
    jvm {
        mainRun { mainClass.set("com.impostor.server.MainKt") }
    }
    sourceSets {
        jvmMain.dependencies {
            implementation(project(":shared:domain"))
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
        }
        jvmTest.dependencies { implementation(kotlin("test")) }
    }
}

tasks.named<ProcessResources>("jvmProcessResources") {
    from(rootProject.file("shared/data/src/commonMain/resources/seed")) {
        include("prompts-*.json")
    }
}

tasks.register<Sync>("bundleServer") {
    dependsOn("jvmJar")
    from(tasks.named("jvmJar"))
    from(configurations.named("jvmRuntimeClasspath"))
    into(layout.buildDirectory.dir("service"))
}
