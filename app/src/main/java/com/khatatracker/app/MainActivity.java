package com.khatatracker.app;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebResourceRequest;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/**
 * Khata Tracker – wraps the offline index.html (in assets) in a WebView.
 * All data is stored in the WebView's localStorage on the phone and stays
 * saved after closing the app (it is only removed if the app is uninstalled
 * or its data is cleared from Android Settings).
 */
public class MainActivity extends Activity {

    private static final int FILE_CHOOSER_REQUEST = 1001;
    private static final String SUB_FOLDER = "KhataTracker";

    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window w = getWindow();
        w.setStatusBarColor(Color.parseColor("#4B2FB0"));
        w.setNavigationBarColor(Color.WHITE);

        webView = new WebView(this);
        setContentView(webView);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);          // localStorage – keeps all records on the phone
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setTextZoom(100);                    // keep layout stable even with large system font
        s.setMediaPlaybackRequiresUserGesture(true);

        webView.addJavascriptInterface(new Bridge(), "AndroidBridge");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if ("file".equals(uri.getScheme())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); } catch (Exception ignored) { }
                return true;
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            // Needed for "Restore from Backup" (choose a .json file)
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (filePathCallback != null) filePathCallback.onReceiveValue(null);
                filePathCallback = callback;
                Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                intent.addCategory(Intent.CATEGORY_OPENABLE);
                intent.setType("*/*");
                try {
                    startActivityForResult(Intent.createChooser(intent, "Choose backup file"), FILE_CHOOSER_REQUEST);
                } catch (Exception e) {
                    filePathCallback = null;
                    Toast.makeText(MainActivity.this, "No file picker available", Toast.LENGTH_LONG).show();
                    return false;
                }
                return true;
            }
        });

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl("file:///android_asset/index.html");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST && filePathCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                result = new Uri[]{data.getData()};
            }
            filePathCallback.onReceiveValue(result);
            filePathCallback = null;
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        webView.saveState(outState);
    }

    /** Back button: close open form / go to Home first, then exit. */
    @Override
    public void onBackPressed() {
        webView.evaluateJavascript("(window.handleAndroidBack && window.handleAndroidBack()) ? 'yes' : 'no'",
                value -> {
                    if (value == null || !value.contains("yes")) MainActivity.super.onBackPressed();
                });
    }

    /** Methods callable from JavaScript as window.AndroidBridge.* */
    private class Bridge {

        /** Saves a file (PDF / CSV / backup) into Downloads/KhataTracker. Returns JSON. */
        @JavascriptInterface
        public String saveFile(String fileName, String mimeType, String base64Data) {
            JSONObject res = new JSONObject();
            try {
                byte[] bytes = Base64.decode(base64Data, Base64.DEFAULT);
                String safeName = fileName.replaceAll("[\\\\/:*?\"<>|]", "_");
                Uri savedUri = null;
                String location;

                if (Build.VERSION.SDK_INT >= 29) {
                    ContentResolver cr = getContentResolver();
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.MediaColumns.DISPLAY_NAME, safeName);
                    v.put(MediaStore.MediaColumns.MIME_TYPE, mimeType);
                    v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + SUB_FOLDER);
                    v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                    Uri uri = cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                    if (uri == null) throw new Exception("Storage not available");
                    OutputStream os = cr.openOutputStream(uri);
                    if (os == null) throw new Exception("Cannot open file");
                    os.write(bytes);
                    os.close();
                    v.clear();
                    v.put(MediaStore.MediaColumns.IS_PENDING, 0);
                    cr.update(uri, v, null, null);
                    savedUri = uri;
                    location = "Downloads/" + SUB_FOLDER;
                } else {
                    // Android 9 and older: app's own Downloads folder (no permission needed)
                    File dir = new File(getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), SUB_FOLDER);
                    if (!dir.exists() && !dir.mkdirs()) throw new Exception("Cannot create folder");
                    File f = new File(dir, safeName);
                    FileOutputStream fos = new FileOutputStream(f);
                    fos.write(bytes);
                    fos.close();
                    location = f.getAbsolutePath();
                }
                res.put("ok", true);
                res.put("location", location);
                res.put("uri", savedUri != null ? savedUri.toString() : "");
            } catch (Exception e) {
                try { res.put("ok", false); res.put("error", String.valueOf(e.getMessage())); } catch (Exception ignored) { }
            }
            return res.toString();
        }

        /** Opens the Android share sheet (WhatsApp, Gmail, Drive…) for a saved file. */
        @JavascriptInterface
        public void shareFile(final String uriString, final String mimeType) {
            runOnUiThread(() -> {
                try {
                    Intent send = new Intent(Intent.ACTION_SEND);
                    send.setType(mimeType == null || mimeType.isEmpty() ? "*/*" : mimeType);
                    send.putExtra(Intent.EXTRA_STREAM, Uri.parse(uriString));
                    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(send, "Share report"));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Could not share file", Toast.LENGTH_SHORT).show();
                }
            });
        }
    }
}
