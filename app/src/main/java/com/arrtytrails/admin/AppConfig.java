package com.arrtytrails.admin;

public final class AppConfig {
    private AppConfig() {}

    public static final String APP_NAME = "Arrty Trails Admin";
    public static final String ORGANIZATION = "Arrty Trails";
    public static final String APP_CREATOR = "Wzdev";
    public static final String VERSION_NAME = "1.0.1";

    // Change only these URLs if your real admin path is different.
    public static final String ADMIN_HOME_URL = "https://arrtytrails.site/ad-wz-login.php";
    public static final String ORDERS_HISTORY_URL = "https://arrtytrails.site/ad-wz-login.php#orders";

    // Upload BACKEND_UPLOAD_TO_WEBSITE/admin_push to your site, then keep this URL.
    public static final String PUSH_REGISTER_URL = "https://arrtytrails.site/admin_push/register_device.php";

    // Must match PUSH_SECRET in BACKEND_UPLOAD_TO_WEBSITE/admin_push/config.php.
    // This is only a device-registration secret, not your admin password.
    public static final String PUSH_DEVICE_SECRET = "ArrtyTrailPush_1615_2026_Secure_Key_Change";

    // Firebase public mobile config. These are not database/admin secrets.
    public static final String FIREBASE_PROJECT_ID = "wahidzamman-5a83f";
    public static final String FIREBASE_SENDER_ID = "114083555557";
    public static final String FIREBASE_APP_ID = "1:114083555557:android:a02289d4c44a10eeed4c0c";
    public static final String FIREBASE_API_KEY = "AIzaSyCn65MA-5EVHQpw3i4YQCeS5H5F7dvyVMs";

    public static final String[] ALLOWED_HOSTS = new String[] {
        "arrtytrails.site",
        "www.arrtytrails.site"
    };
}
