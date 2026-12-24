package mx.cimamarca.entrenamiento;

import android.app.Activity;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.util.Base64;
import android.view.KeyEvent;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Single-activity shell around the Peldaño web app.
 *
 * The whole app is bundled in assets/. The network is used only by "Mi cuenta", and
 * LocalOnlyClient refuses every host except the account server. Health Connect is
 * read-only and asked for only when the user taps "Conectar mi reloj". The training log lives in the WebView's own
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
    private static final int REQ_HEALTH = 1002;
    /** Un archivo compartido mayor que esto no se pasa a la pagina: se elige desde la app. */
    private static final int MAX_SHARED = 25 * 1024 * 1024;

    private WebView web;
    private ValueCallback<Uri[]> pendingFilePicker;
    private boolean pageReady;
    private boolean reading;
    private Uri sharedFile;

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
        // La pagina es local; que puede salir a la red lo decide LocalOnlyClient.
        s.setBlockNetworkLoads(false);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);

        CookieManager.getInstance().setAcceptCookie(false);
        web.setBackgroundColor(0xFF15160F);
        web.addJavascriptInterface(new Bridge(this), "AndroidBridge");
        web.setWebViewClient(new LocalOnlyClient(this));
        web.setWebChromeClient(new PickerClient(this));
        web.setDownloadListener(new BlobDownloadListener(this));

        if (savedInstanceState != null) {
            web.restoreState(savedInstanceState);
        } else {
            web.loadUrl(APP_URL);
            sharedFile = fileFrom(getIntent());
        }
    }

    // ---- Health Connect y archivos compartidos ------------------------------

    /** Llama a window.peldanoNativo(kind, payload) desde cualquier hilo. */
    void sendToPage(String kind, String payload) {
        runOnUiThread(new PageCall(this, "window.peldanoNativo&&window.peldanoNativo("
            + JSONObject.quote(kind) + "," + JSONObject.quote(payload) + ")"));
    }

    void onPageReady() {
        pageReady = true;
        sendToPage("resume", "");
        deliverShared();
    }

    void readHealth(int days) {
        if (reading || !HealthReader.available(this) || !HealthReader.granted(this)) return;
        reading = true;
        new Thread(new HealthJob(this, days)).start();
    }

    void askHealth() {
        if (HealthReader.available(this)) requestPermissions(HealthReader.PERMISSIONS, REQ_HEALTH);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code != REQ_HEALTH) return;
        if (HealthReader.granted(this)) sendToPage("hcListo", "");
        else sendToPage("hcError", "Sin permiso no puedo leer tu reloj. Puedes darlo en Ajustes, Health Connect.");
    }

    static Uri fileFrom(Intent i) {
        if (i == null) return null;
        if (Intent.ACTION_VIEW.equals(i.getAction())) return i.getData();
        if (Intent.ACTION_SEND.equals(i.getAction())) return (Uri) i.getParcelableExtra(Intent.EXTRA_STREAM);
        return null;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        Uri u = fileFrom(intent);
        if (u != null) {
            sharedFile = u;
            deliverShared();
        }
    }

    /** "Compartir" una sesion desde Mi Fitness u otra app la abre aqui. */
    void deliverShared() {
        if (!pageReady || sharedFile == null) return;
        Uri u = sharedFile;
        sharedFile = null;
        new Thread(new ShareJob(this, u)).start();
    }

    static class HealthJob implements Runnable {
        private final MainActivity host;
        private final int days;

        HealthJob(MainActivity host, int days) {
            this.host = host;
            this.days = days;
        }

        @Override
        public void run() {
            try {
                new HealthReader(host, days).run();
            } finally {
                host.reading = false;
            }
        }
    }

    static class PageCall implements Runnable {
        private final MainActivity host;
        private final String script;

        PageCall(MainActivity host, String script) {
            this.host = host;
            this.script = script;
        }

        @Override
        public void run() {
            if (host.web != null) host.web.evaluateJavascript(script, null);
        }
    }

    static class ShareJob implements Runnable {
        private final MainActivity host;
        private final Uri uri;

        ShareJob(MainActivity host, Uri uri) {
            this.host = host;
            this.uri = uri;
        }

        @Override
        public void run() {
            try {
                InputStream in = host.getContentResolver().openInputStream(uri);
                if (in == null) throw new IllegalStateException("sin archivo");
                ByteArrayOutputStream buf = new ByteArrayOutputStream();
                try {
                    byte[] part = new byte[65536];
                    int n;
                    while ((n = in.read(part)) > 0) {
                        buf.write(part, 0, n);
                        if (buf.size() > MAX_SHARED) {
                            host.toastFromAnyThread("Archivo muy grande: elígelo desde Perfil, Reloj y otras apps");
                            return;
                        }
                    }
                } finally {
                    in.close();
                }
                JSONObject o = new JSONObject();
                o.put("name", host.displayName(uri));
                o.put("b64", Base64.encodeToString(buf.toByteArray(), Base64.NO_WRAP));
                host.sendToPage("archivo", o.toString());
            } catch (Exception e) {
                host.toastFromAnyThread("No se pudo abrir el archivo");
            }
        }
    }

    String displayName(Uri u) {
        String name = null;
        try {
            Cursor c = getContentResolver().query(u, new String[]{ OpenableColumns.DISPLAY_NAME }, null, null, null);
            if (c != null) {
                if (c.moveToFirst()) name = c.getString(0);
                c.close();
            }
        } catch (Exception e) {
            // Algunas apps no dan el nombre; se usa el del enlace.
        }
        return name != null ? name : String.valueOf(u.getLastPathSegment());
    }

    WebView webView() {
        return web;
    }

    void setPendingFilePicker(ValueCallback<Uri[]> cb) {
        if (pendingFilePicker != null) pendingFilePicker.onReceiveValue(null);
        pendingFilePicker = cb;
    }

    void startFilePicker(boolean many) {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        // Backups are .json, but file managers often report them as
        // octet-stream, so accept anything and let the app validate it.
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, many);
        startActivityForResult(Intent.createChooser(intent, "Elige el archivo"), REQ_PICK_FILE);
    }

    void cancelFilePicker() {
        if (pendingFilePicker != null) {
            pendingFilePicker.onReceiveValue(null);
            pendingFilePicker = null;
        }
    }

    /** Keeps the app on its own local page; nothing here should navigate away. */
    static class LocalOnlyClient extends WebViewClient {
        private final MainActivity host;

        LocalOnlyClient(MainActivity host) {
            this.host = host;
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            host.onPageReady();
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri u = request.getUrl();
            return u != null && !"file".equals(u.getScheme());
        }

        /** Solo el servidor de cuentas (Apps Script y su redireccion); lo demas se rechaza. */
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            Uri u = request.getUrl();
            String scheme = u.getScheme();
            if ("file".equals(scheme) || "blob".equals(scheme) || "data".equals(scheme)) return null;
            String h = u.getHost();
            if ("https".equals(scheme) && ("script.google.com".equals(h) || "script.googleusercontent.com".equals(h))) return null;
            return new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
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
                host.startFilePicker(params.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE);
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

        /** "no" (sin Health Connect), "permiso" (falta darlo) o "listo". */
        @JavascriptInterface
        public String hcStatus() {
            if (!HealthReader.available(host)) return "no";
            return HealthReader.granted(host) ? "listo" : "permiso";
        }

        @JavascriptInterface
        public void hcConnect() {
            host.runOnUiThread(new AskHealth(host));
        }

        @JavascriptInterface
        public void hcRead(int days) {
            host.readHealth(Math.max(1, Math.min(365, days)));
        }

        @JavascriptInterface
        public void failed() {
            host.toastFromAnyThread("No se pudo generar el respaldo");
        }
    }

    static class AskHealth implements Runnable {
        private final MainActivity host;

        AskHealth(MainActivity host) {
            this.host = host;
        }

        @Override
        public void run() {
            host.askHealth();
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
        if (resultCode == RESULT_OK && data != null) {
            ClipData many = data.getClipData();
            if (many != null && many.getItemCount() > 0) {
                result = new Uri[many.getItemCount()];
                for (int i = 0; i < result.length; i++) result[i] = many.getItemAt(i).getUri();
            } else if (data.getData() != null) {
                result = new Uri[]{ data.getData() };
            }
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
        // Cada vez que vuelves a la app se buscan sesiones nuevas del reloj.
        if (pageReady) sendToPage("resume", "");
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
