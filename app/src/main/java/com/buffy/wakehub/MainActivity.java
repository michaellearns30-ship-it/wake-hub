package com.buffy.wakehub;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.webkit.ConsoleMessage;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

/** The only screen: a local phone page inside a WebView, backed by the native bridge. */
public class MainActivity extends Activity {
    private static final String HOME = "file:///android_asset/www/";
    private static final int REQUEST_NOTIFICATIONS = 7101;

    private WebView webView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if (Build.VERSION.SDK_INT < 35) {
            getWindow().setStatusBarColor(Color.parseColor("#0F120E"));
            getWindow().setNavigationBarColor(Color.parseColor("#0F120E"));
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0F120E"));

        webView = new WebView(this);
        webView.setBackgroundColor(Color.parseColor("#0F120E"));
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(false);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setSupportMultipleWindows(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return request == null || request.getUrl() == null
                        || !request.getUrl().toString().startsWith(HOME);
            }

            @SuppressWarnings("deprecation")
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return url == null || !url.startsWith(HOME);
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage message) {
                if (message != null) {
                    Log.w("WakeHubWeb", message.message() + " [" + message.sourceId() + ":" + message.lineNumber() + "]");
                }
                return true;
            }
        });
        webView.addJavascriptInterface(new WebBridge(this, webView), "WakeHub");
        root.addView(webView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Android 15 draws apps edge to edge. Keep the page clear of the status bar,
        // navigation bar and keyboard.
        if (Build.VERSION.SDK_INT >= 35) {
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        setContentView(root);
        webView.loadUrl(HOME + "index.html");
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
        WakeService.ensureRunning(this);
        refreshPage();
    }

    @Override
    protected void onPause() {
        if (webView != null) webView.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.removeJavascriptInterface("WakeHub");
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_NOTIFICATIONS) refreshPage();
    }

    void refreshPage() {
        if (webView != null) {
            webView.evaluateJavascript("window.WakeHubRefresh && window.WakeHubRefresh()", null);
        }
    }

    void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && !Phone.notificationsAllowed(this)) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
        }
    }

    void openPermission(String kind) {
        runOnUiThread(() -> {
            if ("overlay".equals(kind)) {
                openOverlaySettings();
            } else if ("battery".equals(kind)) {
                openBatterySettings();
            } else if ("notifications".equals(kind)) {
                if (Build.VERSION.SDK_INT >= 33 && !Phone.notificationsAllowed(this)) {
                    requestNotificationPermission();
                } else {
                    openNotificationSettings();
                }
            } else if ("accessibility".equals(kind)) {
                openAccessibilitySettings();
            } else if ("ntfy".equals(kind) || "notification_access".equals(kind)) {
                openNotificationAccessSettings();
            }
        });
    }

    private void openOverlaySettings() {
        try {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            openAppDetails();
        }
    }

    private void openBatterySettings() {
        try {
            if (Phone.batteryIgnored(this)) {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } else {
                startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:" + getPackageName())));
            }
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ignored) {
                openAppDetails();
            }
        }
    }

    private void openNotificationSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        } catch (Exception e) {
            openAppDetails();
        }
    }

    private void openAccessibilitySettings() {
        try {
            Intent direct = new Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS");
            direct.putExtra("android.intent.extra.COMPONENT_NAME",
                    new android.content.ComponentName(this, FreebuffAccessibilityService.class));
            startActivity(direct);
            return;
        } catch (Exception ignored) {
            // Some phones do not have the per-service page. Open the main list.
        }
        try {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (Exception e) {
            openAppDetails();
        }
    }

    private void openNotificationAccessSettings() {
        try {
            Intent direct = new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS);
            direct.putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    new android.content.ComponentName(this, NtfyWakeListener.class));
            startActivity(direct);
            return;
        } catch (Exception ignored) {
            // Some phones do not have the per-service page. Open the main list.
        }
        try {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        } catch (Exception e) {
            openAppDetails();
        }
    }

    private void openAppDetails() {
        try {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName())));
        } catch (Exception ignored) {
            // Nothing else to try.
        }
    }

    void openBot(String username) {
        final String clean = username == null ? "" : username.replaceAll("[^A-Za-z0-9_]", "");
        if (clean.isEmpty()) return;
        final Uri uri = Uri.parse("https://t.me/" + clean);
        runOnUiThread(() -> {
            Intent intent = new Intent(Intent.ACTION_VIEW, uri);
            if (Phone.packageInstalled(this, Phone.TELEGRAM_PACKAGE)) {
                intent.setPackage(Phone.TELEGRAM_PACKAGE);
            }
            try {
                startActivity(intent);
            } catch (Exception e) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (Exception ignored) {
                    // No browser and no Telegram: do nothing.
                }
            }
        });
    }
}
