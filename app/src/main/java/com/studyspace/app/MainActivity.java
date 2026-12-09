package com.studyspace.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Scanner;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final String RELEASE_API = "https://api.github.com/repos/zudasaluan414-ui/StudySpace-2/releases/latest";
    private WebView webView;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        checkForRequiredUpdate();
    }

    private void openLessons() {
        webView = new WebView(this);
        setContentView(webView);
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        webView.setWebViewClient(new WebViewClient());
        webView.loadUrl("file:///android_asset/index.html");
    }

    private void checkForRequiredUpdate() {
        executor.execute(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(RELEASE_API).openConnection();
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(5000);
                connection.setRequestProperty("Accept", "application/vnd.github+json");
                if (connection.getResponseCode() == 200) {
                    Scanner scanner = new Scanner(connection.getInputStream()).useDelimiter("\\A");
                    JSONObject release = new JSONObject(scanner.hasNext() ? scanner.next() : "");
                    String tag = release.optString("tag_name", "");
                    String apkUrl = "";
                    org.json.JSONArray assets = release.optJSONArray("assets");
                    if (assets != null) {
                        for (int i = 0; i < assets.length(); i++) {
                            JSONObject asset = assets.getJSONObject(i);
                            if ("StudySpace.apk".equals(asset.optString("name"))) {
                                apkUrl = asset.optString("browser_download_url", "");
                                break;
                            }
                        }
                    }
                    if (versionCodeFromTag(tag) > getInstalledVersionCode() && !apkUrl.isEmpty()) {
                        String finalUrl = apkUrl;
                        handler.post(() -> showRequiredUpdate(finalUrl));
                        return;
                    }
                }
            } catch (Exception ignored) {
                // If offline or no release exists, use the locally installed lessons.
            } finally {
                if (connection != null) connection.disconnect();
            }
            handler.post(this::openLessons);
        });
    }

    private int getInstalledVersionCode() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            if (android.os.Build.VERSION.SDK_INT >= 28) return (int) info.getLongVersionCode();
            //noinspection deprecation
            return info.versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    private int versionCodeFromTag(String tag) {
        try {
            String clean = tag.startsWith("v") ? tag.substring(1) : tag;
            String[] parts = clean.split("\\.");
            if (parts.length != 3) return 0;
            return Integer.parseInt(parts[0]) * 10000
                    + Integer.parseInt(parts[1]) * 100
                    + Integer.parseInt(parts[2]);
        } catch (Exception e) {
            return 0;
        }
    }

    private void showRequiredUpdate(String apkUrl) {
        new AlertDialog.Builder(this)
                .setTitle("StudySpace update required")
                .setMessage("A newer version is available. Update StudySpace to continue using your lessons.")
                .setCancelable(false)
                .setPositiveButton("Update Now", (dialog, which) -> {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(apkUrl)));
                    finish();
                })
                .show();
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
