plugins { id("com.android.application") }

android {
    namespace = "app.gatito.pastillas"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.gatito.pastillas"
        minSdk = 26
        targetSdk = 36
        versionCode = 11
        versionName = "3.0"
    }
    // Google Play: herramientas/play.sh pasa la llave y la contraseña por el entorno; nunca se guardan en el repositorio.
    val playKey = System.getenv("PILL_KEYSTORE")
    // personal: APK directo, todo abierto y sin internet. play: Google Play, con la compra única.
    flavorDimensions += "tienda"
    productFlavors { create("personal") { dimension = "tienda"; isDefault = true }; create("play") { dimension = "tienda" } }
    androidResources { localeFilters += listOf("es", "en", "pt") }
    if (playKey != null) signingConfigs.create("play") {
        storeFile = file(playKey); storePassword = System.getenv("PILL_PASSWORD"); keyAlias = "pill-and-purr"; keyPassword = storePassword
    }
    buildTypes {
        release {
            // Sin esa llave, se firma con la local de esta Mac para poder instalar el APK directo.
            signingConfig = signingConfigs.getByName(if (playKey != null) "play" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    "playImplementation"("com.android.billingclient:billing:9.2.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
