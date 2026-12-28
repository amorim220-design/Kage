// Roda o motor e o desenho do app no computador, sem Android: repete uma lista de comandos e grava fotos ou vídeo.
// Uso: gradle installDist && build/install/simulador/bin/simulador --fita=0.3:ATAQUE,0.6:PESADO --video=saida/a.mp4
plugins {
  kotlin("jvm") version "2.2.21"
  kotlin("plugin.compose") version "2.2.21"
  application
}
repositories { mavenCentral() }
kotlin { jvmToolchain(21) }
sourceSets.main {
  val app = "../app/src/main/java/com/example"
  kotlin.srcDir("$app/game/model")
  kotlin.srcDir("$app/game/engine")
  kotlin.srcDir("$app/game/render")
  kotlin.srcDir("$app/game/assets")
  kotlin.srcDir("$app/ui/theme")
  kotlin.exclude("**/Theme.kt", "**/Type.kt", "**/MeshCanvas.kt")
}
dependencies {
  implementation("org.jetbrains.compose.ui:ui-desktop:1.5.12")
  implementation("org.jetbrains.compose.foundation:foundation-desktop:1.5.12")
  runtimeOnly("org.jetbrains.skiko:skiko-awt-runtime-linux-x64:0.7.85.4")
}
application {
  mainClass = "simulador.MainKt"
  applicationDefaultJvmArgs = listOf("-Djava.awt.headless=true")
}
