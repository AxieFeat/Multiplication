plugins {
    application
    id("kidsmult.base")
    id("kidsmult.javafx")
    id("kidsmult.packaging")
}

dependencies {
    implementation(projects.kidsMultiplicationCore)
    implementation(libs.deskui.all)
}

application {
    mainClass.set("xyz.ax1e.multiplication.app.Launcher")
}

tasks.test {
    systemProperty("screenshotsDir", System.getProperty("screenshotsDir", ""))
}
