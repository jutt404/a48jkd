# Arrty Trails Admin Notifier App v0.02 - Notification Tap + Pull Refresh Fixed

## v0.02 notification tap + pull refresh fix

- Notification tap now opens the app and routes to the admin Orders tab.
- Added support for Firebase `click_action` values `OPEN_ORDERS` and `com.arrtytrails.admin.OPEN_ORDERS`.
- Added support for payload keys `target_url`, `url`, `link`, `deep_link`, `page`, `screen`, `tab`, `type`, and `order_id`.
- Added pull/scroll-down refresh for the WebView.
- Kept cookie flushing so the 7-day saved-login cookie remains persisted.

Upload the website patch too, because the admin panel must understand `#orders` to switch to the Orders tab after notification tap.


This build-fixed package keeps your Firebase Android app package `com.arrtytrails.admin` and adds safer Android build settings for Codemagic.

Important: if your website `admin_push/config.php` uses a different PUSH_SECRET, change the same value in:

`app/src/main/java/com/arrtytrails/admin/AppConfig.java`

Then rebuild.

# Arrty Trails Admin Notifier App v0.01

Professional admin Android app for Arrty Trails with push notifications for new orders.

## What this app does

- Opens admin panel inside a secure WebView.
- Registers this phone for admin push notifications.
- Shows mobile notification when a new order is received, even if the app is closed.
- Notification tap opens the admin Orders History URL.
- Blocks unsafe cleartext traffic.
- Uses only required permissions: INTERNET, ACCESS_NETWORK_STATE, POST_NOTIFICATIONS.

## Important URLs to customize

Edit:

`app/src/main/java/com/arrtytrails/admin/AppConfig.java`

Set these if your admin path is different:

```java
ADMIN_HOME_URL = "https://arrtytrails.site/ad-wz-login.php";
ORDERS_HISTORY_URL = "https://arrtytrails.site/ad-wz-login.php#orders";
PUSH_REGISTER_URL = "https://arrtytrails.site/admin_push/register_device.php";
PUSH_DEVICE_SECRET = "ArrtyTrailPush_1615_2026_Secure_Key_Change";
```

## Firebase setup required for real push notifications

Closed-app notifications require Firebase Cloud Messaging.

1. Go to Firebase Console.
2. Create/open project.
3. Add Android app package:

`com.arrtytrails.admin`

4. Download `google-services.json`.
5. Replace this file:

`app/google-services.json`

6. Go to Firebase Project Settings > Service Accounts.
7. Generate new private key.
8. Upload it on website as:

`admin_push/firebase-service-account.json`

9. Edit website file:

`admin_push/config.php`

Set:

```php
const PUSH_SECRET = 'same secret used in AppConfig.java';
const FCM_PROJECT_ID = 'your Firebase project id';
```

## Backend upload

Upload this folder to your website root:

`BACKEND_UPLOAD_TO_WEBSITE/admin_push/`

It should become:

`https://arrtytrails.site/admin_push/register_device.php`

Then open:

`https://arrtytrails.site/admin_push/setup_check.php`

## Trigger notification when new order is created

After your website saves a new order, add:

```php
require_once __DIR__ . '/admin_push/notify_helper.php';
arrty_notify_admin_new_order((string)$orderId, (string)$customerName, (string)$grandTotal);
```

For testing, after app opens once, call:

`https://arrtytrails.site/admin_push/send_new_order_notification.php?secret=YOUR_SECRET&order_id=AT-1001&customer=Test&total=Rs%201000`

## Build in Codemagic

Upload all root files to GitHub, then use workflow:

`Arrty Trails Admin Notifier APK`

Download artifact:

`app-debug.apk`

For public release, build signed release APK/AAB.


## v1.0.1 fixes

- Artwork/file upload inside the admin WebView is enabled through Android file picker.
- JavaScript alert/confirm/prompt dialogs now use app titles, so Android will not show the default “https://arrtytrails.site says” header. Error-like messages show as “App Error System”.
- Pull down to refresh is still enabled.
- App version is now `1.0.1` / versionCode `101`.
- Manifest includes HTTPS app-link intent filters for `https://arrtytrails.site/*` and `https://www.arrtytrails.site/*`.
- Permissions are kept minimal: Internet, network state, and Android 13+ notifications only. No storage/camera/install/SMS/contact permissions are requested.

### Important for trusted links / Play Protect

For Android to open every `https://arrtytrails.site/` link directly in the app without a chooser on Android 12+, upload a valid Digital Asset Links file to:

`https://arrtytrails.site/.well-known/assetlinks.json`

You must generate it with your final signed APK/AAB SHA-256 certificate fingerprint. Without that file, Android may still ask the user to choose browser/app or require enabling “Open supported links” in app settings.

Play Protect warnings cannot be fully removed by code if the APK is unsigned/debug-signed or installed outside Play Store. Build a release APK/AAB, sign it with your own keystore or Play App Signing, keep the package name consistent, and do not request dangerous permissions. This project already keeps permissions minimal.
