plugins {
    id("com.android.application")
}

android {
    sourceSets.getByName("main").java.srcDir(
        "../../app/src/main/java/com/edxelite/aivoicemotionstudio/model"
    )

    namespace = "com.edxelite.aivoicemotionstudio.onnxsmoke"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.edxelite.aivoicemotionstudio.onnxsmoke"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }
}

dependencies {
    // Isolated research APK only; not part of the production app.
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.32.0")
}
