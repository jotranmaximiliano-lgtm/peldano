/* Peldaño: service worker (lo que permite abrir la app sin señal).
 *
 * Guarda una copia de los archivos de la app en el teléfono, para que abra al instante
 * y funcione en el sótano de una estación o en la montaña. Los datos de entrenamiento
 * nunca pasan por aquí: viven en localStorage, en el dispositivo.
 *
 * Sube CACHE_VERSION cada vez que publiques un index.html nuevo; si no, quien ya la
 * instaló puede seguir viendo la copia anterior.
 */
var CACHE_VERSION = "peldano-v13";
// Archivos que forman la app completa.
var SHELL = [
  "./",
  "./index.html",
  "./manifest.json",
  "./icon-192.png",
  "./icon-512.png",
  "./icon-maskable-512.png"
];

// Al instalarse: guarda la copia y entra en uso sin esperar a que se cierre la app.
self.addEventListener("install", function (event) {
  event.waitUntil(
    caches.open(CACHE_VERSION).then(function (cache) {
      return cache.addAll(SHELL);
    }).then(function () {
      return self.skipWaiting();
    })
  );
});

// Al activarse: borra las copias de versiones anteriores.
self.addEventListener("activate", function (event) {
  event.waitUntil(
    caches.keys().then(function (keys) {
      return Promise.all(keys.map(function (k) {
        return k === CACHE_VERSION ? null : caches.delete(k);
      }));
    }).then(function () {
      return self.clients.claim();
    })
  );
});

// Cada vez que la app pide un archivo. Lo que no es de este sitio (como el servidor de
// cuentas) pasa de largo y nunca se guarda.
self.addEventListener("fetch", function (event) {
  var req = event.request;
  if (req.method !== "GET") return;

  var url = new URL(req.url);
  if (url.origin !== self.location.origin) return;

  // Al abrir la app: con señal, la versión publicada; sin señal, la copia guardada.
  if (req.mode === "navigate") {
    event.respondWith(
      fetch(req).then(function (res) {
        var copy = res.clone();
        caches.open(CACHE_VERSION).then(function (c) { c.put("./index.html", copy); });
        return res;
      }).catch(function () {
        return caches.match("./index.html").then(function (hit) {
          return hit || caches.match("./");
        });
      })
    );
    return;
  }

  // Iconos y manifiesto: primero la copia; si falta, se descarga y se guarda.
  event.respondWith(
    caches.match(req).then(function (hit) {
      if (hit) return hit;
      return fetch(req).then(function (res) {
        if (res && res.status === 200 && res.type === "basic") {
          var copy = res.clone();
          caches.open(CACHE_VERSION).then(function (c) { c.put(req, copy); });
        }
        return res;
      });
    })
  );
});
