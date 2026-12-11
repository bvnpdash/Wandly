plugins { id("com.android.application"); id("org.jetbrains.kotlin.android"); id("org.jetbrains.kotlin.plugin.compose") }
android {
  namespace = "com.zlitch.wandly"; compileSdk = 34
  defaultConfig { applicationId = "com.zlitch.wandly"; minSdk = 29; targetSdk = 34; versionCode = 6; versionName = "0.6" }
  compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
  kotlinOptions { jvmTarget = "17" }
  buildFeatures { compose = true }
}
dependencies {
  implementation("com.google.zxing:core:3.5.3")
  implementation("androidx.webkit:webkit:1.11.0")
  implementation(platform("androidx.compose:compose-bom:2024.09.02"))
  implementation("androidx.compose.foundation:foundation")
  implementation("androidx.activity:activity-compose:1.9.2")
}
