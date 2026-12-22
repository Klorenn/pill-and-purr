plugins { id("com.android.application") }

android {
    namespace = "app.gatito.pastillas"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.gatito.pastillas"
        minSdk = 26
        targetSdk = 36
        versionCode = 8
        versionName = "2.4"
    }
    buildTypes {
        release {
            // Uso personal: se firma con la llave local de esta Mac para poder instalar el APK directo.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
