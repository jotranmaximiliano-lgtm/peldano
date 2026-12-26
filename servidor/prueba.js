// Prueba del servidor sin Google: imita la hoja, Drive y la criptografía de Apps Script.
//   node servidor/prueba.js          corre las pruebas
//   node servidor/prueba.js 8766     además queda sirviendo en ese puerto, para probar la app
const fs = require('fs'), vm = require('vm'), cr = require('crypto'), path = require('path');
// Apps Script usa bytes con signo y Node sin signo: `sg` y `un` pasan de uno a otro.
const sg = b => Array.from(b, x => (x << 24) >> 24), un = a => Buffer.from(a.map(x => x & 255));
// Lo que en Google serían la hoja, Drive, las propiedades y la memoria temporal.
const hojas = {}, archivos = {}, props = {}, cache = {};
// Imita una pestaña de Google Sheets con lo mínimo que usa el servidor.
function Hoja() { const f = []; return { f, getLastRow: () => f.length, setFrozenRows() {}, deleteRow: n => f.splice(n - 1, 1),
  getRange: (r, c, n, m) => ({ getValues: () => Array.from({ length: n }, (_, i) => Array.from({ length: m }, (_, j) => (f[r - 1 + i] || [])[c - 1 + j] ?? '')), setNumberFormat() { return this; }, clearContent() { f.splice(r - 1, n); },
    setValues(v) { v.forEach((x, i) => { f[r - 1 + i] = x.map(String); }); return this; } }) }; }
// Los servicios de Google que Codigo.js espera encontrar, en versión de mentira.
const g = { console, Date, JSON, Math, Object, Number, String, Array,
  Utilities: { newBlob: t => ({ getBytes: () => sg(Buffer.from(t)), getDataAsString: () => un(t).toString() }), base64EncodeWebSafe: b => un(b).toString('base64').replace(/\+/g, '-').replace(/\//g, '_'), base64DecodeWebSafe: t => sg(Buffer.from(t.replace(/-/g, '+').replace(/_/g, '/'), 'base64')),
    computeHmacSha256Signature: (m, k) => sg(cr.createHmac('sha256', un(k)).update(un(m)).digest()), computeDigest: (a, t) => sg(cr.createHash('sha256').update(t).digest()), DigestAlgorithm: { SHA_256: 1 }, getUuid: () => cr.randomUUID(), formatDate: d => d.toISOString().slice(0, 10) },
  SpreadsheetApp: { getActiveSpreadsheet: () => ({ getSheetByName: n => hojas[n], insertSheet: n => (hojas[n] = Hoja()), getId: () => 'libro' }), flush() {} },
  LockService: { getScriptLock: () => ({ waitLock() {}, releaseLock() {} }) }, PropertiesService: { getScriptProperties: () => ({ getProperty: k => props[k] || null, setProperty: (k, v) => { props[k] = v; }, deleteProperty: k => { delete props[k]; } }) },
  CacheService: { getScriptCache: () => ({ get: k => cache[k], put: (k, v) => { cache[k] = v; } }) },
  DriveApp: { Access: { PRIVATE: 'priv' }, Permission: { VIEW: 'v' }, createFolder: () => g.DriveApp.getFolderById(), getFolderById: () => ({ getId: () => 'carpeta', ...({ createFile: (n, t) => { const id = cr.randomUUID(); archivos[id] = { t, x: false, acceso: 'dominio' }; return g.DriveApp.getFileById(id); } }) }), getFileById: id => { const a = archivos[id]; if (!a) throw Error('no'); return { getId: () => id, getSharingAccess: () => a.acceso, setSharing: v => { if (!g.terco) a.acceso = v; }, isTrashed: () => a.x, setTrashed: v => { a.x = v; }, setContent: t => { if (a.acceso !== 'priv') throw Error('escribió en un archivo visible'); a.t = t; }, getBlob: () => ({ getDataAsString: () => a.t }) }; } } };
vm.createContext(g); vm.runInContext(fs.readFileSync(path.join(__dirname, 'Codigo.js'), 'utf8'), g);
// Personas inventadas: aquí nunca va personal de verdad.
archivos.libro = { t: '', x: false, acceso: 'dominio' }; archivos.carpeta = { t: '', x: false, acceso: 'dominio' };
g.DriveApp.getFolderById = (f => id => Object.assign(f(id), g.DriveApp.getFileById('carpeta')))(g.DriveApp.getFolderById);
const antes = g.atender(JSON.stringify({ accion: 'entrar', datos: { plaza: '10001', pin: '1' } }));
g.terco = true; let seNego = false; try { g.preparar(); } catch (e) { seNego = !props.LISTO; } g.terco = false; g.preparar();
[['10001', 'Ana Prueba López', '1er. Turno', 'si'], ['10002', 'Beto Ficticio De la Torre', '2o. Turno', 'si'], ['10003', 'Carla Baja Ruiz', 'Diario', 'no']].concat([4, 5, 6, 7].map(i => ['1000' + i, 'Persona Falsa ' + i, '3er. Turno', 'si'])).forEach(p => hojas.Personal.f.push(p));
const pide = (accion, datos, token) => g.atender(JSON.stringify({ accion, datos, token }));
let mal = 0; const cargaCerrada = () => g.atender(JSON.stringify({ accion: 'cargarPersonal', datos: { filas: [] } })); const ok = (n, c) => { if (!c) { mal++; console.log('FALLA', n); } }, cod = r => r.ok ? 'ok' : r.error.codigo, libre = () => Object.keys(cache).forEach(k => delete cache[k]);
ok('sin preparar no atiende', antes.error.codigo === 'sinPreparar'); ok('si Drive no deja cerrar, no arranca', seNego); ok('hoja y carpeta privadas', archivos.libro.acceso === 'priv' && archivos.carpeta.acceso === 'priv');
ok('sin el archivo temporal no se puede cargar personal', cod(cargaCerrada()) === 'datos');
ok('sin PIN', cod(pide('entrar', { plaza: '10001', pin: '482913' })) === 'sinPin');
ok('número ajeno', cod(pide('entrar', { plaza: '99999', pin: '1' })) === 'plaza');
ok('baja', cod(pide('crearPin', { plaza: '10003', apellido: 'Ruiz', pin: '482913' })) === 'plaza');
ok('apellido malo', cod(pide('crearPin', { plaza: '10001', apellido: 'Gómez', pin: '482913' })) === 'apellido');
ok('nombre de pila no vale', cod(pide('crearPin', { plaza: '10001', apellido: 'ana', pin: '482913' })) === 'apellido');
['123456', '111111', '654321', '12345', '110001'].forEach(p => { libre(); ok('PIN fácil ' + p, cod(pide('crearPin', { plaza: '10001', apellido: 'lopez', pin: p })) === 'pin'); }); libre();
const a = pide('crearPin', { plaza: '10001', apellido: 'LOPEZ', pin: '482913' }); ok('crear', a.ok && a.datos.perfil.turno === 1 && /^\d{4}-/.test(a.datos.perfil.proximoTurno));
ok('apellido compuesto', pide('crearPin', { plaza: '10002', apellido: 'de la torre', pin: '730264' }).ok);
ok('no se puede tomar una cuenta con PIN', cod(pide('crearPin', { plaza: '10001', apellido: 'lopez', pin: '555123' })) === 'yaTiene');
ok('el PIN no está en la hoja', !JSON.stringify(hojas.Cuentas.f).includes('482913'));
let t = a.datos.token; ok('sesión', pide('perfil', {}, t).ok); ok('sesión alterada', cod(pide('perfil', {}, t.slice(0, -2) + 'AA')) === 'sesion');
const falso = Buffer.from(JSON.stringify({ p: '10002', v: 0, e: 9e15 })).toString('base64url'); ok('suplantar', cod(pide('perfil', {}, falso + '.' + t.split('.')[1])) === 'sesion');
ok('guardar sin permiso', cod(pide('guardar', { respaldo: '{}', revision: 0 }, t)) === 'permiso');
pide('consentir', { respaldo: true }, t); ok('guardar', pide('guardar', { respaldo: '{"a":1}', revision: 0 }, t).datos.revision === 1);
ok('conflicto', cod(pide('guardar', { respaldo: '{"b":1}', revision: 0 }, t)) === 'conflicto'); ok('leer', pide('leer', {}, t).datos.respaldo === '{"a":1}');
const b = pide('entrar', { plaza: '10002', pin: '730264' }).datos.token; ok('no se ve lo de otro', pide('leer', {}, b).datos.respaldo === '');
libre(); for (let i = 0; i < 5; i++) pide('entrar', { plaza: '10001', pin: '000000' }); ok('bloqueo', cod(pide('entrar', { plaza: '10001', pin: '482913' })) === 'bloqueada');
hojas.Cuentas.f[1][5] = ''; libre(); ok('entra tras el bloqueo', pide('entrar', { plaza: '10001', pin: '482913' }).ok);
const n = pide('cambiarPin', { pin: '482913', nuevo: '918273' }, t); ok('cambiar PIN cierra lo anterior', n.ok && cod(pide('perfil', {}, t)) === 'sesion'); t = n.datos.token;
ok('quitar permiso borra', !pide('consentir', { respaldo: false }, t).datos.respaldo && Object.keys(archivos).every(k => k === 'libro' || k === 'carpeta' || archivos[k].x));
libre(); const S = [{ semana: '2026-12-21', sesiones: 4, minutos: 240, sueno: 6.5, sueno_guardia: 6 }];
ok('promedios sin permiso', cod(pide('promedios', { semanas: S }, t)) === 'permiso');
['4', '5', '6', '7'].forEach(i => { const x = pide('crearPin', { plaza: '1000' + i, apellido: 'falsa', pin: '48291' + i }).datos.token; pide('consentir', { resumen: true }, x); pide('promedios', { semanas: S }, x); });
ok('con 4 no hay resumen', g.actualizarResumen() === 0); pide('consentir', { resumen: true }, t); pide('promedios', { semanas: S }, t); pide('promedios', { semanas: S }, t);
ok('con 5 sí, sin nombres ni plazas', g.actualizarResumen() === 1 && hojas.Resumen.f[1].join() === '2026-12-21,5,4,240,6.5,6');
ok('reiniciar PIN', g.reiniciarPin('10001') && cod(pide('entrar', { plaza: '10001', pin: '918273' })) === 'sinPin');
ok('borrar todo pide PIN', cod(pide('borrarTodo', { pin: '1' }, b)) === 'pin'); ok('borrar todo', pide('borrarTodo', { pin: '730264' }, b).ok && !hojas.Cuentas.f.some(f => f[0] === '10002'));
libre(); let lim = ''; for (let i = 0; i < 12; i++) lim = cod(pide('entrar', { plaza: '10004', pin: '482914' })); ok('límite por minuto', lim === 'limite');
ok('basura', cod(g.atender('hola')) === 'datos' && cod(pide('constructor')) === 'datos');
console.log(mal ? mal + ' fallas' : 'Servidor: todas las pruebas pasan');
if (process.argv[2]) require('http').createServer((q, r) => { let s = ''; q.on('data', x => { s += x; }).on('end', () => { r.writeHead(200, { 'content-type': 'application/json', 'access-control-allow-origin': '*' }); r.end(JSON.stringify(g.atender(s))); }); }).listen(+process.argv[2], '127.0.0.1');
else process.exit(mal ? 1 : 0);
