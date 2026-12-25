package com.rozgarwithankit.king;

import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.splashscreen.SplashScreen;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

public class MainActivity extends AppCompatActivity {

    private static final String OFFLINE_URL = "file:///android_asset/offline.html";

    private WebView web;
    private ProgressBar progress;
    private SwipeRefreshLayout refresh;
    private ValueCallback<Uri[]> pendingFiles;
    private ActivityResultLauncher<String[]> filePicker;

    @Override
    protected void onCreate(Bundle saved) {
        SplashScreen.installSplashScreen(this);
        super.onCreate(saved);
        setContentView(R.layout.activity_main);

        web = findViewById(R.id.web);
        progress = findViewById(R.id.progress);
        refresh = findViewById(R.id.refresh);

        filePicker = registerForActivityResult(
                new ActivityResultContracts.OpenMultipleDocuments(),
                uris -> {
                    if (pendingFiles == null) {
                        return;
                    }
                    if (uris != null && !uris.isEmpty()) {
                        pendingFiles.onReceiveValue(uris.toArray(new Uri[0]));
                    } else {
                        pendingFiles.onReceiveValue(null);
                    }
                    pendingFiles = null;
                });

        refresh.setColorSchemeResources(R.color.accent);
        refresh.setOnRefreshListener(() -> {
            if (isOnline()) {
                web.loadUrl(BuildConfig.APP_URL);
            } else {
                showOffline();
            }
        });

        setupWebView();
        setupBackHandler();

        if (saved != null) {
            web.restoreState(saved);
        } else if (isOnline()) {
            web.loadUrl(BuildConfig.APP_URL);
        } else {
            showOffline();
        }
    }

    private void setupWebView() {
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setSupportMultipleWindows(false);
        s.setAllowFileAccess(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        web.addJavascriptInterface(new Bridge(), "AndroidBridge");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                return openExternally(req.getUrl().toString());
            }

            @Override
            public void onPageStarted(WebView v, String url, Bitmap favicon) {
                if (url != null && !url.startsWith("file://")) {
                    progress.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                progress.setVisibility(View.GONE);
                refresh.setRefreshing(false);
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest req, WebResourceError err) {
                if (req.isForMainFrame()) {
                    showOffline();
                }
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int p) {
                progress.setProgress(p);
                progress.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb,
                                             FileChooserParams params) {
                if (pendingFiles != null) {
                    pendingFiles.onReceiveValue(null);
                }
                pendingFiles = cb;
                try {
                    filePicker.launch(new String[]{"*/*"});
                    return true;
                } catch (Exception e) {
                    pendingFiles = null;
                    return false;
                }
            }
        });

        web.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String ua, String cd, String mime, long len) {
                try {
                    DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
                    if (mime != null && mime.length() > 0) {
                        r.setMimeType(mime);
                    }
                    String name = URLUtil.guessFileName(url, cd, mime);
                    r.addRequestHeader("User-Agent", ua);
                    String cookie = CookieManager.getInstance().getCookie(url);
                    if (cookie != null) {
                        r.addRequestHeader("Cookie", cookie);
                    }
                    r.setTitle(name);
                    r.setNotificationVisibility(
                            DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
                    DownloadManager dm =
                            (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                    dm.enqueue(r);
                    toast("Download shuru: " + name);
                } catch (Exception e) {
                    toast("Download fail: " + e.getMessage());
                }
            }
        });
    }

    private void setupBackHandler() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (web.canGoBack()) {
                    web.goBack();
                    return;
                }
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
            }
        });
    }

    private boolean openExternally(String url) {
        if (url == null || url.length() == 0) {
            return false;
        }
        Uri u = Uri.parse(url);
        String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase();
        String host = u.getHost() == null ? "" : u.getHost().toLowerCase();

        // Telegram aur WhatsApp links bahar app me kholo
        boolean messaging = host.equals("wa.me")
                || host.endsWith("whatsapp.com")
                || host.equals("t.me")
                || host.endsWith("telegram.me")
                || host.endsWith("telegram.org")
                || scheme.equals("tg")
                || scheme.equals("whatsapp");

        if (messaging) {
            return openInApp(u);
        }

        // baaki saare http/https page app ke andar hi khulenge
        if (scheme.equals("http") || scheme.equals("https")
                || scheme.equals("about") || scheme.equals("data")
                || scheme.equals("blob") || scheme.equals("javascript")) {
            return false;
        }

        // dialer, mail, UPI, intent jaise links phone ki app me
        if (scheme.equals("tel") || scheme.equals("mailto") || scheme.equals("upi")
                || scheme.equals("intent") || scheme.equals("sms") || scheme.equals("market")) {
            return openInApp(u);
        }

        return false;
    }

    private boolean openInApp(Uri u) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, u);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            toast("Is link ko kholne wali app phone me nahi hai");
        }
        return true;
    }

    private void showOffline() {
        progress.setVisibility(View.GONE);
        refresh.setRefreshing(false);
        if (web.getUrl() == null || !web.getUrl().equals(OFFLINE_URL)) {
            web.loadUrl(OFFLINE_URL);
        }
    }

    private boolean isOnline() {
        try {
            ConnectivityManager cm =
                    (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) {
                return true;
            }
            NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Exception e) {
            return true;
        }
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    public class Bridge {
        @JavascriptInterface
        public void retry() {
            runOnUiThread(() -> {
                if (isOnline()) {
                    web.loadUrl(BuildConfig.APP_URL);
                } else {
                    toast("Internet abhi bhi nahi hai");
                }
            });
        }

        @JavascriptInterface
        public boolean online() {
            return isOnline();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        web.onPause();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.destroy();
        }
        super.onDestroy();
    }
}
