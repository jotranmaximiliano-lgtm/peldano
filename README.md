# Peldaño

App que arma entrenamientos según la meta de cada persona y lleva su registro: fuerza, cardio, escalada, nutrición y pruebas físicas. Sirve con horario normal o con rol operativo 24×48.

**Abrirla o instalarla:** https://jotranmaximiliano-lgtm.github.io/peldano/

- **iPhone (Safari):** botón Compartir › *Agregar a inicio*.
- **Android (Chrome):** menú ⋮ › *Instalar app*. También se puede armar un APK (`android/`).

## Qué hace

- Admite varias metas a la vez y reparte los días entre ellas.
- Pregunta los días, el tiempo, el equipo y la experiencia, y con eso arma las sesiones.
- Con rol 24×48, los días se eligen sobre un calendario de 3 semanas con los turnos bloqueados.
- Ajusta las sesiones según lo que dormiste y tu próxima guardia.
- Trae entrenamientos de relojes y otras apps: por Health Connect en Android, o por archivo.
- Cada número lleva su fuente en la Guía, y lo que es criterio de la app se dice.

## Privacidad

Los datos de cada persona se quedan en su dispositivo. La cuenta con PIN es opcional, y solo quien lo autoriza guarda una copia en el servidor de la Coordinación. Este repositorio no guarda datos personales ni claves.

El plan no conoce lesiones ni sustituye a un profesional de la salud.

## Cómo está hecha

HTML, CSS y JavaScript sin librerías, en un solo archivo: `entrenamiento.html`. Estructura, decisiones y cómo reconstruirla: [LEEME.md](LEEME.md).
