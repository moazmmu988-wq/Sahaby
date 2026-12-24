package com.moaz.sahaby

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings

/** حالة إعدادات فايربيز للتطبيق كله */
object Fb {
    @Volatile var configured: Boolean = false
    @Volatile var configError: String = ""
}

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        val apiKey = BuildConfig.FB_API_KEY
        val appId = BuildConfig.FB_APP_ID
        val projectId = BuildConfig.FB_PROJECT_ID

        if (apiKey.isBlank() || appId.isBlank() || projectId.isBlank()) {
            Fb.configured = false
            Fb.configError = "التطبيق محتاج إعدادات فايربيز (مفاتيح المشروع) عشان يشتغل."
            return
        }

        try {
            val builder = FirebaseOptions.Builder()
                .setApiKey(apiKey)
                .setApplicationId(appId)
                .setProjectId(projectId)
            if (BuildConfig.FB_SENDER_ID.isNotBlank()) builder.setGcmSenderId(BuildConfig.FB_SENDER_ID)
            if (BuildConfig.FB_STORAGE_BUCKET.isNotBlank()) builder.setStorageBucket(BuildConfig.FB_STORAGE_BUCKET)

            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this, builder.build())
            }
            FirebaseFirestore.getInstance().firestoreSettings =
                FirebaseFirestoreSettings.Builder()
                    .setPersistenceEnabled(true)
                    .build()
            Fb.configured = true
        } catch (e: Exception) {
            Fb.configured = false
            Fb.configError = "فشل تشغيل فايربيز: " + (e.message ?: e.toString())
        }
    }
}
