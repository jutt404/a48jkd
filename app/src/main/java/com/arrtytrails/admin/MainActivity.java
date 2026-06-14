package com.arrtytrails.admin;

import android.Manifest;
import android.content.ClipData;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.util.ArrayList;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.firebase.messaging.FirebaseMessaging;

public class MainActivity extends Activity {
    public static final String ACTION_OPEN_ORDERS = "com.arrtytrails.admin.OPEN_ORDERS";
    private static final int FILE_CHOOSER_REQUEST_CODE = 8301;

    private WebView webView;
    private ProgressBar progressBar;
    private LinearLayout errorView;
    private SwipeRefreshLayout swipeRefreshLayout;
    private String lastRequestedUrl = AppConfig.ADMIN_HOME_URL;
    private ValueCallback<Uri[]> filePathCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildLayout();
        setupWebView();
        requestNotificationPermission();
        registerFcmToken();
        handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent intent) {
        String url = resolveTargetUrl(intent);
        loadUrl(url);
    }

    private String resolveTargetUrl(Intent intent) {
        if (intent == null) return AppConfig.ADMIN_HOME_URL;

        Uri dataUri = intent.getData();
        if (dataUri != null) {
            String fromData = normalizeTargetUrl(dataUri.toString());
            if (fromData != null) return fromData;
        }

        String action = intent.getAction();
        if (ACTION_OPEN_ORDERS.equals(action) || "OPEN_ORDERS".equals(action)) {
            return AppConfig.ORDERS_HISTORY_URL;
        }

        Bundle extras = intent.getExtras();
        if (extras != null) {
            String directUrl = firstNonEmptyExtra(extras,
                    "target_url", "url", "link", "deep_link", "gcm.n.link", "google.c.a.link");
            String normalized = normalizeTargetUrl(directUrl);
            if (normalized != null) return normalized;

            String page = firstNonEmptyExtra(extras, "page", "screen", "tab", "open", "target");
            if (isOrdersValue(page)) return AppConfig.ORDERS_HISTORY_URL;

            String type = firstNonEmptyExtra(extras, "type", "notification_type", "event");
            if (isOrdersValue(type) || "new_order".equalsIgnoreCase(type)) return AppConfig.ORDERS_HISTORY_URL;

            String orderId = firstNonEmptyExtra(extras, "order_id", "orderId", "order", "doc_id");
            if (orderId != null && !orderId.trim().isEmpty()) return AppConfig.ORDERS_HISTORY_URL;
        }

        return AppConfig.ADMIN_HOME_URL;
    }

    private String firstNonEmptyExtra(Bundle extras, String... keys) {
        for (String key : keys) {
            if (!extras.containsKey(key)) continue;
            Object value = extras.get(key);
            if (value == null) continue;
            String text = String.valueOf(value).trim();
            if (!text.isEmpty() && !"null".equalsIgnoreCase(text)) return text;
        }
        return null;
    }

    private boolean isOrdersValue(String value) {
        if (value == null) return false;
        String v = value.trim().toLowerCase();
        return v.equals("orders") || v.equals("order") || v.equals("new_order") || v.equals("orders_history") || v.equals("orders-history");
    }

    private String normalizeTargetUrl(String rawUrl) {
        if (rawUrl == null) return null;
        String url = rawUrl.trim();
        if (url.isEmpty()) return null;

        if (isOrdersValue(url) || "#orders".equalsIgnoreCase(url)) return AppConfig.ORDERS_HISTORY_URL;

        Uri uri = Uri.parse(url);
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase();

        if ("arrtyadmin".equals(scheme)) {
            if (isOrdersValue(host) || isOrdersValue(uri.getPath() == null ? "" : uri.getPath().replace("/", ""))) {
                return AppConfig.ORDERS_HISTORY_URL;
            }
        }

        if (url.startsWith("/")) {
            return "https://arrtytrails.site" + url;
        }

        if (("https".equals(scheme) || "http".equals(scheme)) && isAllowedHost(host)) {
            return "http".equals(scheme) ? url.replaceFirst("(?i)^http:", "https:") : url;
        }

        return null;
    }

    private boolean isAllowedHost(String host) {
        if (host == null) return false;
        String h = host.toLowerCase();
        for (String allowed : AppConfig.ALLOWED_HOSTS) {
            if (h.equals(allowed) || h.endsWith("." + allowed)) return true;
        }
        return false;
    }

    private void buildLayout() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(2, 6, 23));

        swipeRefreshLayout = new SwipeRefreshLayout(this);
        swipeRefreshLayout.setBackgroundColor(Color.rgb(2, 6, 23));
        swipeRefreshLayout.setOnRefreshListener(() -> {
            if (webView == null) {
                swipeRefreshLayout.setRefreshing(false);
                return;
            }
            if (!isOnline()) {
                swipeRefreshLayout.setRefreshing(false);
                showError();
                return;
            }
            errorView.setVisibility(View.GONE);
            webView.setVisibility(View.VISIBLE);
            String current = webView.getUrl();
            if (current == null || current.trim().isEmpty()) {
                webView.loadUrl(lastRequestedUrl == null ? AppConfig.ADMIN_HOME_URL : lastRequestedUrl);
            } else {
                webView.reload();
            }
        });
        swipeRefreshLayout.setOnChildScrollUpCallback((parent, child) -> webView != null && webView.getScrollY() > 0);

        webView = new WebView(this);
        webView.setBackgroundColor(Color.rgb(2, 6, 23));
        swipeRefreshLayout.addView(webView, new SwipeRefreshLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));
        root.addView(swipeRefreshLayout, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgress(0);
        progressBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(3)
        );
        progressParams.gravity = Gravity.TOP;
        root.addView(progressBar, progressParams);

        errorView = new LinearLayout(this);
        errorView.setOrientation(LinearLayout.VERTICAL);
        errorView.setGravity(Gravity.CENTER);
        errorView.setPadding(dp(26), dp(26), dp(26), dp(26));
        errorView.setBackgroundColor(Color.rgb(2, 6, 23));
        errorView.setVisibility(View.GONE);

        TextView title = new TextView(this);
        title.setText("Arrty Trails Admin");
        title.setTextColor(Color.WHITE);
        title.setTextSize(24);
        title.setGravity(Gravity.CENTER);
        title.setTypeface(null, 1);

        TextView message = new TextView(this);
        message.setText("App connection error. Check internet connection and tap to retry.");
        message.setTextColor(Color.rgb(203, 213, 225));
        message.setTextSize(15);
        message.setGravity(Gravity.CENTER);
        message.setPadding(0, dp(12), 0, 0);

        TextView retry = new TextView(this);
        retry.setText("Retry");
        retry.setTextColor(Color.WHITE);
        retry.setTextSize(16);
        retry.setGravity(Gravity.CENTER);
        retry.setTypeface(null, 1);
        retry.setPadding(dp(24), dp(12), dp(24), dp(12));
        LinearLayout.LayoutParams retryParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        retryParams.topMargin = dp(22);
        retry.setBackgroundColor(Color.rgb(16, 185, 129));
        retry.setOnClickListener(v -> loadUrl(lastRequestedUrl == null ? AppConfig.ADMIN_HOME_URL : lastRequestedUrl));

        errorView.addView(title);
        errorView.addView(message);
        errorView.addView(retry, retryParams);
        root.addView(errorView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        setContentView(root);
    }

    @SuppressLint("SetJavaScriptEnabled")
    private Intent buildArtworkPickerIntent(WebChromeClient.FileChooserParams params) {
        String[] acceptTypes = params == null ? null : params.getAcceptTypes();
        String primaryType = pickPrimaryMimeType(acceptTypes);
        boolean allowMultiple = params != null && params.getMode() == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE;

        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(primaryType);
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, allowMultiple);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);

        String[] mimeTypes = cleanMimeTypes(acceptTypes);
        if (mimeTypes.length > 0 && "*/*".equals(primaryType)) {
            intent.putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes);
        }

        return intent;
    }

    private String pickPrimaryMimeType(String[] acceptTypes) {
        String[] clean = cleanMimeTypes(acceptTypes);
        if (clean.length == 1) return clean[0];
        for (String type : clean) {
            if (type.equals("image/*") || type.startsWith("image/")) return "image/*";
        }
        return clean.length > 0 ? "*/*" : "image/*";
    }

    private String[] cleanMimeTypes(String[] acceptTypes) {
        ArrayList<String> values = new ArrayList<>();
        if (acceptTypes != null) {
            for (String type : acceptTypes) {
                if (type == null) continue;
                String[] parts = type.split(",");
                for (String part : parts) {
                    String t = part.trim().toLowerCase();
                    if (t.isEmpty()) continue;
                    if (t.startsWith(".")) continue;
                    if (!t.contains("/")) continue;
                    if (!values.contains(t)) values.add(t);
                }
            }
        }
        if (values.isEmpty()) values.add("image/*");
        return values.toArray(new String[0]);
    }

    private void setupWebView() {
        WebView.setWebContentsDebuggingEnabled(false);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadsImagesAutomatically(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        }
        settings.setUserAgentString(settings.getUserAgentString() + " ArrtyTrailsAdminApp/1.0.1");

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            cookieManager.setAcceptThirdPartyCookies(webView, true);
        }

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progressBar.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
                progressBar.setProgress(newProgress);
                if (newProgress >= 100 && swipeRefreshLayout != null) swipeRefreshLayout.setRefreshing(false);
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> filePathCallback, FileChooserParams fileChooserParams) {
                if (MainActivity.this.filePathCallback != null) {
                    MainActivity.this.filePathCallback.onReceiveValue(null);
                }
                MainActivity.this.filePathCallback = filePathCallback;

                Intent fileIntent = buildArtworkPickerIntent(fileChooserParams);
                Intent chooserIntent = Intent.createChooser(fileIntent, "Select artwork file");
                chooserIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                chooserIntent.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);

                try {
                    startActivityForResult(chooserIntent, FILE_CHOOSER_REQUEST_CODE);
                } catch (ActivityNotFoundException e) {
                    MainActivity.this.filePathCallback = null;
                    filePathCallback.onReceiveValue(null);
                    showAppDialog("App Error System", "No file manager was found to select artwork.");
                }
                return true;
            }

            @Override
            public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
                showJsAlert(message, result);
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
                showJsConfirm(message, result);
                return true;
            }

            @Override
            public boolean onJsPrompt(WebView view, String url, String message, String defaultValue, JsPromptResult result) {
                showJsPrompt(message, defaultValue, result);
                return true;
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                errorView.setVisibility(View.GONE);
                super.onPageStarted(view, url, favicon);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (swipeRefreshLayout != null) swipeRefreshLayout.setRefreshing(false);
                CookieManager.getInstance().flush();
            }

            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                super.onReceivedError(view, errorCode, description, failingUrl);
                if (swipeRefreshLayout != null) swipeRefreshLayout.setRefreshing(false);
                if (failingUrl != null && failingUrl.equals(view.getUrl())) showError();
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleUrl(view, url);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleUrl(view, request.getUrl().toString());
            }
        });
    }

    private boolean handleUrl(WebView view, String url) {
        if (url == null) return false;
        Uri uri = Uri.parse(url);
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase();

        if (scheme.equals("tel") || scheme.equals("mailto") || scheme.equals("whatsapp")) {
            openExternal(url);
            return true;
        }

        if ((scheme.equals("https") || scheme.equals("http")) && isAllowedHost(host)) {
            String safeUrl = scheme.equals("http") ? url.replaceFirst("(?i)^http:", "https:") : url;
            lastRequestedUrl = safeUrl;
            if (scheme.equals("http")) {
                view.loadUrl(safeUrl);
                return true;
            }
            return false;
        }

        openExternal(url);
        return true;
    }

    private void loadUrl(String url) {
        String safeUrl = normalizeTargetUrl(url);
        if (safeUrl == null) safeUrl = AppConfig.ADMIN_HOME_URL;
        lastRequestedUrl = safeUrl;
        if (!isOnline()) {
            if (swipeRefreshLayout != null) swipeRefreshLayout.setRefreshing(false);
            showError();
            return;
        }
        errorView.setVisibility(View.GONE);
        webView.setVisibility(View.VISIBLE);
        webView.loadUrl(safeUrl);
    }

    private void showError() {
        if (swipeRefreshLayout != null) swipeRefreshLayout.setRefreshing(false);
        webView.setVisibility(View.GONE);
        errorView.setVisibility(View.VISIBLE);
        progressBar.setVisibility(View.GONE);
    }

    private boolean isOnline() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo info = cm == null ? null : cm.getActiveNetworkInfo();
            return info != null && info.isConnected();
        } catch (Exception ignored) {
            return true;
        }
    }

    private void openExternal(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(intent);
        } catch (ActivityNotFoundException ignored) {}
    }

    private void showJsAlert(String message, JsResult result) {
        try {
            new AlertDialog.Builder(this)
                    .setTitle(dialogTitleForMessage(message))
                    .setMessage(cleanDialogMessage(message))
                    .setPositiveButton("OK", (dialog, which) -> result.confirm())
                    .setOnCancelListener(dialog -> result.cancel())
                    .show();
        } catch (Exception e) {
            result.confirm();
        }
    }

    private void showJsConfirm(String message, JsResult result) {
        try {
            new AlertDialog.Builder(this)
                    .setTitle(dialogTitleForMessage(message))
                    .setMessage(cleanDialogMessage(message))
                    .setPositiveButton("OK", (dialog, which) -> result.confirm())
                    .setNegativeButton("Cancel", (dialog, which) -> result.cancel())
                    .setOnCancelListener(dialog -> result.cancel())
                    .show();
        } catch (Exception e) {
            result.cancel();
        }
    }

    private void showJsPrompt(String message, String defaultValue, JsPromptResult result) {
        EditText input = new EditText(this);
        input.setSingleLine(false);
        input.setText(defaultValue == null ? "" : defaultValue);
        try {
            new AlertDialog.Builder(this)
                    .setTitle(dialogTitleForMessage(message))
                    .setMessage(cleanDialogMessage(message))
                    .setView(input)
                    .setPositiveButton("OK", (dialog, which) -> result.confirm(input.getText().toString()))
                    .setNegativeButton("Cancel", (dialog, which) -> result.cancel())
                    .setOnCancelListener(dialog -> result.cancel())
                    .show();
        } catch (Exception e) {
            result.cancel();
        }
    }

    private void showAppDialog(String title, String message) {
        try {
            new AlertDialog.Builder(this)
                    .setTitle(title == null || title.trim().isEmpty() ? AppConfig.APP_NAME : title)
                    .setMessage(message == null ? "" : message)
                    .setPositiveButton("OK", null)
                    .show();
        } catch (Exception ignored) {}
    }

    private String dialogTitleForMessage(String message) {
        return isErrorLike(message) ? "App Error System" : AppConfig.APP_NAME;
    }

    private String cleanDialogMessage(String message) {
        String text = message == null ? "" : message.trim();
        if (text.isEmpty()) return "App message";
        return text;
    }

    private boolean isErrorLike(String message) {
        if (message == null) return false;
        String m = message.toLowerCase();
        return m.contains("error") || m.contains("eror") || m.contains("failed") || m.contains("failure") ||
                m.contains("problem") || m.contains("invalid") || m.contains("warning") || m.contains("denied") ||
                m.matches(".*\\b[45][0-9]{2}\\b.*") || m.contains("334");
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7001);
        }
    }

    private void registerFcmToken() {
        FirebaseMessaging.getInstance().getToken().addOnSuccessListener(token -> DeviceTokenUploader.upload(getApplicationContext(), token));
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == FILE_CHOOSER_REQUEST_CODE) {
            ValueCallback<Uri[]> callback = filePathCallback;
            filePathCallback = null;
            if (callback == null) return;

            Uri[] results = null;
            if (resultCode == RESULT_OK) {
                results = extractSelectedUris(data);
                if ((results == null || results.length == 0) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    results = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
                }
            }
            callback.onReceiveValue(results);
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    private Uri[] extractSelectedUris(Intent data) {
        if (data == null) return null;
        ArrayList<Uri> uris = new ArrayList<>();

        ClipData clipData = data.getClipData();
        if (clipData != null) {
            for (int i = 0; i < clipData.getItemCount(); i++) {
                Uri uri = clipData.getItemAt(i).getUri();
                if (uri != null && !uris.contains(uri)) {
                    keepReadPermission(data, uri);
                    uris.add(uri);
                }
            }
        }

        Uri singleUri = data.getData();
        if (singleUri != null && !uris.contains(singleUri)) {
            keepReadPermission(data, singleUri);
            uris.add(singleUri);
        }

        if (uris.isEmpty()) return null;
        return uris.toArray(new Uri[0]);
    }

    private void keepReadPermission(Intent data, Uri uri) {
        try {
            int flags = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT && (flags & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0) {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }
        } catch (Exception ignored) {
            // Some pickers do not provide persistable permissions. Temporary read access is still enough for WebView upload.
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onStop() {
        CookieManager.getInstance().flush();
        super.onStop();
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
