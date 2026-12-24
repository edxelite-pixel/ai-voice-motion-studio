plugins {
    id("com.android.application")
}

android {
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

    // Research builds use a persistent CI keystore when configured.
    // Local developer builds continue to use the standard Android debug key.
    val researchKeystorePath = System.getenv("RESEARCH_APK_KEYSTORE_PATH")
    val researchKeystorePassword = System.getenv("RESEARCH_APK_KEYSTORE_PASSWORD")
    val researchKeyAlias = System.getenv("RESEARCH_APK_KEY_ALIAS")
    val researchKeyPassword = System.getenv("RESEARCH_APK_KEY_PASSWORD")

    if (!researchKeystorePath.isNullOrBlank() &&
        !researchKeystorePassword.isNullOrBlank() &&
        !researchKeyAlias.isNullOrBlank() &&
        !researchKeyPassword.isNullOrBlank()
    ) {
        signingConfigs {
            create("researchStable") {
                storeFile = file(researchKeystorePath)
                storePassword = researchKeystorePassword
                keyAlias = researchKeyAlias
                keyPassword = researchKeyPassword
            }
        }
        buildTypes {
            getByName("debug") {
                signingConfig = signingConfigs.getByName("researchStable")
            }
        }
    }
}

dependencies {
    // Isolated research APK only; not part of the production app.
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.32.0")
}
