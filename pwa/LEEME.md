# Peldaño — instalar en Android

Esta carpeta es la app completa. Son archivos estáticos: no necesita servidor propio,
ni base de datos, ni cuenta. Tus datos se guardan **solo en tu teléfono**.

```
index.html               la app entera (HTML + CSS + JS en un archivo)
manifest.json            nombre, colores e iconos para que Android la trate como app
sw.js                    service worker: hace que abra sin señal
icon-192.png             icono
icon-512.png             icono grande
icon-maskable-512.png    icono recortable (Android lo adapta a su forma)
```

## Por qué hace falta subirla a algún lado

Android solo ofrece **«Instalar aplicación»** si la página se sirve por **HTTPS**.
Abrir el `index.html` desde el almacenamiento del teléfono (`file://`) funciona,
pero se queda como una pestaña del navegador: sin icono propio y sin modo sin conexión.

Cualquiera de estas tres opciones es gratuita y no requiere instalar nada:

### Opción A — Netlify Drop (la más rápida, ~1 minuto)

1. Entra a <https://app.netlify.com/drop> desde la computadora.
2. Arrastra **la carpeta `pwa` completa** a la página.
3. Te da una dirección tipo `https://algo-random.netlify.app`.
4. Abre esa dirección en Chrome en tu celular.

### Opción B — GitHub Pages (si quieres una dirección estable)

1. Crea un repositorio en GitHub y sube los archivos de esta carpeta a la raíz.
2. En *Settings → Pages*, elige la rama `main` y la carpeta `/ (root)`.
3. Espera un minuto: queda en `https://tu-usuario.github.io/tu-repo/`.

### Opción C — Cloudflare Pages

Igual que Netlify: *Create project → Direct Upload* y arrastra la carpeta.

## Instalar en el celular

1. Abre la dirección en **Chrome** en Android.
2. Menú **⋮** → **Añadir a la pantalla principal** / **Instalar aplicación**.
3. Confirma. Aparece el icono de la montaña en tu lanzador.

Ábrela desde ese icono: se ve a pantalla completa, sin barra de direcciones,
y funciona sin señal (el gimnasio, el rocódromo, la estación).

## Actualizar la app más adelante

1. Vuelve a generar `index.html` con `build-pwa.ps1` (está en la carpeta de arriba).
2. Abre `sw.js` y sube el número de versión:
   `var CACHE_VERSION = "peldano-v1";` → `"peldano-v2"`.
   Sin ese cambio, los teléfonos que ya la instalaron seguirán viendo la versión vieja.
3. Vuelve a subir la carpeta al mismo lugar.

## Tus datos

- Viven en el `localStorage` del navegador de ese teléfono. No se suben a ningún servidor.
- **Respáldalos**: el botón **↓** en la esquina superior derecha descarga un `.json`
  con todo. El botón **↑** lo vuelve a cargar.
- Desinstalar la app o borrar los datos de Chrome **borra tus registros**. Exporta antes.
- Si cambias de teléfono: exporta en el viejo, instala en el nuevo, importa.
