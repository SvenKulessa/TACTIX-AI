pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
}

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
  }
}

// Android's plugin classpath, UTP and the app/test variants resolve separate graphs.
// Apply the same lower bounds before each project loads its plugins. No new runtime
// dependencies, and no global force that can downgrade a newer upstream request.
gradle.lifecycle.beforeProject {
  val floors = mapOf(
    "org.apache.commons:commons-lang3" to "3.18.0",
    "org.apache.httpcomponents:httpclient" to "4.5.14",
    "org.bitbucket.b_c:jose4j" to "0.9.6",
    "org.jdom:jdom2" to "2.0.6.1",
    "org.bouncycastle:bcprov-jdk18on" to "1.86",
    "org.bouncycastle:bcpkix-jdk18on" to "1.86",
    "org.bouncycastle:bcutil-jdk18on" to "1.86",
    // Keep the AGP classpath at 3.43.0 when Guava stops raising the TensorFlow Lite request.
    "org.checkerframework:checker-qual" to "3.43.0"
  )
  listOf(buildscript.configurations, configurations).forEach { container ->
    container.configureEach {
      resolutionStrategy.eachDependency {
        val current = target.version ?: return@eachDependency
        val module = target.group + ":" + target.name
        val floor = when {
          // Keep the 4.1 modules aligned without changing tcnative or moving to Netty 4.2.
          target.group == "io.netty" && current.startsWith("4.1.") &&
            current.endsWith(".Final") -> "4.1.142.Final"
          module == "com.google.guava:guava" ->
            if (current.endsWith("-android")) "33.7.2-android" else "33.7.2-jre"
          else -> floors[module] ?: return@eachDependency
        }

        // Compare numeric release components, not strings. Leave dynamic selectors,
        // qualifiers and versionless requests to the original Gradle resolution rules.
        val requestedParts = current.removeSuffix(".Final").removeSuffix("-android")
          .removeSuffix("-jre").split('.').map { it.toIntOrNull() ?: return@eachDependency }
        val floorParts = floor.removeSuffix(".Final").substringBefore('-').split('.').map { it.toInt() }
        for (index in 0 until maxOf(requestedParts.size, floorParts.size)) {
          val actual = requestedParts.getOrElse(index) { 0 }
          val minimum = floorParts.getOrElse(index) { 0 }
          if (actual == minimum) continue
          if (actual < minimum) {
            useVersion(floor)
            because("Keep Android build and test dependencies on patched releases")
          }
          break
        }
      }
    }
  }
}

rootProject.name = "TACTIX AI"

include(":app")
