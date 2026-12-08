plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.petregistry.android"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.petregistry.android"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // The address of the REST API as the EMULATOR sees it (10.0.2.2 = the PC that runs the emulator).
        // It can be changed on the login screen ("Serveris"), for example for a real phone.
        buildConfigField("String", "DEFAULT_API_URL", "\"http://10.0.2.2:8080/\"")
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")

    // Network: Retrofit builds the HTTP calls from an interface, OkHttp sends them, Gson reads/writes JSON
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // Pictures that need the Authorization header (photos of a visit)
    implementation("com.github.bumptech.glide:glide:4.16.0")

    // The location of the device (distance search)
    implementation("com.google.android.gms:play-services-location:21.3.0")

    // Unit tests (run on the PC, no emulator)
    testImplementation(libs.junit)
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")

    // Tests on the emulator
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:rules:1.7.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.test.espresso:espresso-contrib:3.7.0")
    androidTestImplementation("androidx.test.espresso:espresso-intents:3.7.0")
    androidTestImplementation("androidx.test.uiautomator:uiautomator:2.3.0")
}
