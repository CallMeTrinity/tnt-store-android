plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Version et clé viennent de la CI (.github/workflows/release.yml). En local,
// ces variables sont absentes : le build ne prétend pas être une version publiée.
val releaseVersionCode = System.getenv("TNT_VERSION_CODE")?.toInt() ?: 1
val releaseVersionName = System.getenv("TNT_VERSION_NAME") ?: "0.0.0"
val releaseStoreFile: String? = System.getenv("TNT_STORE_FILE")

// Surchargeables pour tester contre un serveur local :
// ./gradlew installDebug -PtntCatalogUrl=http://127.0.0.1:8000/apps.json (voir README)
val catalogUrl = providers.gradleProperty("tntCatalogUrl")
    .getOrElse("https://store.antoninpamart.fr/apps.json")
val githubApi = providers.gradleProperty("tntGithubApi")
    .getOrElse("https://api.github.com")
val apiUrl = providers.gradleProperty("tntApiUrl")
    .getOrElse("https://api.store.antoninpamart.fr")

android {
    namespace = "fr.antoninpamart.tntstore"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "fr.antoninpamart.tntstore"
        minSdk = 31
        targetSdk = 37
        versionCode = releaseVersionCode
        versionName = releaseVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "CATALOG_URL", "\"$catalogUrl\"")
        buildConfigField("String", "GITHUB_API", "\"$githubApi\"")
        buildConfigField("String", "API_URL", "\"$apiUrl\"")
    }

    signingConfigs {
        if (releaseStoreFile != null) {
            create("release") {
                storeFile = file(releaseStoreFile)
                storePassword = System.getenv("TNT_STORE_PASSWORD")
                keyAlias = "tntstore"
                // Un keystore PKCS12 n'a qu'un seul mot de passe, clé comprise.
                keyPassword = System.getenv("TNT_STORE_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // Une app Android distincte : la version de développement et la
            // version publiée cohabitent sur le même téléphone.
            applicationIdSuffix = ".debug"
        }
        release {
            // Tout le code, sans packageScope : optimiser une partie seulement
            // faisait planter l'app au démarrage (IllegalAccessError).
            optimization {
                enable = true
            }
            // Sans la clé de release, on signe en debug pour pouvoir tester
            // localement. La CI refuse de publier un tel APK.
            signingConfig = signingConfigs.findByName("release")
                ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.work.runtime)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    testImplementation(libs.junit)
    testImplementation(libs.okhttp.mockwebserver)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
