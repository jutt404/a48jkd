package com.arrtytrails.admin;

import android.app.Application;

import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;

public class ArrtyAdminApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseOptions options = new FirebaseOptions.Builder()
                        .setProjectId(AppConfig.FIREBASE_PROJECT_ID)
                        .setGcmSenderId(AppConfig.FIREBASE_SENDER_ID)
                        .setApplicationId(AppConfig.FIREBASE_APP_ID)
                        .setApiKey(AppConfig.FIREBASE_API_KEY)
                        .build();
                FirebaseApp.initializeApp(this, options);
            }
        } catch (Exception ignored) {
            // If Firebase is already initialized, keep app running.
        }
    }
}
