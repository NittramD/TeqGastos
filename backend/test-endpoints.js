const http = require('http');
const path = require('path');
const fs = require('fs');

// Usar archivo temporal aislado para no ensuciar la BD de desarrollo
const tempDbPath = path.resolve(__dirname, 'data/teqgastos_test_tmp.json');
if (fs.existsSync(tempDbPath)) fs.unlinkSync(tempDbPath);
process.env.DATA_FILE = tempDbPath;

const app = require('./dist/server').default;

const PORT = 3099;
const server = app.listen(PORT, '127.0.0.1', async () => {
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

      req.on('error', (err) => reject(err));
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

    // 2. Login por cada rol oficial TEQMED (unificado con Android DemoAccountsCatalog)
    const loginTecnico = await makeRequest('POST', '/api/v1/auth/login', {
      rut: '17.482.913-K',
      clave: 'teqmed2026'
    });
    assertCheck('Login Técnico (Gerardo Galán)', loginTecnico.status === 200 && Boolean(loginTecnico.data.accessToken));
    const tokenTec = loginTecnico.data.accessToken;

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

    // 3. Refresh Token rotativo
    const refreshRes = await makeRequest('POST', '/api/v1/auth/refresh', {
      refreshToken: loginTecnico.data.refreshToken
    });
    assertCheck('Refresh Token rotativo', refreshRes.status === 200 && Boolean(refreshRes.data.accessToken));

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

    const finPayRes = await makeRequest(
      'PATCH',
      `/api/v1/rendiciones/${rendId}/estado`,
      { nuevoEstado: 'REEMBOLSADA', observacion: 'Transferencia nómina Banco de Chile' },
      tokenFin
    );
    assertCheck('Reembolso contable por Finanzas', finPayRes.status === 200 && finPayRes.data.rendicion.estado === 'REEMBOLSADA');

    // 10. Resumen Financiero y Exportación ERP CSV
    const resumenFinRes = await makeRequest('GET', '/api/v1/finanzas/resumen', null, tokenFin);
    assertCheck('KPIs Resumen Financiero', resumenFinRes.status === 200 && resumenFinRes.data.resumen.totalReembolsadoClp >= 35700);

    const exportCsvRes = await makeRequest('GET', '/api/v1/finanzas/export?formato=csv', null, tokenFin);
    assertCheck('Exportación contable ERP en CSV', exportCsvRes.status === 200 && String(exportCsvRes.raw).includes('ID_RENDICION;ESTADO_RENDICION'));

    // 11. Eliminación idempotente por UUID (Outbox PENDING_DELETE)
    const delKeyRes = await makeRequest('DELETE', `/api/v1/gastos/key/${gastoKey}`, null, tokenTec);
    assertCheck('Eliminación idempotente de Gasto por UUID', delKeyRes.status === 200 && delKeyRes.data.deleted === true);

    console.log(`\n🎉 Resultado final: ${passed}/${total} pruebas superadas exitosamente.`);
  } catch (err) {
    console.error('Error fatal durante la prueba:', err);
    process.exitCode = 1;
  } finally {
    server.close();
    if (fs.existsSync(tempDbPath)) fs.unlinkSync(tempDbPath);
    if (fs.existsSync(`${tempDbPath}.bak`)) fs.unlinkSync(`${tempDbPath}.bak`);
    process.exit(process.exitCode || 0);
  }
});
