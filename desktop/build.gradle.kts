plugins {
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(project(":core"))
    implementation("com.badlogicgames.gdx:gdx-backend-lwjgl3:${rootProject.extra["gdxVersion"]}")
    implementation("com.badlogicgames.gdx:gdx-platform:${rootProject.extra["gdxVersion"]}:natives-desktop")
}

application {
    mainClass.set("com.duarte.ducktarget.DesktopLauncher")
}

