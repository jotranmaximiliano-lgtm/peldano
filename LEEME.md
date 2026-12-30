# Peldaño

App que arma entrenamientos según la meta de cada persona y lleva su registro: fuerza,
cardio, escalada, nutrición y pruebas. Sirve con horario normal o con rol operativo 24×48.
Todo vive en el teléfono y funciona sin internet. La cuenta con PIN es opcional: solo quien
entra y lo autoriza guarda una copia en el servidor de la Coordinación.

## Estructura

```
entrenamiento.html   ← LA FUENTE. La app entera (HTML+CSS+JS). Todo lo demás sale de aquí.
build-pwa.ps1        genera pwa/index.html (le pone <head>, viewport, manifiesto, service worker)
fuentes/OFL.txt      licencia de Instrument Sans (la letra va incrustada en la fuente)
icongen.html         genera los iconos PNG con canvas (solo si cambias el dibujo)

pwa/                 versión web instalable
  index.html         GENERADO por build-pwa.ps1 — no lo edites a mano
  manifest.json      nombre, colores, iconos
  sw.js              funciona sin señal. SUBE CACHE_VERSION al publicar cambios
  icon-*.png         iconos (binarios: si los pierdes, regenéralos con icongen.html)
  LEEME.md           cómo subirla a Netlify/GitHub Pages e instalarla

servidor/            cuentas con PIN (Apps Script)

android/             APK nativo (WebView que empaqueta la app)
  app/src/main/…     manifiesto, MainActivity.java, recursos
  app/src/main/assets/index.html   GENERADO — copia de pwa/index.html
  build-apk.ps1      compila y firma el APK sin Gradle
  peldano.apk        el APK listo para instalar
  LEEME.md           instalación + por qué el build no usa Gradle (¡léelo!)
```

## Cómo leer el código

Todo el código lleva su descripción en español: cada archivo empieza diciendo qué es, y cada
función lleva arriba una línea con lo que hace. `entrenamiento.html` abre su JavaScript con un
resumen de cómo funciona y el orden de las secciones. Los comentarios explican también los
porqués que no se ven en el código; si cambias una función, cambia su descripción.

Archivos que no admiten comentarios:

- `pwa/manifest.json`: nombre, colores e iconos con que el teléfono instala la app.
- `servidor/appsscript.json`: permisos del servidor (hoja, Drive y menú), zona horaria y quién
  puede llamarlo. La puerta es pública porque la entrada la controla el PIN.
- `servidor/.claspignore`: deja fuera de Google las pruebas (`prueba.js`).

## Cómo reconstruir después de tocar entrenamiento.html

```powershell
powershell -ExecutionPolicy Bypass -File build-pwa.ps1
copy pwa\index.html android\app\src\main\assets\index.html
powershell -ExecutionPolicy Bypass -File android\build-apk.ps1
```

## Estado

### Hecho
- Registro: Fuerza (por series, con volumen y fuerza relativa), Cardio (continuo e
  intervalos), Escalada (Boulder V#, Moonboard por agarre/mm/lastre, Deportiva francesa+YDS)
- Nutrición: kcal, macros, reparto por comida
- Perfil: datos generales, histórico de peso corporal, IMC, TMB, gasto energético,
  zonas de FC por Karvonen (bandas ACSM)
- Plan: calendario mensual, perfil bombero 24×48 o civil, varias actividades por día
- Introducción por pasos con secciones que se desbloquean
- Respaldo export/import en JSON

### Hecho también (22-ago-2026)
- **Ciclo de 3 semanas** (opcional desde dic-2026) con ancla de fecha en Plan, resumen en Registro y sugerencia
  de carga por ejercicio. Un solo motor: objetivo × fase del ciclo.
- **Objetivo configurable** en Perfil: fuerza funcional / hipertrofia / resistencia
  muscular. Cambia carga, repeticiones y proximidad al fallo.
- **RIR por serie** (RIR 0 marca «al fallo» solo, porque es lo mismo).

- **Pruebas de forma física**: subpestaña nueva en Registro con 8 pruebas —
  1000 m, Cooper, VAMEVAL, burpee de 3 min, flexiones WFI, sentadillas a peso corporal,
  plancha lateral WFI y curl-up ACSM. El 1000 m ya no calcula VAM (no es válido) y las
  pruebas sin baremo publicado lo dicen en vez de inventarlo.

### Hecho también (24-ago-2026)
- **Pruebas** (subpestaña de Registro): 1000 m, Cooper, VAMEVAL, burpee de 3 min,
  flexiones WFI, sentadillas a peso corporal, plancha lateral WFI y curl-up ACSM.
- **Movilidad** (subpestaña de Registro): el FMS completo, 7 patrones sobre 21, con
  las 3 pruebas de provocación y la movilidad de hombros puntuada por medición.

### Importar de Google Fit (24-ago-2026)
Tarjeta en **Perfil**. Se le pasa la carpeta de Google Takeout ya descomprimida y lee
solo lo que la app sabe usar: sesiones (-> Cardio), peso corporal y FC en reposo.

- Los archivos se reconocen **por su contenido, no por el nombre de carpeta**: Takeout
  traduce esos nombres al idioma de cada cuenta, así que detectar por nombre solo
  funcionaría para quien lo programó. Funciona con el Takeout de cualquier usuario.
- Analiza primero y **enseña qué encontró** antes de tocar nada: cuántas sesiones de
  cada tipo, rango de fechas, peso y FC. El usuario marca qué importar.
- Por defecto solo marca carrera y ciclismo. Caminata, box, yoga y comba crean su
  categoría solo si se marcan. `sleep` y `weightlifting` no tienen equivalente y salen
  deshabilitadas.
- **No duplica**: cada sesión guarda `fitKey` (su startTime) y reimportar la misma
  exportación no añade nada.
- No se leen los .tcx (rutas GPS), ni las muestras cada 15 min, ni la ubicación: son
  el 95 % del peso de la exportación y la app no tiene dónde usarlas.
- `HISTORY_MAX_ROWS` (60) acota las tablas de historial. Importar miles de sesiones
  metía 24 000 nodos en el DOM; los totales y la gráfica siguen usándolas todas.

### Sugerencia de semana ideal (24-ago-2026)
Tarjeta en **Plan**, debajo de "Tu semana ideal". Cuenta en qué día de la semana cae
cada actividad en los últimos 365 días y propone lo que falte en tu plan.

- Cuenta **días de entrenamiento, no sesiones**: dos salidas en bici el mismo día son
  un día, porque la pregunta es qué día entrenas.
- Lee el historial que ya está en la app, venga de Fit o tecleado a mano.
- El botón **solo añade**: nunca borra lo que configuraste. El plan es una intención,
  el historial un hecho, y no tiene por qué mandar el segundo.
- Umbral (>= 3 sesiones y >= 60 % de tu mejor día) etiquetado en la interfaz como
  **convención de la app**: no sale de ninguna literatura. Por eso se enseñan los
  conteos crudos.
- No opina si hay menos de 10 sesiones en la ventana, ni con historial más viejo de
  un año.

### Reestructura: Perfil y Guía (24-ago-2026)

**Las pruebas se mudaron a Perfil.** Registro vuelve a ser Fuerza / Cardio / Escalada, y
Perfil gana su propia subnavegación: **Datos / Pruebas / Movilidad**. El motivo no es
estético: el taller de escalada de 2021 que dio origen a estas listas dice "anotar los
resultados obtenidos de estas pruebas en su **documento personal**", y ese documento es
la hoja *Datos generales* que se convirtió en Perfil. Las dos baterías (forma física y
FMS) son datos generales, no registro del día a día.

**La Guía es ahora un mini-curso.** Nueve capítulos desplegables, cada uno con sus
fuentes al pie:

1. El cuerpo que se mueve — esquema corporal y propiocepción
2. Las dos memorias — aprendizaje motor vs. memoria muscular celular
3. De qué está hecho el músculo — fibras I / IIa / IIx y su plasticidad
4. Fuerza, resistencia y lo que hay en medio — el continuo y sus límites
5. Cardio y zonas de esfuerzo — por qué ACSM y no Z1–Z5
6. Cómo lee la app tus números — 1RM, volumen, fuerza relativa, RIR
7. Tu ciclo de 3 semanas — nombre correcto y evidencia con reservas
8. Las pruebas y sus límites — WFI, FMS, baremos
9. Lo que esta app no te va a inventar

La estructura de sesión (las 4 fases) sigue arriba del todo, sin cambios.

**Notas recortadas.** Las secciones conservan una línea corta con un enlace a la Guía.
Se recortaron, no se borraron: una advertencia sirve donde se usa, no escondida en otra
pantalla. Los avisos operativos (qué no importa el lector de Fit, el aviso por prueba)
se quedaron enteros porque no son teoría.

Dos criterios de honestidad nuevos, verificados antes de escribirlos:
- **«Esquema corporal» sí, «inteligencia espacial» con reserva.** El primero es un
  concepto sólido construido sobre propiocepción; la teoría de inteligencias múltiples
  de Gardner está clasificada como **neuromito** en la literatura reciente.
- **Memoria muscular: dos cosas distintas.** Aprendizaje motor (el gesto) y permanencia
  mionuclear (recuperar masa). La segunda tiene evidencia en humanos de 2024 pero el
  mecanismo sigue en discusión, y así se dice.

### Pasada de UX/UI (24-ago-2026)

**Dos defectos reales, encontrados midiendo el DOM (no a ojo).**

1. **La regla CSS de los campos estaba muerta.** El selector era
   `input[type="number" inputmode="decimal"]`, que es **inválido**: no se pueden poner
   dos condiciones de atributo en un mismo corchete. Un selector inválido invalida la
   regla ENTERA, así que ningún campo de texto, fecha, número ni desplegable recibía
   los estilos: se veían con la apariencia por defecto del navegador, sin radio, sin
   fuente mono, con fondo gris del sistema y midiendo 27px en vez de los 44 de altura
   mínima. Verificado en el CSSOM antes y después.
2. **Contraste.** Había cuatro sitios con `#fff` fijo sobre fondos de acento, ignorando
   el token `--accent-ink` que ya existía justo para eso (en tema oscuro el acento es
   naranja claro: daba 2.79:1). Se añadió además `inkOn()`, que elige tinta clara u
   oscura por luminancia relativa para colores arbitrarios — los 8 colores de actividad
   y las 5 etiquetas de zona de FC estaban entre 2.72 y 3.68:1.
   **Cuidado con el umbral:** el punto donde blanco y negro empatan es L = 0.179, de
   resolver `(L+0.05)/0.05 = 1.05/(L+0.05)`. Con 0.35 seguía eligiendo mal.

**Escala tipográfica.** Había NUEVE tamaños distintos entre 0.60 y 0.74rem — deriva, no
escala. Colapsados en dos tokens, `--fs-xs` (12px, el suelo) y `--fs-sm` (13px). 37
declaraciones normalizadas. Las etiquetas de los ejes de las gráficas pasaron de 8 a 10px.

**Calendario.** `.cal-day` tenía `aspect-ratio: 1/1` junto a `min-height: 44px`, lo que
obliga a 44px de ANCHO: 7 celdas + huecos = 326px, que no caben en los 309 de un
teléfono de 375. Desbordaba desde antes de esta pasada. Se quitó el aspect-ratio.

**Densidad del Plan.** "Tu semana ideal" son 7 días × 8 actividades = 56 botones y
ocupaba **1415px, el 42 % de la pantalla entera**. Ahora se pliega (`planWeekOpen`,
arranca cerrada) mostrando un resumen de la semana de un vistazo: `L🚴 M🏋️ M🚴 J🏋️ V·
S🧗🏃 D🚴`, con corte a 3 iconos y "+N". El Plan pasó de **4.0 a 2.6 pantallas**.

Estado final medido: **cero fallos de contraste**, cero desbordes, alturas de vista
entre 2.2 y 3.0 pantallas, consola limpia.

### Navegación: la app abre en el día (24-ago-2026)

**El problema.** La app aterrizaba en `registro` — una lista de cinco ejercicios — y lo
que tocaba hoy era el **sexto bloque** del Plan, enterrado bajo tres tarjetas de
configuración que se tocan una vez al año (jornada, semana ideal, historial).

**Lo que se hizo.**
- Nueva `renderTodayCard()`: fecha, estado del día (guardia de 24 h / jornada laboral),
  semana del ciclo con su carga y RIR, marca de "ya registraste algo hoy", y botones
  directos a registrar lo planeado con la fecha ya puesta. Va **primera**.
- Jornada, ciclo y semana ideal se movieron a un contenedor `.plan-settings` plegado
  (`planSettingsOpen`, arranca cerrado) tras un botón "Ajustes del plan".
- Si es bombero y **no** hay fecha de guardia marcada, los ajustes se abren solos: sin
  ancla no hay calendario ni tarjeta de hoy que pintar, y dejar al usuario buscando
  dónde se configura sería peor.
- La app abre en `entrenamientos` y la pestaña pasa de "Plan" a **"Hoy"**, que es lo
  que muestra.

**Resultado medido.** El Plan pasó de **2.6 a 1.4 pantallas** (y de 4.0 antes de la
pasada de UX). Con los ajustes abiertos, 2.3. Las cinco vistas quedan entre 2.1 y 2.8
pantallas, sin fallos de contraste, sin desbordes y sin texto por debajo de 12 px.

El texto se adapta al estado: en guardia dice "Estaba planeado:" en vez de "Qué toca:",
porque en un turno de 24 h no se entrena y presentarlo como pendiente sería mentir.

### Entrenamientos según la meta de cada persona (24-dic-2026)

**El problema.** La app traía de fábrica la configuración de una sola persona: meta
"fuerza funcional", jornada de bombero, semana con bici, fuerza y escalada, 2987 kcal y
textos de la Guía escritos para un bombero escalador. Y la meta solo cambiaba el %1RM y
el RIR: nunca armaba una sesión.

**Lo que hay ahora.**
- **Nada viene elegido.** Meta, jornada, semana y kcal arrancan vacías. Las kcal salen
  del gasto estimado de cada quien.
- **Siete metas**: fuerza funcional, ganar músculo, resistencia muscular, correr o rodar,
  escalar, perder grasa, salud. Más un campo libre "con tus palabras", que solo se muestra.
- **Generador de sesiones**: meta + días + minutos + equipo + experiencia + actividades
  -> sesiones con ejercicios, series, reps, RIR, descanso y kilos si hay 1RM.
- **El plan no se guarda, se calcula** (`planSequence`, `buildSession`). Lo guardado son
  las respuestas (`state.training.setup`). Cambiar una recalcula todo.
- **Operativo 24×48: calendario de 3 semanas.** Un turno cada 3 días contra semanas de 7
  se repite cada 21 días, así que el personal operativo no elige días de la semana: marca
  sus días sobre las 3 semanas de su rol, con fechas reales y los turnos bloqueados
  (`setup.rolDays`, posiciones 0-20 contadas desde un lunes fijo, `rolOffset`).
- **Prefiere lo que ya registras** y permite cambiar cada ejercicio por otro equivalente.
- **Compara y lo dice**: minutos de cardio contra la OMS y series contra el ACSM, aunque
  no alcancen.
- El **ciclo de 3 semanas es opcional**; sin él se usa la fase `base` de la meta.
- **Modo manual**: quien tenía su semana armada la conserva hasta que cree un plan.

Probado con 20 448 combinaciones de respuestas: sin errores, ninguna sesión con menos de
3 ejercicios y como mucho 5 min por encima del tiempo pedido.

- **Peso muerto y sentadillas usan la tabla general de repeticiones**, no la de la prensa
  de pierna: 3–7 en fuerza y 7–14 en ganar músculo (antes 3–11 y 11–18).

### Rehecha alrededor de una semana real (24-dic-2026)

Se probó viviendo la semana de un bombero del T1: bici al trabajo, entrenar en base, correr
al salir, boulder el sábado, día económico el domingo, box fijo los lunes.

- **Navegación**: Hoy · Plan · **+** · Progreso · Perfil. Sin secciones bloqueadas. El botón
  Atrás del teléfono regresa una pantalla (`pushNav`, `popstate`).
- **Una sola puerta para registrar** (`openLogMenu`, `openLog`): 10 actividades. Carrera, bici
  y caminata van a `state.cardio`; lo demás a `state.activities`. **Atajos** de un toque
  (`state.shortcuts`). Boulder por color (sin convertir a grado) o por grado V.
- **Varias metas** (`state.training.goals`, en orden de prioridad) y meta nueva de condición
  bomberil. `mergedSequence` da a cada meta al menos una sesión de lo suyo si hay días.
- **Actividades fijas** (`setup.fixed`) y **excepciones de turno** (`workCycle.exceptions`):
  día económico, vacaciones, permiso, cubrir turno. El rol no se mueve.
- **Sueño y guardias** (`readiness`, `sessionFor`): lo pesado va al día de salida, la víspera
  va controlada y con menos de 5–6 h se aligera o se descansa. Fuentes en la Guía.
- **Reloj y otras apps** (`reloj.js` dentro de la fuente): ZIP (también el cifrado de Xiaomi),
  TCX, GPX, FIT, CSV, export.xml de Apple y JSON de Google Fit. Una salida grabada con Google
  Fit y con el reloj se junta en una: distancia de Fit, pulso del reloj (`sameOuting`).
  Probado con un Takeout real de 9 051 archivos: 23 s, 3 877 salidas. Los formatos de Xiaomi,
  Garmin, Strava, FIT y Apple se probaron con archivos fabricados, no con exportaciones reales.
- **Health Connect** (solo APK, Android 14+): `HealthReader.java`, solo lectura.
- **Si los datos no se pueden leer, no se pisan**: se aparta una copia (`:sin-leer`).

### Cuentas

`servidor/` es un Apps Script para una hoja del Drive de la Coordinación: entrada con número de
empleado o plaza y PIN de 6 números. `node servidor/prueba.js` lo prueba sin Google, con
personas inventadas. **El personal nunca va en este repositorio**: vive en la pestaña
`Personal` de la hoja «Peldaño servidor», que es privada. Altas y bajas se hacen ahí a mano
(`activo` = no quita el acceso). El menú **Peldaño** de la hoja reinicia un PIN olvidado y
actualiza el resumen de grupo.

Para actualizar el servidor, desde `servidor/`: `npx @google/clasp@3.4.1 push` y después
`create-deployment -i <id de la publicación>`; sin `-i` cambia la dirección y los teléfonos
se quedan en la anterior. La app usa `SERVER_URL`; vacío, "Mi cuenta" no aparece.

### Rediseño visual (26-dic-2026)

Solo cambia cómo se ve y se recorre: los cálculos, los textos de la Guía y el formato de los
datos son los mismos (11 recorridos comparados con la versión anterior guardan lo mismo).

- **Naranja = se toca o está elegido.** Números y títulos van en tinta.
- **El turno de 24 h es un bloque oscuro** (`--shift`) en la semana, el calendario y el selector
  de días. El rojo queda para errores y dolor.
- **Una letra**, Instrument Sans, incrustada en el CSS: la app sigue sin pedir nada a la red.
- **Un juego de iconos** (`ICONS`, `ico()`), de línea y de un color. No usar emojis: cada
  teléfono los dibuja distinto.
- **Hoy**: la fecha y el tipo de día están en el encabezado; la sesión va primero. Cada ejercicio
  es una fila y se abre solo el que sigue (`openExSlot`).
- **Calendario**: iconos de lo que toca en vez de puntos de color sin leyenda.
- **Gráficas**: colores `--s1`…`--s8`, validados para daltonismo en claro y oscuro; fechas en el
  eje y texto a 12 px reales (antes quedaba en unos 6).
- **Pantalla ancha**: las pestañas pasan a la izquierda desde 900 px.

### Ajustes con evidencia (30-dic-2026)

Los estudios, con enlace y confianza, están en [EVIDENCIA.md](EVIDENCIA.md).

- **Peso** (`loadFor`): manda la última sesión completa y el 1RM queda de respaldo. Al llegar al
  tope de repeticiones con el margen pedido, propone 2–10 % más. Las sesiones de víspera o mala
  noche no cuentan como referencia (`lastFullEntry`). Con el ciclo de 3 semanas sigue el %1RM.
- **Correr** (`runCap`): ninguna carrera pasa de 10 % más que la más larga de 30 días. Sin carreras
  anotadas empieza en 20 min. Los intervalos esperan a que aguantes lo que duran. En bici no aplica.
- **Escalada** (`setup.climbLevel`): las suspensiones de dedos dependen de cuánto llevas escalando.
  Sin respuesta no salen, y el plan lo avisa.
- **Guía**: fuera la frase de abdominales y pierna, que no tenía respaldo; enfriamiento opcional.

### Dónde vive
- **GitHub**: `jotranmaximiliano-lgtm/peldano`. Cada push a `main` publica `pwa/` en
  https://jotranmaximiliano-lgtm.github.io/peldano/ (`.github/workflows/pages.yml`).
  Antes de subir: `build-pwa.ps1` y sumar 1 a `CACHE_VERSION` en `pwa/sw.js`.
- **Es un repositorio público**: el `.gitignore` deja fuera datos personales y de salud,
  notas de trabajo y el APK.






### Arreglado (22-ago-2026)
Las sesiones de fuerza sin "al fallo" guardan `rmKg: null` a propósito. La gráfica
combinada leía ese valor sin comprobarlo y rompía el SVG entero con `NaN` — no solo la
serie afectada. Ahora todo lo que dibuja o compara 1RM pasa por `rmHistory()`: esas
sesiones no aportan punto a la curva, conservan su volumen, y cuando un ejercicio no
tiene ninguna sesión al fallo la app lo dice en vez de dejar una gráfica vacía.

## Decisiones tomadas (para no rediscutirlas)

- **1RM: una fórmula por ejercicio, nunca un promedio.** Promediar fórmulas no tiene
  respaldo en la literatura. Asignadas: O'Conner (banco, hombro), Wathen (sentadilla),
  Lombardi (dominadas), Epley (peso muerto). En peso muerto ninguna estima bien y la
  app lo advierte.
- **Todas las fórmulas de 1RM asumen serie al fallo.** Sin ese flag no se guarda 1RM.
- **Zonas de FC: bandas del ACSM**, no el modelo popular Z1–Z5 (que no tiene respaldo
  institucional). Con FC en reposo usa Karvonen; sin ella, %FCmáx. Los porcentajes de
  una y otra NO son intercambiables: dependen de la FC en reposo de cada quien.
- **FMS: no pintar semáforo rojo en ≤14.** Ese umbral sale de un estudio de 46
  jugadores de NFL (2007) y en 581 bomberos de Denver NO predijo lesiones. Sirve para
  seguir tu propia evolución y las banderas de dolor, no como filtro apto/no apto.
- **Fuerza relativa (1RM ÷ peso corporal) es la métrica principal** para este perfil:
  subir masa sin subir fuerza es pérdida neta cargando equipo o escalando.
- **Volumen (Σ reps × peso)** solo compara sesiones parecidas. No sirve para comparar
  un bloque de fuerza contra uno de resistencia: el de resistencia siempre "gana".
