plugins { id("com.android.library"); id("org.jetbrains.kotlin.android") }
android { namespace = "com.pixelforge.engine.export"; compileSdk = 35
 defaultConfig { minSdk = 29 }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget = "17" } }
dependencies {
 implementation("androidx.core:core-ktx:1.15.0")
 implementation("androidx.work:work-runtime-ktx:2.10.0")
 implementation("androidx.exifinterface:exifinterface:1.3.7")
}
