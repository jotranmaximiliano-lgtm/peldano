/**
 * Peldaño · Servidor de cuentas (Google Apps Script ligado a una hoja de cálculo).
 *
 * Qué guarda y qué no:
 *   - Personal: plaza, nombre, turno. Se pega a mano en la hoja; NO vive en este repositorio.
 *   - Cuentas: el PIN solo como PBKDF2 con sal. Nadie lo puede leer, ni quien administra.
 *   - Respaldos: los datos de cada quien, SOLO si lo acepta. Un archivo por persona en una
 *     carpeta privada de Drive.
 *   - Promedios semanales, SOLO si lo acepta, para un resumen de grupo de 5 personas o más.
 *
 * La app manda todo por POST como texto plano: { accion, token?, datos? }
 * y recibe { ok: true, datos } o { ok: false, error: { codigo, mensaje } }.
 */

/** Límites y tiempos del servidor. */
const CONFIG = Object.freeze({
  ITERACIONES: 2000, // vueltas de PBKDF2 al guardar un PIN
  INTENTOS: 5, // PIN equivocados antes de bloquear la cuenta
  BLOQUEO_MS: 15 * 60 * 1000, // cuánto dura el bloqueo
  SESION_MS: 90 * 24 * 60 * 60 * 1000, // el teléfono es personal: 90 días
  POR_MINUTO: 10, // entradas o altas por número de empleado
  MAX_RESPALDO: 3000000, // letras
  MINIMO_GRUPO: 5, // con menos personas no hay resumen: se adivinaría de quién es
  PRIMER_TURNO: '2023-11-07' // se cambia con la propiedad PRIMER_TURNO: un día que trabajó el 1er turno
});
/** Pestañas de la hoja y sus columnas, en orden. */
const TABLAS = Object.freeze({
  Personal: ['plaza', 'nombre', 'turno', 'activo'],
  Cuentas: ['plaza', 'hash', 'sal', 'iteraciones', 'intentos', 'bloqueado_hasta', 'version', 'respaldo', 'resumen', 'archivo', 'revision', 'creada', 'ultimo'],
  Promedios: ['plaza', 'semana', 'sesiones', 'minutos', 'sueno', 'sueno_guardia'],
  Resumen: ['semana', 'personas', 'sesiones', 'minutos', 'sueno', 'sueno_guardia']
});
/** Lo que la app puede pedir. `publica` = no necesita haber entrado. */
const ACCIONES = Object.freeze({
  entrar: { publica: true, fn: entrar },
  crearPin: { publica: true, fn: crearPin },
  perfil: { fn: perfil },
  consentir: { fn: consentir },
  guardar: { fn: guardar },
  leer: { fn: leer },
  promedios: { fn: promedios },
  cambiarPin: { fn: cambiarPin },
  salir: { fn: salir },
  borrarTodo: { fn: borrarTodo }
});

// Crea un error que la app sabe mostrar: un código y un mensaje para la persona.
function falla(codigo, mensaje) { const e = new Error(mensaje); e.codigo = codigo; return e; }

// Puerta de entrada: recibe la petición de la app y contesta en JSON.
function doPost(e) {
  return ContentService.createTextOutput(JSON.stringify(atender(e && e.postData ? e.postData.contents : '')))
    .setMimeType(ContentService.MimeType.JSON);
}
// Al abrir la dirección en un navegador solo dice que el servidor existe.
function doGet() {
  return ContentService.createTextOutput(JSON.stringify({ ok: true, datos: { servidor: 'Peldaño' } })).setMimeType(ContentService.MimeType.JSON);
}
// Revisa la petición, comprueba la sesión y ejecuta la acción. Atiende de una en una
// para que dos teléfonos no escriban el mismo renglón a la vez.
function atender(cuerpo) {
  const candado = LockService.getScriptLock();
  try {
    if (String(cuerpo).length > CONFIG.MAX_RESPALDO + 5000) throw falla('datos', 'Son demasiados datos.');
    let p;
    try { p = JSON.parse(cuerpo); } catch (err) { throw falla('datos', 'Petición mal formada.'); }
    const a = p && Object.prototype.hasOwnProperty.call(ACCIONES, p.accion) && ACCIONES[p.accion];
    if (!a) throw falla('datos', 'Acción desconocida.');
    if (!PropertiesService.getScriptProperties().getProperty('LISTO')) throw falla('sinPreparar', 'La base todavía no está lista. Avisa a quien administra Peldaño.');
    const d = p.datos && typeof p.datos === 'object' ? p.datos : {};
    candado.waitLock(20000);
    const r = a.publica ? a.fn(d) : a.fn(deSesion(p.token), d);
    SpreadsheetApp.flush();
    return { ok: true, datos: r };
  } catch (err) {
    if (err && err.codigo) return { ok: false, error: { codigo: err.codigo, mensaje: err.message } };
    console.error(err && err.stack || err); // el detalle se queda en el registro del servidor
    return { ok: false, error: { codigo: 'servidor', mensaje: 'El servidor no pudo contestar. Intenta otra vez.' } };
  } finally {
    try { candado.releaseLock(); } catch (err) { /* no se había tomado */ }
  }
}

/* ------------------------ Puesta en marcha ------------------------ */
/**
 * Deja un archivo o carpeta visible solo para su dueño, y lo comprueba. En la cuenta
 * institucional todo nace visible para quien tenga el enlace en el Municipio.
 */
function hacerPrivado(x) {
  x.setSharing(DriveApp.Access.PRIVATE, DriveApp.Permission.VIEW);
  if (x.getSharingAccess() !== DriveApp.Access.PRIVATE) throw new Error('Drive no permitió dejarlo privado; no se guardó nada.');
  return x;
}
/** Menú «Preparar». Primero la privacidad: si la hoja no se puede cerrar, el servidor no atiende. Repetirlo no borra nada. */
function preparar() {
  const p = PropertiesService.getScriptProperties();
  p.deleteProperty('LISTO');
  hacerPrivado(DriveApp.getFileById(SpreadsheetApp.getActiveSpreadsheet().getId()));
  hacerPrivado(carpeta());
  Object.keys(TABLAS).forEach(hoja);
  secreto();
  p.setProperty('LISTO', 'si');
  return 'Listo: la hoja es privada y el servidor ya puede atender.';
}

/* ---------------------------- Hoja ---------------------------- */
// Devuelve la pestaña; si no existe, la crea con sus encabezados.
function hoja(tabla) {
  const libro = SpreadsheetApp.getActiveSpreadsheet();
  let h = libro.getSheetByName(tabla);
  if (!h) {
    h = libro.insertSheet(tabla);
    h.getRange(1, 1, 1, TABLAS[tabla].length).setValues([TABLAS[tabla]]);
    h.setFrozenRows(1);
  }
  return h;
}
// Lee una pestaña como lista de objetos. `_fila` recuerda en qué renglón está cada uno.
function filas(tabla) {
  const h = hoja(tabla), n = h.getLastRow() - 1, col = TABLAS[tabla];
  if (n < 1) return [];
  return h.getRange(2, 1, n, col.length).getValues().map((v, i) => {
    const o = { _fila: i + 2 };
    col.forEach((c, j) => { o[c] = v[j]; });
    return o;
  });
}
// El renglón de una persona en una pestaña, o null.
const buscar = (tabla, plaza) => filas(tabla).find(f => String(f.plaza).trim() === plaza) || null;
// Escribe un renglón completo, como texto para no perder ceros a la izquierda.
function escribir(tabla, fila) {
  const col = TABLAS[tabla], h = hoja(tabla), v = [col.map(c => fila[c] === undefined ? '' : fila[c])];
  if (!fila._fila) fila._fila = h.getLastRow() + 1;
  h.getRange(fila._fila, 1, 1, col.length).setNumberFormat('@').setValues(v);
}

/* -------------------------- Seguridad -------------------------- */
// Conversiones y firma que usan el PIN y la sesión.
const bytes = t => Utilities.newBlob(String(t)).getBytes();
const b64 = b => Utilities.base64EncodeWebSafe(b);
const hmac = (m, k) => Utilities.computeHmacSha256Signature(m, k);
// 32 bytes al azar.
function azar() { return Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, Utilities.getUuid() + Utilities.getUuid()); }
// Convierte el PIN en una huella que no se puede revertir. Repetirla muchas veces
// hace lento probar PIN a ciegas.
function pbkdf2(pin, sal, vueltas) {
  const p = bytes(pin);
  let u = hmac(sal.concat([0, 0, 0, 1]), p);
  const r = u.slice();
  for (let i = 1; i < vueltas; i++) { u = hmac(u, p); for (let j = 0; j < r.length; j++) r[j] ^= u[j]; }
  return b64(r);
}
/** Compara tardando lo mismo coincidan o no. */
function iguales(a, b) {
  a = String(a); b = String(b);
  let d = a.length ^ b.length;
  for (let i = 0; i < Math.max(a.length, b.length); i++) d |= (a.charCodeAt(i) || 0) ^ (b.charCodeAt(i) || 0);
  return d === 0;
}
// La llave con que se firman las sesiones. Se crea una vez y no sale del servidor.
function secreto() {
  const p = PropertiesService.getScriptProperties();
  let s = p.getProperty('SECRETO');
  if (!s) { s = b64(azar()); p.setProperty('SECRETO', s); }
  return Utilities.base64DecodeWebSafe(s);
}
// Frena a quien intenta muchas veces en el mismo minuto.
function limitar(accion, plaza) {
  const c = CacheService.getScriptCache(), k = [accion, plaza, Math.floor(Date.now() / 60000)].join(':');
  const n = Number(c.get(k) || 0) + 1;
  c.put(k, String(n), 120);
  if (n > CONFIG.POR_MINUTO) throw falla('limite', 'Demasiados intentos. Espera un minuto.');
}
// Crea el pase firmado que guarda el teléfono: de quién es, su versión y cuándo vence.
function sesion(c) {
  const cuerpo = b64(bytes(JSON.stringify({ p: String(c.plaza), v: Number(c.version) || 0, e: Date.now() + CONFIG.SESION_MS })));
  return cuerpo + '.' + b64(hmac(bytes(cuerpo), secreto()));
}
// Comprueba el pase y devuelve la cuenta. Deja de servir si venció, si se cerró la
// sesión o si la persona ya no está activa.
function deSesion(token) {
  const mala = falla('sesion', 'Tu sesión terminó. Entra otra vez.');
  const [cuerpo, firma] = String(token || '').split('.');
  if (!firma || !iguales(firma, b64(hmac(bytes(cuerpo), secreto())))) throw mala;
  let d;
  try { d = JSON.parse(Utilities.newBlob(Utilities.base64DecodeWebSafe(cuerpo)).getDataAsString()); } catch (e) { throw mala; }
  const c = d.e > Date.now() && buscar('Cuentas', d.p);
  if (!c || (Number(c.version) || 0) !== d.v) throw mala;
  personaDe(d.p);
  return c;
}

/* --------------------------- Cuentas --------------------------- */
// Texto en minúsculas y sin acentos, para comparar nombres.
const plano = t => String(t || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase().trim();
// Lee el número de empleado o plaza y revisa que tenga forma de número.
function plazaDe(d) {
  const p = String(d.plaza || '').trim();
  if (!/^\d{3,8}$/.test(p)) throw falla('plaza', 'Escribe tu número de empleado o plaza, solo dígitos.');
  return p;
}
// La persona en la pestaña Personal; falla si no está o si está dada de baja.
function personaDe(plaza) {
  const p = buscar('Personal', plaza);
  if (!p || plano(p.activo) === 'no') throw falla('plaza', 'Ese número no está en el personal. Revísalo o avisa a quien administra Peldaño.');
  return p;
}
// Rechaza un PIN mal formado o fácil de adivinar.
function revisarPin(pin, plaza) {
  if (!/^\d{6}$/.test(String(pin || ''))) throw falla('pin', 'El PIN son 6 números.');
  if (/^(\d)\1+$/.test(pin) || '0123456789012345'.indexOf(pin) >= 0 || '9876543210987654'.indexOf(pin) >= 0 || (plaza && String(pin).indexOf(plaza) >= 0)) {
    throw falla('pin', 'Ese PIN es muy fácil de adivinar. Elige otro.');
  }
}
// Guarda la huella del PIN nuevo y limpia los intentos fallidos.
function ponerPin(c, pin) {
  const sal = azar().slice(0, 16);
  c.sal = b64(sal);
  c.iteraciones = CONFIG.ITERACIONES;
  c.hash = pbkdf2(pin, sal, CONFIG.ITERACIONES);
  c.intentos = 0;
  c.bloqueado_hasta = '';
}
/** Revisa el PIN; cinco fallos seguidos bloquean la cuenta 15 minutos. */
function comprobarPin(c, pin) {
  if (Number(c.bloqueado_hasta) > Date.now()) throw falla('bloqueada', 'Muchos intentos. Espera 15 minutos y vuelve a probar.');
  if (iguales(pbkdf2(String(pin || ''), Utilities.base64DecodeWebSafe(c.sal), Number(c.iteraciones)), c.hash)) {
    c.intentos = 0;
    c.bloqueado_hasta = '';
    return;
  }
  c.intentos = (Number(c.intentos) || 0) + 1;
  if (c.intentos >= CONFIG.INTENTOS) { c.intentos = 0; c.bloqueado_hasta = Date.now() + CONFIG.BLOQUEO_MS; }
  escribir('Cuentas', c);
  throw falla('pin', 'Ese PIN no es correcto.');
}
// Número de turno (1, 2 o 3) a partir del texto; 0 si es Diario o está vacío.
function turnoDe(persona) { const m = String(persona.turno).match(/[123]/); return m ? Number(m[0]) : 0; }
/** El próximo día de turno desde hoy, para que la app arme el rol sin preguntarlo. */
function proximoTurno(turno) {
  if (!turno) return '';
  const base = Date.parse(PropertiesService.getScriptProperties().getProperty('PRIMER_TURNO') || CONFIG.PRIMER_TURNO);
  const hoy = Date.parse(Utilities.formatDate(new Date(), 'America/Mexico_City', 'yyyy-MM-dd'));
  for (let i = 0; i < 3; i++) {
    const dia = hoy + i * 86400000, n = Math.round((dia - base) / 86400000);
    if (((n % 3) + 3) % 3 + 1 === turno) return new Date(dia).toISOString().slice(0, 10);
  }
  return '';
}
// Lo que la app necesita saber de la cuenta. No incluye nada del PIN.
function perfil(c) {
  const p = personaDe(String(c.plaza).trim()), t = turnoDe(p);
  return { plaza: String(c.plaza), nombre: p.nombre, turno: t, proximoTurno: proximoTurno(t), respaldo: c.respaldo === 'si', resumen: c.resumen === 'si', revision: Number(c.revision) || 0 };
}
// Entrar con número y PIN.
function entrar(d) {
  const plaza = plazaDe(d);
  limitar('entrar', plaza);
  personaDe(plaza);
  const c = buscar('Cuentas', plaza);
  if (!c || !c.hash) throw falla('sinPin', 'Todavía no tienes PIN. Créalo para entrar.');
  comprobarPin(c, d.pin);
  c.ultimo = Date.now();
  escribir('Cuentas', c);
  return { token: sesion(c), perfil: perfil(c) };
}
/**
 * Primera vez. Se pide un apellido para que saber un número ajeno no baste para tomar
 * esa cuenta. No se muestra el nombre hasta que la cuenta existe.
 */
function crearPin(d) {
  const plaza = plazaDe(d);
  limitar('crear', plaza);
  const p = personaDe(plaza);
  let c = buscar('Cuentas', plaza);
  if (c && c.hash) throw falla('yaTiene', 'Esa cuenta ya tiene PIN. Si no lo pusiste tú, avisa a quien administra Peldaño.');
  const partes = plano(p.nombre).split(/\s+/).slice(1), ap = plano(d.apellido);
  if (ap.length < 2 || !(partes.indexOf(ap) >= 0 || partes.join(' ').endsWith(ap))) throw falla('apellido', 'El apellido no coincide con ese número.');
  revisarPin(d.pin, plaza);
  c = c || { plaza, version: 0, revision: 0, creada: Date.now(), respaldo: 'no', resumen: 'no' };
  ponerPin(c, d.pin);
  c.ultimo = Date.now();
  escribir('Cuentas', c);
  return { token: sesion(c), perfil: perfil(c) };
}
// Cambia el PIN; pide el actual.
function cambiarPin(c, d) {
  comprobarPin(c, d.pin);
  revisarPin(d.nuevo, String(c.plaza));
  ponerPin(c, d.nuevo);
  c.version = (Number(c.version) || 0) + 1; // cierra las demás sesiones
  escribir('Cuentas', c);
  return { token: sesion(c) };
}
// Cierra la sesión en todos los teléfonos.
function salir(c) { c.version = (Number(c.version) || 0) + 1; escribir('Cuentas', c); return {}; }

/* ---------------------------- Datos ---------------------------- */
// Carpeta privada de los respaldos; se crea la primera vez.
function carpeta() {
  const p = PropertiesService.getScriptProperties(), id = p.getProperty('CARPETA');
  if (id) return DriveApp.getFolderById(id);
  const f = DriveApp.createFolder('Peldaño · respaldos (privado)');
  p.setProperty('CARPETA', f.getId());
  return f;
}
// Manda a la papelera el respaldo de una persona.
function borrarArchivo(c) {
  if (c.archivo) try { DriveApp.getFileById(c.archivo).setTrashed(true); } catch (e) { /* ya no estaba */ }
  c.archivo = '';
  c.revision = 0;
}
/** Quitar el permiso también borra lo guardado: no se queda una copia sin consentimiento. */
function consentir(c, d) {
  if (typeof d.respaldo === 'boolean') { c.respaldo = d.respaldo ? 'si' : 'no'; if (!d.respaldo) borrarArchivo(c); }
  if (typeof d.resumen === 'boolean') { c.resumen = d.resumen ? 'si' : 'no'; if (!d.resumen) borrarPromedios(c); }
  escribir('Cuentas', c);
  return perfil(c);
}
// Guarda el respaldo de quien lo autorizó, en un archivo privado.
function guardar(c, d) {
  if (c.respaldo !== 'si') throw falla('permiso', 'No has aceptado guardar tu respaldo.');
  if (typeof d.respaldo !== 'string' || d.respaldo.length > CONFIG.MAX_RESPALDO) throw falla('datos', 'El respaldo no se puede guardar.');
  // Otro teléfono guardó después que éste: no se pisa sin preguntar.
  if (!d.pisar && Number(d.revision) !== (Number(c.revision) || 0)) throw falla('conflicto', 'Hay un respaldo más nuevo, hecho en otro teléfono.');
  let f = null;
  if (c.archivo) try { f = DriveApp.getFileById(c.archivo); if (f.isTrashed()) f = null; } catch (e) { f = null; }
  if (f) f.setContent(d.respaldo);
  else {
    // Nace vacío y se llena ya cerrado: nunca hay datos en un archivo visible.
    const nuevo = carpeta().createFile('respaldo-' + Utilities.getUuid() + '.json', '', 'application/json');
    try { hacerPrivado(nuevo); } catch (e) { nuevo.setTrashed(true); throw e; }
    nuevo.setContent(d.respaldo);
    c.archivo = nuevo.getId();
  }
  c.revision = (Number(c.revision) || 0) + 1;
  c.ultimo = Date.now();
  escribir('Cuentas', c);
  return { revision: c.revision };
}
// Devuelve el respaldo guardado, para recuperarlo en otro teléfono.
function leer(c) {
  if (!c.archivo) return { respaldo: '', revision: 0 };
  return { respaldo: DriveApp.getFileById(c.archivo).getBlob().getDataAsString(), revision: Number(c.revision) || 0 };
}
// Quita los promedios semanales de una persona.
function borrarPromedios(c) {
  const h = hoja('Promedios');
  filas('Promedios').filter(f => String(f.plaza).trim() === String(c.plaza).trim()).reverse().forEach(f => h.deleteRow(f._fila));
}
// Guarda los promedios semanales de quien lo autorizó, solo con valores creíbles.
function promedios(c, d) {
  if (c.resumen !== 'si') throw falla('permiso', 'No has aceptado sumar tus promedios.');
  const num = (v, max) => { const n = Number(v); return v === '' || v === null || v === undefined || !(n >= 0 && n <= max) ? '' : Math.round(n * 10) / 10; };
  const todas = filas('Promedios');
  (Array.isArray(d.semanas) ? d.semanas : []).slice(0, 6).forEach(s => {
    if (!s || !/^\d{4}-\d{2}-\d{2}$/.test(s.semana)) return;
    const f = todas.find(x => String(x.plaza).trim() === String(c.plaza).trim() && x.semana === s.semana) || { plaza: String(c.plaza), semana: s.semana };
    Object.assign(f, { sesiones: num(s.sesiones, 60), minutos: num(s.minutos, 6000), sueno: num(s.sueno, 16), sueno_guardia: num(s.sueno_guardia, 16) });
    escribir('Promedios', f);
  });
  return {};
}
// Borra la cuenta, el respaldo y los promedios. Pide el PIN.
function borrarTodo(c, d) {
  comprobarPin(c, d.pin);
  borrarArchivo(c);
  borrarPromedios(c);
  hoja('Cuentas').deleteRow(c._fila);
  return {};
}

/* ------------------- Menú de quien administra ------------------- */
// Agrega el menú «Peldaño» al abrir la hoja.
function onOpen() {
  SpreadsheetApp.getUi().createMenu('Peldaño').addItem('Preparar', 'menuPreparar').addItem('Reiniciar el PIN de una persona', 'menuReiniciar').addItem('Actualizar el resumen de grupo', 'actualizarResumen').addToUi();
}
// Opción «Preparar» del menú.
function menuPreparar() { SpreadsheetApp.getUi().alert(preparar()); }
/** Una persona olvidó su PIN: se borra y lo crea de nuevo. Sus datos no se tocan. */
function menuReiniciar() {
  const ui = SpreadsheetApp.getUi(), r = ui.prompt('Número de empleado o plaza');
  if (r.getSelectedButton() !== ui.Button.OK) return;
  ui.alert(reiniciarPin(r.getResponseText().trim()) ? 'Listo. Esa persona ya puede crear un PIN nuevo.' : 'Ese número no tiene cuenta.');
}
// Borra el PIN y cierra las sesiones de esa cuenta; false si no existe.
function reiniciarPin(plaza) {
  const c = buscar('Cuentas', plaza);
  if (!c) return false;
  Object.assign(c, { hash: '', sal: '', intentos: 0, bloqueado_hasta: '', version: (Number(c.version) || 0) + 1 });
  escribir('Cuentas', c);
  return true;
}
/** Solo semanas con 5 personas o más: con menos se adivinaría de quién es cada dato. */
function actualizarResumen() {
  const sem = {};
  filas('Promedios').forEach(f => (sem[f.semana] = sem[f.semana] || []).push(f));
  const media = (l, k) => { const v = l.map(f => f[k]).filter(x => x !== ''); return v.length < CONFIG.MINIMO_GRUPO ? '' : Math.round(v.reduce((a, b) => a + Number(b), 0) / v.length * 10) / 10; };
  const h = hoja('Resumen');
  if (h.getLastRow() > 1) h.getRange(2, 1, h.getLastRow() - 1, TABLAS.Resumen.length).clearContent();
  const out = Object.keys(sem).sort().reverse().filter(s => sem[s].length >= CONFIG.MINIMO_GRUPO)
    .map(s => [s, sem[s].length].concat(['sesiones', 'minutos', 'sueno', 'sueno_guardia'].map(k => media(sem[s], k))));
  if (out.length) h.getRange(2, 1, out.length, TABLAS.Resumen.length).setValues(out);
  return out.length;
}
