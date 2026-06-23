plugins {
    id("com.android.application")
}

val natives by configurations.creating

android {
    namespace = "com.duarte.ducktarget"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.duarte.ducktarget"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets {
        getByName("main") {
            jniLibs.srcDirs("libs")
        }
    }
}

dependencies {
    implementation(project(":core"))
    implementation("com.badlogicgames.gdx:gdx-backend-android:${rootProject.extra["gdxVersion"]}")
    add("natives", "com.badlogicgames.gdx:gdx-platform:${rootProject.extra["gdxVersion"]}:natives-armeabi-v7a")
    add("natives", "com.badlogicgames.gdx:gdx-platform:${rootProject.extra["gdxVersion"]}:natives-arm64-v8a")
    add("natives", "com.badlogicgames.gdx:gdx-platform:${rootProject.extra["gdxVersion"]}:natives-x86")
    add("natives", "com.badlogicgames.gdx:gdx-platform:${rootProject.extra["gdxVersion"]}:natives-x86_64")
}

val copyAndroidNatives by tasks.registering {
    dependsOn(natives)

    doFirst {
        val targets = mapOf(
            "natives-armeabi-v7a.jar" to file("libs/armeabi-v7a"),
            "natives-arm64-v8a.jar" to file("libs/arm64-v8a"),
            "natives-x86.jar" to file("libs/x86"),
            "natives-x86_64.jar" to file("libs/x86_64")
        )

        targets.values.forEach { it.mkdirs() }

        natives.files.forEach { jar ->
            val outputDir = targets.entries
                .firstOrNull { jar.name.endsWith(it.key) }
                ?.value

            if (outputDir != null) {
                copy {
                    from(zipTree(jar))
                    into(outputDir)
                    include("*.so")
                }
            }
        }
    }
}

tasks.matching { task ->
    task.name.contains("merge") && task.name.contains("JniLibFolders")
}.configureEach {
    dependsOn(copyAndroidNatives)
}
