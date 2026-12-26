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
 * La app de Android: una sola pantalla que muestra la app web de Peldaño.
 *
 * Toda la app viene dentro del APK (assets/). La red se usa solo para "Mi cuenta", y
 * LocalOnlyClient rechaza cualquier otra dirección. Health Connect es de solo lectura y
 * se pide únicamente al tocar "Conectar mi reloj". El registro vive en el almacenamiento
 * del WebView, dentro de la carpeta privada de la app.
 *
 * Un WebView no hace por sí solo dos cosas que aquí hacen falta:
 *   - guardar el respaldo (la página crea una dirección blob:) en Descargas
 *   - elegir un archivo para importarlo (PickerClient)
 *
 * Sobre el estilo: todo son clases con nombre, sin lambdas ni clases anónimas. El d8 de
 * build-tools 34 falla con las que genera el JDK 25 de esta computadora; con clases con
 * nombre se evita sin cambiar lo que hace la app.
 */
public class MainActivity extends Activity {

    /** La app web, empaquetada dentro del APK. */
    private static final String APP_URL = "file:///android_asset/index.html";
    /** Números para reconocer la respuesta de cada solicitud a Android. */
    private static final int REQ_PICK_FILE = 1001;
    private static final int REQ_HEALTH = 1002;
    /** Un archivo compartido mayor que esto no se pasa a la pagina: se elige desde la app. */
    private static final int MAX_SHARED = 25 * 1024 * 1024;

    /** La página de Peldaño. */
    private WebView web;
    /** A quién avisar cuando la persona termine de elegir un archivo. */
    private ValueCallback<Uri[]> pendingFilePicker;
    /** true cuando la página ya puede recibir mensajes. */
    private boolean pageReady;
    /** true mientras se lee Health Connect, para no leer dos veces a la vez. */
    private boolean reading;
    /** Archivo que otra app compartió y que aún no se entrega a la página. */
    private Uri sharedFile;

    /** Al abrir: prepara el WebView, sus permisos y sus límites, y carga la app. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        web = new WebView(this);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        // Sin este almacenamiento la app perdería todo el registro al cerrarse.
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

    /** La página ya cargó: busca datos del reloj y entrega lo compartido. */
    void onPageReady() {
        pageReady = true;
        sendToPage("resume", "");
        deliverShared();
    }

    /** Lee Health Connect en otro hilo, si hay permiso y no se está leyendo ya. */
    void readHealth(int days) {
        if (reading || !HealthReader.available(this) || !HealthReader.granted(this)) return;
        reading = true;
        new Thread(new HealthJob(this, days)).start();
    }

    /** Muestra la pantalla de permisos de Health Connect. */
    void askHealth() {
        if (HealthReader.available(this)) requestPermissions(HealthReader.PERMISSIONS, REQ_HEALTH);
    }

    /** Respuesta de la persona al permiso de Health Connect. */
    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code != REQ_HEALTH) return;
        if (HealthReader.granted(this)) sendToPage("hcListo", "");
        else sendToPage("hcError", "Sin permiso no puedo leer tu reloj. Puedes darlo en Ajustes, Health Connect.");
    }

    /** El archivo que otra app compartió o abrió con Peldaño; null si no hay. */
    static Uri fileFrom(Intent i) {
        if (i == null) return null;
        if (Intent.ACTION_VIEW.equals(i.getAction())) return i.getData();
        if (Intent.ACTION_SEND.equals(i.getAction())) return (Uri) i.getParcelableExtra(Intent.EXTRA_STREAM);
        return null;
    }

    /** Llegó un archivo compartido con la app ya abierta. */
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

    /** Lectura de Health Connect en su propio hilo. */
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

    /** Ejecuta código en la página desde el hilo de pantalla. */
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

    /** Lee un archivo compartido y se lo pasa a la página en base64. */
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

    /** Nombre del archivo; si la otra app no lo da, el del enlace. */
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

    /** Da acceso al WebView a las clases de abajo. */
    WebView webView() {
        return web;
    }

    /** Guarda a quién avisar y cancela la solicitud anterior, si quedó alguna. */
    void setPendingFilePicker(ValueCallback<Uri[]> cb) {
        if (pendingFilePicker != null) pendingFilePicker.onReceiveValue(null);
        pendingFilePicker = cb;
    }

    /** Abre el selector de archivos de Android. */
    void startFilePicker(boolean many) {
        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        // Los respaldos son .json, pero muchos exploradores de archivos los reportan de otra
        // forma: se acepta cualquiera y la app lo revisa.
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, many);
        startActivityForResult(Intent.createChooser(intent, "Elige el archivo"), REQ_PICK_FILE);
    }

    /** Avisa a la página que no se eligió nada. */
    void cancelFilePicker() {
        if (pendingFilePicker != null) {
            pendingFilePicker.onReceiveValue(null);
            pendingFilePicker = null;
        }
    }

    /** Mantiene la app en su página local y decide qué direcciones puede usar. */
    static class LocalOnlyClient extends WebViewClient {
        private final MainActivity host;

        LocalOnlyClient(MainActivity host) {
            this.host = host;
        }

        /** La página terminó de cargar. */
        @Override
        public void onPageFinished(WebView view, String url) {
            host.onPageReady();
        }

        /** Impide que un enlace saque a la persona de la app. */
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

    /** Abre el selector de archivos que necesita el botón de importar. */
    static class PickerClient extends WebChromeClient {
        private final MainActivity host;

        PickerClient(MainActivity host) {
            this.host = host;
        }

        /** La página pidió elegir uno o varios archivos. */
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
     * El botón de exportar crea el respaldo como una dirección blob:, que las descargas de
     * Android no pueden leer. Se lee dentro de la página y se entrega al puente.
     */
    static class BlobDownloadListener implements DownloadListener {
        private final MainActivity host;

        BlobDownloadListener(MainActivity host) {
            this.host = host;
        }

        /** Solo se atienden descargas creadas por la propia página. */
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

    /** Código que lee una dirección blob: dentro de la página y la devuelve en base64. */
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

    /** Lo que la página puede pedirle a Android, como window.AndroidBridge. */
    public static class Bridge {
        private final MainActivity host;

        Bridge(MainActivity host) {
            this.host = host;
        }

        /** Recibe el respaldo en base64 y lo guarda como archivo. */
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

        /** Pide el permiso de Health Connect. */
        @JavascriptInterface
        public void hcConnect() {
            host.runOnUiThread(new AskHealth(host));
        }

        /** Pide leer los últimos días (entre 1 y 365). */
        @JavascriptInterface
        public void hcRead(int days) {
            host.readHealth(Math.max(1, Math.min(365, days)));
        }

        /** La página no pudo crear el respaldo. */
        @JavascriptInterface
        public void failed() {
            host.toastFromAnyThread("No se pudo generar el respaldo");
        }
    }

    /** Pide el permiso desde el hilo de pantalla. */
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

    /** Muestra un aviso desde el hilo de pantalla; el puente corre en otro. */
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

    /** Muestra un aviso desde cualquier hilo. */
    void toastFromAnyThread(String message) {
        runOnUiThread(new ToastTask(this, message));
    }

    /**
     * Guarda el respaldo donde la persona lo pueda encontrar, sin pedir permiso de
     * almacenamiento: Descargas desde Android 10; antes, la carpeta de la app.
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

    /** Entrega a la página los archivos elegidos, o nada si se canceló. */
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

    /** El botón Atrás regresa una pantalla dentro de la app antes de cerrarla. */
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && web != null && web.canGoBack()) {
            web.goBack();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    /** Conserva la pantalla si Android cierra la app en segundo plano. */
    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (web != null) web.saveState(outState);
    }

    /** Detiene la página mientras la app no se ve. */
    @Override
    protected void onPause() {
        if (web != null) web.onPause();
        super.onPause();
    }

    /** La reanuda al volver. */
    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
        // Cada vez que vuelves a la app se buscan sesiones nuevas del reloj.
        if (pageReady) sendToPage("resume", "");
    }

    /** Libera el WebView al cerrar. */
    @Override
    protected void onDestroy() {
        if (web != null) {
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }

    /** Muestra un aviso breve. */
    void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }
}
