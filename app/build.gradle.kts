import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.autovex.krtxqp"
    minSdk = 30
    targetSdk = 36
    versionCode = 2
    versionName = "2.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  sourceSets {
    getByName("debug").assets.directories.add("$projectDir/schemas")
    getByName("test").assets.directories.add("$projectDir/schemas")
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

ksp {
  arg("room.schemaLocation", "$projectDir/schemas")
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  // implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.work.runtime.ktx)
  // implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  // implementation(libs.firebase.firestore)
  // implementation(libs.firebase.auth)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  implementation(libs.mlkit.text.recognition)
  implementation(libs.maplibre.android)
  implementation(libs.pdfbox.android)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  "ksp"(libs.androidx.room.compiler)
  testImplementation(libs.androidx.room.testing)
  // "ksp"(libs.moshi.kotlin.codegen)
}

abstract class GenerateRobolectricDepsTask : DefaultTask() {
  @get:InputFiles
  @get:PathSensitive(PathSensitivity.ABSOLUTE)
  abstract val sdkJars: ConfigurableFileCollection

  @get:Input
  abstract val sdkCoordinatesByFileName: MapProperty<String, String>

  @get:OutputFile
  abstract val outputFile: RegularFileProperty

  @TaskAction
  fun generate() {
    val props = Properties()
    val coordByName = sdkCoordinatesByFileName.get()
    val found = mutableSetOf<String>()
    sdkJars.files.forEach { jarFile ->
      require(jarFile.isFile) {
        "Robolectric SDK artifact missing on disk: ${jarFile.absolutePath}"
      }
      val coord = coordByName[jarFile.name]
        ?: error("Unexpected Robolectric SDK file resolved: ${jarFile.name}")
      props.setProperty(coord, jarFile.absolutePath)
      found.add(coord)
    }
    val missing = coordByName.values.filterNot { it in found }
    require(missing.isEmpty()) {
      "Missing resolved Robolectric SDK artifacts: ${missing.joinToString()}"
    }
    val out = outputFile.get().asFile
    out.parentFile.mkdirs()
    out.bufferedWriter(Charsets.UTF_8).use { writer ->
      props.store(writer, "Generated by Gradle for deterministic Robolectric SDK resolution")
    }
  }
}

class RobolectricDepsArgumentProvider(
  @get:InputFile
  @get:PathSensitive(PathSensitivity.ABSOLUTE)
  val depsPropertiesFile: RegularFileProperty
) : CommandLineArgumentProvider {
  override fun asArguments(): Iterable<String> =
    listOf("-Drobolectric-deps.properties=${depsPropertiesFile.get().asFile.absolutePath}")
}

val robolectricSdkLibs = listOf(
  "robolectricSdk30" to libs.robolectric.sdk30,
  "robolectricSdk33" to libs.robolectric.sdk33,
  "robolectricSdk34" to libs.robolectric.sdk34
)

val robolectricSdkConfigs = robolectricSdkLibs.map { (configName, depProvider) ->
  val cfg = configurations.create(configName) {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
  }
  dependencies.add(cfg.name, depProvider)
  cfg
}

val robolectricCoordMap = robolectricSdkLibs.associate { (_, depProvider) ->
  val dep = depProvider.get()
  val coord = "${dep.group}:${dep.name}:${dep.version}"
  "${dep.name}-${dep.version}.jar" to coord
}

val prepareRobolectricDeps = tasks.register<GenerateRobolectricDepsTask>("prepareRobolectricDeps") {
  group = "verification"
  description = "Resolves Robolectric Android SDK artifacts via Gradle and writes robolectric-deps.properties."
  sdkJars.from(robolectricSdkConfigs)
  sdkCoordinatesByFileName.putAll(robolectricCoordMap)
  outputFile.set(layout.buildDirectory.file("generated/robolectric/robolectric-deps.properties"))
}

val skipVisualCaptures = providers.gradleProperty("skipVisualCaptures").orNull == "true"

tasks.withType<Test>().configureEach {
  dependsOn(prepareRobolectricDeps)
  if (skipVisualCaptures) {
    exclude("**/IndustrialVisualCaptureTest*")
  }
  jvmArgumentProviders.add(
    RobolectricDepsArgumentProvider(
      objects.fileProperty().apply {
        set(prepareRobolectricDeps.flatMap { it.outputFile })
      }
    )
  )
}

