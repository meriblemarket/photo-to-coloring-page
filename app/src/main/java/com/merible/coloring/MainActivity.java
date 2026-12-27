package com.merible.coloring;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;

/** Shows the bundled page and gives it the camera, the photo picker and file saving. */
public class MainActivity extends Activity {
    private static final String HOST = "coloring.localhost";
    private static final int PHOTO = 1, SAVE = 2;

    private WebView web;
    private ValueCallback<Uri[]> photoReply;
    private Uri cameraPhoto;
    private byte[] toSave;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout root = new FrameLayout(this);
        web = new WebView(this);
        root.addView(web);
        setContentView(root);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            v.setPadding(in.getSystemWindowInsetLeft(), in.getSystemWindowInsetTop(),
                    in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in;
        });

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        web.addJavascriptInterface(new Bridge(), "AndroidApp");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                if (HOST.equals(r.getUrl().getHost()) && "/index.html".equals(r.getUrl().getPath())) {
                    try {
                        return new WebResourceResponse("text/html", "utf-8", getAssets().open("index.html"));
                    } catch (IOException ignored) {
                        // falls through to the empty reply
                    }
                }
                return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return !HOST.equals(r.getUrl().getHost());
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> reply, FileChooserParams p) {
                if (photoReply != null) photoReply.onReceiveValue(null);
                photoReply = reply;
                try {
                    startActivityForResult(p.isCaptureEnabled() ? cameraIntent() : galleryIntent(), PHOTO);
                } catch (ActivityNotFoundException | IOException e) {
                    photoReply = null;
                    cameraPhoto = null;
                    toast("No app on this phone can do that.");
                    return false;
                }
                return true;
            }
        });
        web.loadUrl("https://" + HOST + "/index.html");
    }

    private Intent cameraIntent() throws IOException {
        File dir = new File(getCacheDir(), "photos");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("no photo folder");
        File[] old = dir.listFiles();
        if (old != null) for (File f : old) f.delete();
        File file = File.createTempFile("photo", ".jpg", dir);
        cameraPhoto = FileProvider.getUriForFile(this, getPackageName() + ".files", file);
        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        i.putExtra(MediaStore.EXTRA_OUTPUT, cameraPhoto);
        i.setClipData(ClipData.newRawUri("", cameraPhoto));
        i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        return i;
    }

    private Intent galleryIntent() {
        cameraPhoto = null;
        return new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == PHOTO && photoReply != null) {
            Uri uri = result != RESULT_OK ? null : cameraPhoto != null ? cameraPhoto : data != null ? data.getData() : null;
            photoReply.onReceiveValue(uri == null ? null : new Uri[]{uri});
            photoReply = null;
            cameraPhoto = null;
        } else if (request == SAVE) {
            byte[] bytes = toSave;
            toSave = null;
            if (result != RESULT_OK || data == null || data.getData() == null || bytes == null) return;
            try (OutputStream out = getContentResolver().openOutputStream(data.getData())) {
                if (out == null) throw new IOException("no stream");
                out.write(bytes);
                toast("Saved");
            } catch (IOException e) {
                toast("The file could not be saved.");
            }
        }
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    private class Bridge {
        /** Asks where to save the file, then writes it. */
        @JavascriptInterface
        public void save(String name, String mime, String base64) {
            byte[] bytes = Base64.decode(base64, Base64.DEFAULT);
            runOnUiThread(() -> {
                toSave = bytes;
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType(mime).putExtra(Intent.EXTRA_TITLE, name);
                try {
                    startActivityForResult(i, SAVE);
                } catch (ActivityNotFoundException e) {
                    toSave = null;
                    toast("No file app was found.");
                }
            });
        }
    }
}
