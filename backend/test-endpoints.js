const http = require('http');
const { randomUUID } = require('crypto');
const { once } = require('events');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const mysql = require('mysql2/promise');

// Definir el esquema antes de cargar la configuración y el pool.
const schema = 'teqgastos_test_' + randomUUID().replaceAll('-', '');
process.env.DB_NAME = schema;
process.env.NODE_ENV = 'test';
process.env.UPLOAD_DIR = fs.mkdtempSync(path.join(os.tmpdir(), 'teqgastos-upload-'));
process.env.JWT_EXPIRES_IN = '30m';
const { config } = require('./dist/config/env');
const { initDatabase, pool } = require('./dist/db/database');

const app = require('./dist/server').default;

async function run() {
  const { database, ...connection } = config.db;
  if (database !== schema) throw new Error('Se esperaba un esquema de prueba exclusivo');
  const admin = await mysql.createConnection(connection);
  let created = false;
  let server;
  try {
    await admin.query('CREATE DATABASE ?? CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci', [schema]);
    created = true;
    await initDatabase();
    server = app.listen(0, '127.0.0.1');
    await once(server, 'listening');
    await checkEndpoints(server.address().port);
  } finally {
    try {
      if (server) await new Promise(resolve => server.close(resolve));
      await pool.end();
      if (created) await admin.query('DROP DATABASE ??', [schema]);
    } finally {
      await admin.end();
    }
  }
}

async function checkEndpoints(PORT) {
  console.log(`--- Iniciando suite automatizada de pruebas REST API en puerto ${PORT} ---`);

  const makeRequest = (method, reqPath, body = null, token = null, extraHeaders = {}) => {
    return new Promise((resolve, reject) => {
      const dataString = body ? JSON.stringify(body) : null;
      const headers = {
        'Content-Type': 'application/json',
        ...extraHeaders
      };
      if (token) {
        headers['Authorization'] = `Bearer ${token}`;
      }
      if (dataString) {
        headers['Content-Length'] = Buffer.byteLength(dataString);
      }

      const req = http.request(
        {
          hostname: '127.0.0.1',
          port: PORT,
          path: reqPath,
          method,
          headers
        },
        (res) => {
          let chunks = '';
          res.on('data', (d) => (chunks += d));
          res.on('end', () => {
            try {
              const parsed = JSON.parse(chunks);
              resolve({ status: res.statusCode, data: parsed, headers: res.headers });
            } catch (_e) {
              resolve({ status: res.statusCode, raw: chunks, headers: res.headers });
            }
          });
        }
      );

      req.setTimeout(10000, () => req.destroy(new Error(`Tiempo de espera agotado en ${method} ${reqPath}`)));
      req.on('error', reject);
      if (dataString) req.write(dataString);
      req.end();
    });
  };

  let passed = 0;
  let total = 0;
  const assertCheck = (label, condition, detail = '') => {
    total++;
    if (condition) {
      passed++;
      console.log(`✅ [${total}] ${label} ${detail}`);
    } else {
      console.error(`❌ [${total}] FALLÓ: ${label} ${detail}`);
      process.exitCode = 1;
    }
  };

  try {
    // 1. Healthcheck & OpenAPI
    const health = await makeRequest('GET', '/api/v1/health');
    assertCheck('Healthcheck online', health.status === 200 && health.data.status === 'online', `(v${health.data.version})`);

    const openapi = await makeRequest('GET', '/api/v1/openapi.json');
    assertCheck('Especificación OpenAPI 3.0', openapi.status === 200 && openapi.data.openapi === '3.0.3');
    assertCheck('Versión y parámetros de rutas en OpenAPI',
      openapi.data.info.version === health.data.version &&
      Object.entries(openapi.data.paths).every(([ruta, spec]) =>
        Array.from(ruta.matchAll(/\{(\w+)\}/g)).every(([, nombre]) =>
          spec.parameters?.some(p => p.name === nombre && p.in === 'path' && p.required))));

    // 2. Login por cada rol oficial TEQMED (unificado con Android DemoAccountsCatalog)
    const loginTecnico = await makeRequest('POST', '/api/v1/auth/login', {
      rut: '17.482.913-K',
      clave: 'teqmed2026'
    });
    assertCheck('Login Técnico (Gerardo Galán)', loginTecnico.status === 200 && Boolean(loginTecnico.data.accessToken));
    const tokenTec = loginTecnico.data.accessToken;
    assertCheck('Duración configurada de sesión', loginTecnico.data.expiresIn === 1800);
    const subir = async (mime, fichero) => {
      const data = new FormData();
      data.append('foto', new Blob([fichero], { type: mime }), 'prueba.pdf');
      return fetch(`http://127.0.0.1:${PORT}/api/v1/gastos/upload`, {
        method: 'POST', body: data, headers: { Authorization: 'Bearer ' + tokenTec }, signal: AbortSignal.timeout(10000)
      });
    };
    const contenido = '%PDF-1.4\n% Prueba de transporte\n%%EOF';
    const subido = await subir('application/pdf', contenido);
    const archivo = await subido.json();
    assertCheck('Comprobante guardado y recuperado por URL',
      subido.status === 201 && (await (await fetch(archivo.url)).text()) === contenido);
    assertCheck('Archivo de tipo no admitido', (await subir('text/plain', 'prueba')).status === 415);
    assertCheck('Comprobante mayor de 10 MB', (await subir('application/pdf', Buffer.alloc(10 * 1024 * 1024 + 1))).status === 413);

    const loginSup = await makeRequest('POST', '/api/v1/auth/login', {
      rut: '12.839.210-4',
      clave: 'teqmed2026'
    });
    assertCheck('Login Supervisor (Dra. Marcela Fuentes)', loginSup.status === 200 && Boolean(loginSup.data.accessToken));
    const tokenSup = loginSup.data.accessToken;

    const loginFin = await makeRequest('POST', '/api/v1/auth/login', {
      rut: '14.209.811-3',
      clave: 'teqmed2026'
    });
    assertCheck('Login Finanzas (Roberto Cabrera)', loginFin.status === 200 && Boolean(loginFin.data.accessToken));
    const tokenFin = loginFin.data.accessToken;

    // 2d. Registro de un nuevo usuario real + bloqueo de duplicado + login posterior
    const regRes = await makeRequest('POST', '/api/v1/auth/register', {
      rut: '18.312.509-5',
      nombre: 'Camila Rojas',
      email: 'camila.rojas@teqmed.cl',
      clave: 'claveSegura2026',
      rol: 'SUPERVISOR'
    });
    assertCheck(
      'Registro de nuevo usuario (POST /auth/register)',
      regRes.status === 201 && Boolean(regRes.data.accessToken) && regRes.data.usuario.rol === 'SUPERVISOR'
    );

    const regDupRes = await makeRequest('POST', '/api/v1/auth/register', {
      rut: '18312509-5',
      nombre: 'Camila Rojas Duplicada',
      email: 'otra@teqmed.cl',
      clave: 'claveSegura2026',
      rol: 'TECNICO'
    });
    assertCheck('Bloqueo de RUT duplicado en registro (HTTP 409)', regDupRes.status === 409);

    const loginNewUser = await makeRequest('POST', '/api/v1/auth/login', {
      rut: '18.312.509-5',
      clave: 'claveSegura2026'
    });
    assertCheck('Login con usuario recién registrado', loginNewUser.status === 200 && loginNewUser.data.usuario.nombre === 'Camila Rojas');
    assertCheck('Registro e inicio inmediato generan sesiones distintas',
      loginNewUser.data.refreshToken && loginNewUser.data.refreshToken !== regRes.data.refreshToken);

    // 3. Refresh Token rotativo
    const refreshRes = await makeRequest('POST', '/api/v1/auth/refresh', {
      refreshToken: loginTecnico.data.refreshToken
    });
    assertCheck('Refresh Token rotativo', refreshRes.status === 200 && Boolean(refreshRes.data.accessToken)
      && refreshRes.data.refreshToken !== loginTecnico.data.refreshToken);
    const renovar = () => makeRequest('POST', '/api/v1/auth/refresh', { refreshToken: refreshRes.data.refreshToken });
    const renovaciones = await Promise.all([renovar(), renovar()]);
    assertCheck('Una sola renovación simultánea', renovaciones.map(r => r.status).sort().join() === '200,401');

    // 4. Catálogos maestros unificados con Room
    const ccRes = await makeRequest('GET', '/api/v1/catalogos/centros-costo', null, tokenTec);
    assertCheck('Catálogo Centros de Costo', ccRes.status === 200 && ccRes.data.centrosCosto.length >= 6, `(${ccRes.data.centrosCosto.length} hospitales)`);

    const catRes = await makeRequest('GET', '/api/v1/catalogos/categorias', null, tokenTec);
    assertCheck(
      'Catálogo Categorías con iconos',
      catRes.status === 200 && catRes.data.categorias.every((c) => Boolean(c.icono)),
      `(${catRes.data.categorias.length} categorías)`
    );

    // 5. TeqRuta GPS
    const tramosRes = await makeRequest('GET', '/api/v1/teqruta/tramos', null, tokenTec);
    assertCheck('Catálogo Tramos TeqRuta', tramosRes.status === 200 && tramosRes.data.tramos.length >= 4);

    const updDrvRes = await makeRequest(
      'PATCH',
      '/api/v1/teqruta/conductores/DRV-01/ubicacion',
      { lat: -36.912, lng: -72.785, velocidadKmh: 94, progreso: 0.35, estado: 'EN_RUTA' },
      tokenTec
    );
    assertCheck('Actualizar Telemetría GPS Conductor', updDrvRes.status === 200 && updDrvRes.data.conductor.velocidadKmh === 94);

    // 6. Outbox Upsert de Rendición (idempotencia)
    const rendKey = `test-rend-uuid-${Date.now()}`;
    const nuevaRendRes = await makeRequest(
      'PUT',
      '/api/v1/rendiciones/sync',
      {
        titulo: 'Mantención Ecógrafo Hospital Los Ángeles',
        fechaInicio: '2026-11-24',
        fechaFin: '2026-11-26',
        centroCostoId: 5,
        fondoInicial: 80000,
        estado: 'BORRADOR',
        idempotencyKey: rendKey
      },
      tokenTec
    );
    assertCheck('Crear Rendición vía Outbox Sync', nuevaRendRes.status === 201 && nuevaRendRes.data.rendicion.id > 0);
    const rendId = nuevaRendRes.data.rendicion.id;
    const syncRend = (datos) => makeRequest('PUT', '/api/v1/rendiciones/sync',
      { idempotencyKey: rendKey, ...datos }, tokenTec);
    const repetida = await syncRend({ titulo: nuevaRendRes.data.rendicion.titulo });
    assertCheck('Reintento conserva el ID de la rendición', repetida.status === 200 && repetida.data.rendicion.id === rendId);
    assertCheck('Centro de costo inexistente', (await syncRend({ centroCostoId: 99999, centroCostoNombre: 'Otro' })).status === 400);
    assertCheck('Rechazar una fecha final anterior al inicio', (await syncRend({ fechaFin: '2026-11-23' })).status === 400);
    assertCheck('Anticipo negativo', (await syncRend({ fondoInicial: -1 })).status === 400);
    assertCheck('Estado de rendición desconocido', (await syncRend({ estado: 'OTRO' })).status === 400);

    // 7. Crear Gasto con enum Android (REEMBOLSO_PROPIO) e IVA 19%
    const gastoKey = `test-gasto-uuid-${Date.now()}`;
    const folioUnico = `FAC-${Date.now()}`;
    const nuevoGastoRes = await makeRequest(
      'PUT',
      '/api/v1/gastos/sync',
      {
        rendicionId: 99999, // ID local de SQLite distinto al del servidor
        rendicionIdempotencyKey: rendKey, // Resolución exacta por UUID
        categoriaId: 1,
        fechaGasto: '2026-11-25',
        rutProveedor: '99.520.000-7',
        nombreProveedor: 'Copec Los Ángeles',
        nroComprobante: folioUnico,
        montoClp: 35700,
        formaPago: 'REEMBOLSO_PROPIO',
        esFacturaAfecta: true,
        idempotencyKey: gastoKey
      },
      tokenTec
    );
    assertCheck(
      'Crear Gasto vía Outbox Sync con IVA 19% y vínculo UUID',
      nuevoGastoRes.status === 201 &&
        nuevoGastoRes.data.gasto.rendicionId === rendId &&
        nuevoGastoRes.data.gasto.montoNetoClp === 30000 &&
        nuevoGastoRes.data.gasto.montoIvaClp === 5700
    );
    const gastoId = nuevoGastoRes.data.gasto.id;
    const detalle = await makeRequest('GET', '/api/v1/rendiciones/key/' + rendKey, null, tokenTec);
    assertCheck('Detalle por clave con el gasto del técnico', detalle.status === 200 && detalle.data.rendicion.gastos[0]?.id === gastoId);
    const syncGasto = datos => makeRequest('PUT', '/api/v1/gastos/sync',
      { idempotencyKey: gastoKey, rendicionIdempotencyKey: rendKey, ...datos }, tokenTec);
    assertCheck('La revisión de gastos corresponde al supervisor', (await syncGasto({ estado: 'APROBADO' })).status === 403);
    assertCheck('La aprobación de rendición corresponde al supervisor', (await syncRend({ estado: 'APROBADA_JEFATURA' })).status === 403);
    const repetido = await syncGasto({ montoClp: 35700 });
    assertCheck('Reintento conserva el ID del gasto', repetido.status === 200 && repetido.data.gasto.id === gastoId);
    assertCheck('Rechazar monto negativo', (await syncGasto({ montoClp: -100 })).status === 400);
    assertCheck('Rechazar categoría inexistente', (await syncGasto({ categoriaId: 99999 })).status === 400);
    assertCheck('Rechazar vínculo contradictorio', (await syncGasto({ rendicionIdempotencyKey: 'otra' })).status === 409);
    const datosPrueba = {
      rendicionId: rendId, categoriaId: 1, fechaGasto: '2026-11-25', rutProveedor: '99.520.000-7',
      nombreProveedor: 'Proveedor de prueba', nroComprobante: 'FOLIO-2', montoClp: 1500
    };
    const sinPadre = await syncGasto({ ...datosPrueba, idempotencyKey: 'sin-padre', rendicionIdempotencyKey: 'inexistente' });
    assertCheck('El ID local no sustituye un UUID desconocido', sinPadre.status === 404);
    const segundo = await syncGasto({ ...datosPrueba, idempotencyKey: 'segundo' });
    const edicion = await syncGasto({ idempotencyKey: 'segundo', nroComprobante: folioUnico });
    assertCheck('Evitar folio duplicado al editar', segundo.status === 201 && edicion.status === 409);
    await makeRequest('DELETE', '/api/v1/gastos/key/segundo', null, tokenTec);
    const lista = await makeRequest('GET', '/api/v1/gastos', null, tokenTec);
    assertCheck('Una sola copia y monto intacto tras reintentos',
      lista.status === 200 && lista.data.gastos.length === 1 && lista.data.gastos[0].montoClp === 35700);

    // 8. Control antifraude de duplicidad (409 Conflict con distinto idempotencyKey)
    const dupRes = await makeRequest(
      'POST',
      '/api/v1/gastos',
      {
        rendicionId: rendId,
        categoriaId: 1,
        fechaGasto: '2026-11-25',
        rutProveedor: '99520000-7',
        nombreProveedor: 'Copec Los Ángeles',
        nroComprobante: folioUnico,
        montoClp: 35700,
        formaPago: 'REEMBOLSO_PROPIO',
        idempotencyKey: `otro-uuid-${Date.now()}`
      },
      tokenTec
    );
    assertCheck('Bloqueo antifraude de boleta duplicada (HTTP 409)', dupRes.status === 409);

    // 9. Flujo de aprobación completo (Técnico -> Supervisor -> Finanzas)
    const sendRes = await makeRequest('PATCH', `/api/v1/rendiciones/${rendId}/estado`, { nuevoEstado: 'ENVIADA' }, tokenTec);
    assertCheck('Envío de Rendición por Técnico', sendRes.status === 200 && sendRes.data.rendicion.estado === 'ENVIADA');

    const revGastoRes = await makeRequest(
      'PATCH',
      `/api/v1/gastos/${gastoId}/estado`,
      { nuevoEstado: 'APROBADO', observacionSupervisor: 'Factura verificada con SII' },
      tokenSup
    );
    assertCheck('Aprobación individual de Gasto por Supervisor', revGastoRes.status === 200 && revGastoRes.data.gasto.estado === 'APROBADO');

    const supApproveRes = await makeRequest(
      'PATCH',
      `/api/v1/rendiciones/${rendId}/estado`,
      { nuevoEstado: 'APROBADA_JEFATURA', firmaSupervisorBase64: 'data:image/png;base64,iVBORw0KGgo=' },
      tokenSup
    );
    assertCheck('Aprobación de Rendición con firma digital por Jefatura', supApproveRes.status === 200 && supApproveRes.data.rendicion.estado === 'APROBADA_JEFATURA');

    const auditoria = await makeRequest('GET', '/api/v1/rendiciones/' + rendId + '/auditoria', null, tokenSup);
    assertCheck('La aprobación figura en la bitácora', auditoria.status === 200 && auditoria.data.auditoria.some(a => a.accion.includes('APROBADA_JEFATURA')));
    const finPayRes = await makeRequest(
      'PATCH',
      `/api/v1/rendiciones/${rendId}/estado`,
      { nuevoEstado: 'REEMBOLSADA', observacion: 'Transferencia nómina Banco de Chile' },
      tokenFin
    );
    assertCheck('Reembolso contable por Finanzas', finPayRes.status === 200 && finPayRes.data.rendicion.estado === 'REEMBOLSADA');

    // 10. Resumen Financiero y Exportación ERP CSV
    const resumenFinRes = await makeRequest('GET', '/api/v1/finanzas/resumen', null, tokenFin);
    assertCheck('KPIs Resumen Financiero', resumenFinRes.status === 200 && resumenFinRes.data.resumen.totalReembolsadoClp === 35700);

    const exportCsvRes = await makeRequest('GET', '/api/v1/finanzas/export?formato=csv', null, tokenFin);
    assertCheck('Exportación contable ERP en CSV', exportCsvRes.status === 200 && String(exportCsvRes.raw).includes('ID_RENDICION;ESTADO_RENDICION') && exportCsvRes.raw.includes(folioUnico) && exportCsvRes.raw.includes('35700'));

    // 11. Eliminación idempotente por UUID (Outbox PENDING_DELETE)
    const delKeyRes = await makeRequest('DELETE', `/api/v1/gastos/key/${gastoKey}`, null, tokenTec);
    assertCheck('Eliminación idempotente de Gasto por UUID', delKeyRes.status === 200 && delKeyRes.data.deleted === true);
    const repetirBorrado = await makeRequest('DELETE', `/api/v1/gastos/key/${gastoKey}`, null, tokenTec);
    assertCheck('Segundo borrado sin efectos adicionales', repetirBorrado.status === 200 && !repetirBorrado.data.deleted);

    console.log(`\nResultado final: ${passed}/${total} pruebas superadas.`);
  } catch (err) {
    console.error('Error fatal durante la prueba:', err);
    process.exitCode = 1;
  }
}

run().finally(() => {
  for (const file of fs.readdirSync(process.env.UPLOAD_DIR)) fs.unlinkSync(path.join(process.env.UPLOAD_DIR, file));
  fs.rmdirSync(process.env.UPLOAD_DIR);
}).catch(err => {
  console.error('Falló la preparación o el cierre de la prueba', err.message);
  process.exitCode = 1;
});
