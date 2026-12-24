package mx.cimamarca.entrenamiento;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.KeyEvent;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/**
 * Single-activity shell around the Peldaño web app.
 *
 * The whole app is bundled in assets/, so this never touches the network and the
 * manifest declares no permissions. The training log lives in the WebView's own
 * DOM storage, inside the app's private data directory.
 *
 * Two things a bare WebView does not do on its own, and both are needed here:
 *   - downloading the backup (the page builds a blob: URL) -> Downloads
 *   - picking a file to import                             -> ChromeClient
 *
 * Note on style: every callback is a named nested class rather than a lambda or
 * an anonymous class. The d8 that ships with build-tools 34 crashes on the
 * anonymous classes emitted by this machine's JDK 25, and named classes sidestep
 * it without changing behaviour.
 */
public class MainActivity extends Activity {

    private static final String APP_URL = "file:///android_asset/index.html";
    private static final int REQ_PICK_FILE = 1001;

    private WebView web;
    private ValueCallback<Uri[]> pendingFilePicker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        // Without DOM storage the app silently loses every record on exit.
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(false);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        // Everything is local; never let the WebView reach out for anything.
        s.setBlockNetworkLoads(true);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);

        CookieManager.getInstance().setAcceptCookie(false);
        web.setBackgroundColor(0xFF15160F);
        web.addJavascriptInterface(new Bridge(this), "AndroidBridge");
        web.setWebViewClient(new LocalOnlyClient());
        web.setWebChromeClient(new PickerClient(this));
        web.setDownloadListener(new BlobDownloadListener(this));

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        } else {
            web.loadUrl(APP_URL);
        }
    }

    WebView webView() {
        return web;
    }

    void setPendingFilePicker(ValueCallback<Uri[]> cb) {
        if (pendingFilePicker != null) pendingFilePicker.onReceiveValue(null);
        pendingFilePicker = cb;
    }

    void startFilePicker() {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        // Backups are .json, but file managers often report them as
        // octet-stream, so accept anything and let the app validate it.
        intent.setType("*/*");
        startActivityForResult(Intent.createChooser(intent, "Elige tu respaldo"), REQ_PICK_FILE);
    }

    void cancelFilePicker() {
        if (pendingFilePicker != null) {
            pendingFilePicker.onReceiveValue(null);
            pendingFilePicker = null;
        }
    }

    /** Keeps the app on its own local page; nothing here should navigate away. */
    static class LocalOnlyClient extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri u = request.getUrl();
            return u != null && !"file".equals(u.getScheme());
        }
    }

    /** Supplies the file chooser the import button needs. */
    static class PickerClient extends WebChromeClient {
        private final MainActivity host;

        PickerClient(MainActivity host) {
            this.host = host;
        }

        @Override
        public boolean onShowFileChooser(WebView view,
                                         ValueCallback<Uri[]> callback,
                                         FileChooserParams params) {
            host.setPendingFilePicker(callback);
            try {
                host.startFilePicker();
            } catch (Exception e) {
                host.cancelFilePicker();
                host.toast("No se encontró una app para elegir archivos");
                return false;
            }
            return true;
        }
    }

    /**
     * The export button builds the backup as a blob: URL, which Android's
     * DownloadManager cannot fetch. Read it back inside the page and hand the
     * bytes to the bridge instead.
     */
    static class BlobDownloadListener implements DownloadListener {
        private final MainActivity host;

        BlobDownloadListener(MainActivity host) {
            this.host = host;
        }

        @Override
        public void onDownloadStart(String url, String userAgent, String contentDisposition,
                                    String mimeType, long contentLength) {
            if (url != null && url.startsWith("blob:")) {
                host.webView().evaluateJavascript(blobReaderScript(url), null);
            } else {
                host.toast("No se pudo descargar el respaldo");
            }
        }
    }

    /** Pulls a blob: URL back out of the page as a base64 data URL. */
    static String blobReaderScript(String blobUrl) {
        return "(function(){"
             + "  var xhr = new XMLHttpRequest();"
             + "  xhr.open('GET', '" + blobUrl + "', true);"
             + "  xhr.responseType = 'blob';"
             + "  xhr.onload = function(){"
             + "    var r = new FileReader();"
             + "    r.onloadend = function(){ AndroidBridge.saveBase64(String(r.result)); };"
             + "    r.readAsDataURL(xhr.response);"
             + "  };"
             + "  xhr.onerror = function(){ AndroidBridge.failed(); };"
             + "  xhr.send();"
             + "})()";
    }

    /** Reachable from the page as window.AndroidBridge. */
    public static class Bridge {
        private final MainActivity host;

        Bridge(MainActivity host) {
            this.host = host;
        }

        @JavascriptInterface
        public void saveBase64(String dataUrl) {
            String message;
            try {
                int comma = dataUrl.indexOf(',');
                String b64 = comma >= 0 ? dataUrl.substring(comma + 1) : dataUrl;
                byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
                String name = "peldano-respaldo-" + System.currentTimeMillis() + ".json";
                message = "Respaldo guardado en " + host.writeBackup(name, bytes);
            } catch (Exception e) {
                message = "No se pudo guardar el respaldo";
            }
            host.toastFromAnyThread(message);
        }

        @JavascriptInterface
        public void failed() {
            host.toastFromAnyThread("No se pudo generar el respaldo");
        }
    }

    /** Posts a toast onto the UI thread; the bridge runs on a WebView thread. */
    static class ToastTask implements Runnable {
        private final MainActivity host;
        private final String message;

        ToastTask(MainActivity host, String message) {
            this.host = host;
            this.message = message;
        }

        @Override
        public void run() {
            host.toast(message);
        }
    }

    void toastFromAnyThread(String message) {
        runOnUiThread(new ToastTask(this, message));
    }

    /**
     * Writes the backup where the user can actually find it, without asking for
     * storage permission: MediaStore on Android 10+, app-private folder below.
     */
    String writeBackup(String name, byte[] bytes) throws Exception {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
            cv.put(MediaStore.Downloads.MIME_TYPE, "application/json");
            cv.put(MediaStore.Downloads.IS_PENDING, 1);
            Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new IllegalStateException("sin destino");
            OutputStream out = getContentResolver().openOutputStream(uri);
            if (out == null) throw new IllegalStateException("sin flujo de salida");
            try {
                out.write(bytes);
            } finally {
                out.close();
            }
            cv.clear();
            cv.put(MediaStore.Downloads.IS_PENDING, 0);
            getContentResolver().update(uri, cv, null, null);
            return "Descargas";
        }
        File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        if (dir == null) dir = getFilesDir();
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("sin carpeta");
        File f = new File(dir, name);
        FileOutputStream out = new FileOutputStream(f);
        try {
            out.write(bytes);
        } finally {
            out.close();
        }
        return f.getAbsolutePath();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode != REQ_PICK_FILE) {
            super.onActivityResult(requestCode, resultCode, data);
            return;
        }
        if (pendingFilePicker == null) return;
        Uri[] result = null;
        if (resultCode == RESULT_OK && data != null && data.getData() != null) {
            result = new Uri[]{ data.getData() };
        }
        pendingFilePicker.onReceiveValue(result);
        pendingFilePicker = null;
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && web != null && web.canGoBack()) {
            web.goBack();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (web != null) web.saveState(outState);
    }

    @Override
    protected void onPause() {
        if (web != null) web.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }
}
