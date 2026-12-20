plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "com.ijfootball.manager"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.ijfootball.manager"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
        buildConfigField("String", "API_BASE_URL", "\"https://ij-football-manager-api.onrender.com\"")
    }
    buildFeatures { buildConfig = true }
}
