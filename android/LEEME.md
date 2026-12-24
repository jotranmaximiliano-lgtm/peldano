# Peldaño — app de Android

`peldano.apk` es la aplicación lista para instalar. Ya está construida y firmada.

## Instalar en tu celular

1. Copia `peldano.apk` al teléfono (cable USB, Drive, o WhatsApp a ti mismo).
2. Ábrelo desde el explorador de archivos del teléfono.
3. Android pedirá permitir **«instalar apps de esta fuente»** — es normal:
   la app no viene de Play Store, está firmada con una llave de depuración.
4. Aparece el icono de la montaña en tu lanzador.

O por cable, con la depuración USB activada:

```bash
adb install -r peldano.apk
```

## Qué hace y qué no

- **Todo vive dentro del APK.** Internet se usa solo para «Mi cuenta», y el APK rechaza
  cualquier dirección que no sea la de ese servidor. No pide almacenamiento ni ubicación.
- **Solo pide leer Health Connect** (Android 14 o más), y únicamente si tocas «Conectar mi
  reloj». No escribe ni borra nada ahí.
- **Recibe archivos** compartidos desde otras apps (TCX, GPX, FIT, ZIP).
- **Funciona sin señal**, siempre, porque nada se descarga.
- Tus registros se guardan en el almacenamiento privado de la app, en tu teléfono.

## Respaldos

- El botón **↓** guarda un `.json` en tu carpeta **Descargas**.
- El botón **↑** abre el selector de archivos para volver a cargarlo.
- **Desinstalar la app borra tus registros.** Exporta antes de desinstalar
  o de cambiar de teléfono.

## Reconstruir el APK

Si cambias la app web, vuelve a generar el HTML y reconstruye:

```bash
powershell -ExecutionPolicy Bypass -File ..\build-pwa.ps1
```

Copia `..\pwa\index.html` a `app\src\main\assets\index.html` y luego:

```bash
powershell -ExecutionPolicy Bypass -File build-apk.ps1
```

### Por qué el build no usa Gradle

En esta máquina, Android Studio trae un **JDK 25**, y ni el Gradle 8.6 ni el
AGP 8.4 que están en caché lo soportan todavía: el build de Studio falla antes
de empezar. `build-apk.ps1` usa directamente las herramientas del SDK
(aapt2 → javac → d8 → zipalign → apksigner), que sí funcionan con ese JDK y
no necesitan descargar nada.

Dos detalles del mismo problema, por si tocas el código:

- `d8.bat` y `apksigner.bat` lanzan el `java` del PATH, que aquí es un **JRE 8**
  viejo de Oracle y no puede cargarlas. El script invoca los `.jar` con el JDK
  de Android Studio.
- También truena con clases que implementan interfaces genéricas (métodos puente):
  ver `HealthReader.Waiter`.
- El `d8` de build-tools 34 **truena** con las clases anónimas y lambdas que
  emite el JDK 25. Por eso `MainActivity.java` usa clases nombradas en vez de
  lambdas: es feo, pero es lo que compila.

## Estructura

```
app/src/main/
  AndroidManifest.xml     solo lectura de Health Connect; una sola Activity
  java/.../HealthReader.java   lee entrenamientos, sueño, peso y pulso
  java/.../MainActivity.java   el WebView y los puentes de respaldo
  assets/index.html       la app web completa
  res/                    icono adaptativo, tema oscuro, textos
build-apk.ps1             construye y firma el APK
```
