export const openApiSpec = {
  openapi: '3.0.3',
  info: {
    title: 'TEQMED SpA - TeqGastos REST API',
    version: '1.2.0',
    description:
      'API REST corporativa para rendición de gastos biomédicos en terreno, aprobación por jefatura, exportación contable ERP y sincronización offline-first (Outbox Pattern con claves de idempotencia UUID).'
  },
  servers: [
    { url: '/', description: 'Servidor actual' },
    { url: 'http://localhost:3000', description: 'Servidor Local Desarrollo' },
    { url: 'http://10.0.2.2:3000', description: 'Bridge Emulador Android Oficial' }
  ],
  components: {
    securitySchemes: {
      bearerAuth: {
        type: 'http',
        scheme: 'bearer',
        bearerFormat: 'JWT'
      }
    },
    schemas: {
      LoginRequest: {
        type: 'object',
        required: ['rut', 'clave'],
        properties: {
          rut: { type: 'string', example: '17.482.913-K' },
          clave: { type: 'string', example: 'teqmed2026' }
        }
      },
      RendicionInput: {
        type: 'object',
        required: ['titulo', 'fechaInicio', 'fechaFin', 'centroCostoId'],
        properties: {
          titulo: { type: 'string', example: 'Mantención Pabellón Quirúrgico Los Ángeles' },
          fechaInicio: { type: 'string', example: '2026-11-24' },
          fechaFin: { type: 'string', example: '2026-11-26' },
          centroCostoId: { type: 'integer', example: 5 },
          fondoInicial: { type: 'number', example: 80000 },
          estado: {
            type: 'string',
            enum: ['BORRADOR', 'ENVIADA', 'OBSERVADA', 'APROBADA_JEFATURA', 'APROBADA_FINANZAS', 'REEMBOLSADA', 'RECHAZADA']
          },
          idempotencyKey: { type: 'string', format: 'uuid' }
        }
      },
      GastoInput: {
        type: 'object',
        required: ['categoriaId', 'fechaGasto', 'nombreProveedor', 'montoClp'],
        anyOf: [{ required: ['rendicionId'] }, { required: ['rendicionIdempotencyKey'] }],
        properties: {
          rendicionId: { type: 'integer', example: 1 },
          rendicionIdempotencyKey: { type: 'string', format: 'uuid' },
          categoriaId: { type: 'integer', example: 1 },
          fechaGasto: { type: 'string', example: '2026-11-24' },
          rutProveedor: { type: 'string', example: '99.520.000-7' },
          nombreProveedor: { type: 'string', example: 'Copec S.A.' },
          nroComprobante: { type: 'string', example: 'FAC-10293' },
          montoClp: { type: 'number', example: 35000 },
          tipoMoneda: { type: 'string', enum: ['CLP', 'UF', 'USD'], default: 'CLP' },
          montoOriginal: { type: 'number', example: 35000 },
          tasaConversion: { type: 'number', example: 1.0 },
          formaPago: {
            type: 'string',
            enum: ['REEMBOLSO_PROPIO', 'FONDO_POR_RENDIR', 'TARJETA_CORPORATIVA']
          },
          esFacturaAfecta: { type: 'boolean', default: false },
          justificacionTope: { type: 'string' },
          origenTeqRuta: { type: 'boolean', default: false },
          idempotencyKey: { type: 'string', format: 'uuid' }
        }
      }
    }
  },
  security: [{ bearerAuth: [] }],
  paths: {
    '/api/v1/health': {
      get: { tags: ['Sistema'], summary: 'Healthcheck del servidor API', security: [], responses: { '200': { description: 'Servidor operativo' } } }
    },
    '/api/v1/auth/register': {
      post: {
        tags: ['Autenticación'],
        summary: 'Registrar un nuevo usuario colaborador TEQMED con validación RUT Módulo 11',
        security: [],
        responses: { '201': { description: 'Usuario registrado y JWT emitidos' }, '409': { description: 'RUT o correo duplicado' } }
      }
    },
    '/api/v1/auth/login': {
      post: {
        tags: ['Autenticación'],
        summary: 'Autenticar usuario por RUT y clave',
        security: [],
        requestBody: { required: true, content: { 'application/json': { schema: { $ref: '#/components/schemas/LoginRequest' } } } },
        responses: { '200': { description: 'JWT Access y Refresh Token emitidos' }, '401': { description: 'Credenciales inválidas' } }
      }
    },
    '/api/v1/auth/refresh': {
      post: { tags: ['Autenticación'], summary: 'Renovar JWT con Refresh Token rotativo', security: [], responses: { '200': { description: 'Tokens renovados' } } }
    },
    '/api/v1/auth/logout': {
      post: { tags: ['Autenticación'], summary: 'Revocar Refresh Token activo', security: [], responses: { '200': { description: 'Sesión cerrada' } } }
    },
    '/api/v1/auth/me': {
      get: { tags: ['Autenticación'], summary: 'Obtener perfil del usuario autenticado', responses: { '200': { description: 'Perfil actual' } } }
    },
    '/api/v1/auth/usuarios': {
      get: { tags: ['Autenticación'], summary: 'Usuarios disponibles', responses: { '200': { description: 'Usuarios' } } }
    },
    '/api/v1/catalogos': {
      get: { tags: ['Catálogos'], security: [], summary: 'Todos los catálogos', responses: { '200': { description: 'Catálogos de la aplicación' } } }
    },
    '/api/v1/catalogos/centros-costo': {
      get: { tags: ['Catálogos'], security: [], summary: 'Listar hospitales y centros de costo TEQMED', responses: { '200': { description: 'Lista de centros de costo' } } }
    },
    '/api/v1/catalogos/categorias': {
      get: { tags: ['Catálogos'], security: [], summary: 'Listar categorías de gasto y topes máximos CLP', responses: { '200': { description: 'Lista de categorías' } } }
    },
    '/api/v1/rendiciones': {
      get: { tags: ['Rendiciones'], summary: 'Listar rendiciones enriquecidas con totales', responses: { '200': { description: 'Lista de rendiciones' } } },
      post: {
        tags: ['Rendiciones'],
        summary: 'Crear rendición (idempotente por UUID)',
        requestBody: { required: true, content: { 'application/json': { schema: { $ref: '#/components/schemas/RendicionInput' } } } },
        responses: { '201': { description: 'Rendición creada' } }
      }
    },
    '/api/v1/rendiciones/sync': {
      put: {
        tags: ['Rendiciones'],
        summary: 'Upsert idempotente Outbox de rendición por idempotencyKey',
        requestBody: { required: true, content: { 'application/json': { schema: { $ref: '#/components/schemas/RendicionInput' } } } },
        responses: { '200': { description: 'Sincronizada' }, '201': { description: 'Creada' } }
      }
    },
    '/api/v1/rendiciones/key/{idempotencyKey}': {
      parameters: [{ in: 'path', name: 'idempotencyKey', required: true, schema: { type: 'string' } }],
      get: { tags: ['Rendiciones'], summary: 'Buscar por clave de sincronización', responses: { '200': { description: 'Rendición' }, '404': { description: 'No encontrada' } } }
    },
    '/api/v1/rendiciones/{id}': {
      parameters: [{ in: 'path', name: 'id', required: true, schema: { type: 'integer' } }],
      get: { tags: ['Rendiciones'], summary: 'Detalle de rendición con gastos y bitácora de auditoría', responses: { '200': { description: 'Detalle de rendición' } } },
      put: { tags: ['Rendiciones'], summary: 'Editar cabecera de rendición', responses: { '200': { description: 'Rendición actualizada' } } },
      delete: { tags: ['Rendiciones'], summary: 'Eliminar rendición en BORRADOR', responses: { '200': { description: 'Rendición eliminada' } } }
    },
    '/api/v1/rendiciones/{id}/estado': {
      parameters: [{ in: 'path', name: 'id', required: true, schema: { type: 'integer' } }],
      patch: { tags: ['Rendiciones'], summary: 'Transicionar estado según RBAC y registrar firma/auditoría', responses: { '200': { description: 'Estado actualizado' } } }
    },
    '/api/v1/rendiciones/{id}/auditoria': {
      parameters: [{ in: 'path', name: 'id', required: true, schema: { type: 'integer' } }],
      get: { tags: ['Rendiciones'], summary: 'Consultar bitácora de auditoría de una rendición', responses: { '200': { description: 'Historial de auditoría' } } }
    },
    '/api/v1/gastos': {
      get: { tags: ['Gastos'], summary: 'Listar gastos visibles para el usuario', responses: { '200': { description: 'Lista de gastos' } } },
      post: {
        tags: ['Gastos'],
        summary: 'Registrar gasto con cálculo IVA 19% y control de duplicidad RUT+Folio',
        requestBody: { required: true, content: { 'application/json': { schema: { $ref: '#/components/schemas/GastoInput' } } } },
        responses: { '201': { description: 'Gasto creado' }, '409': { description: 'Comprobante duplicado' } }
      }
    },
    '/api/v1/gastos/sync': {
      put: {
        tags: ['Gastos'],
        summary: 'Upsert idempotente Outbox de gasto por idempotencyKey',
        requestBody: { required: true, content: { 'application/json': { schema: { $ref: '#/components/schemas/GastoInput' } } } },
        responses: { '200': { description: 'Sincronizado' }, '201': { description: 'Creado' } }
      }
    },
    '/api/v1/gastos/rendicion/{rendicionId}': {
      parameters: [{ in: 'path', name: 'rendicionId', required: true, schema: { type: 'integer' } }],
      get: { tags: ['Gastos'], summary: 'Listar gastos de una rendición específica', responses: { '200': { description: 'Gastos de la rendición' } } }
    },
    '/api/v1/gastos/{id}': {
      parameters: [{ in: 'path', name: 'id', required: true, schema: { type: 'integer' } }],
      get: { tags: ['Gastos'], summary: 'Obtener detalle de un gasto', responses: { '200': { description: 'Detalle del gasto' } } },
      put: { tags: ['Gastos'], summary: 'Actualizar datos de un gasto', responses: { '200': { description: 'Gasto actualizado' } } },
      delete: { tags: ['Gastos'], summary: 'Eliminar gasto por ID', responses: { '200': { description: 'Gasto eliminado' } } }
    },
    '/api/v1/gastos/key/{idempotencyKey}': {
      parameters: [{ in: 'path', name: 'idempotencyKey', required: true, schema: { type: 'string' } }],
      delete: { tags: ['Gastos'], summary: 'Eliminar gasto de forma idempotente por UUID (Outbox PENDING_DELETE)', responses: { '200': { description: 'Eliminado o ya inexistente' } } }
    },
    '/api/v1/gastos/{id}/estado': {
      parameters: [{ in: 'path', name: 'id', required: true, schema: { type: 'integer' } }],
      patch: { tags: ['Gastos'], summary: 'Aprobar, observar o rechazar un gasto individual (Supervisor / Finanzas)', responses: { '200': { description: 'Estado del gasto actualizado' } } }
    },
    '/api/v1/gastos/upload': {
      post: {
        tags: ['Gastos'], summary: 'Subir un comprobante de hasta 10 MB',
        requestBody: { required: true, content: { 'multipart/form-data': { schema: {
          type: 'object', required: ['foto'], properties: { foto: { type: 'string', format: 'binary' } }
        } } } },
        responses: {
          '201': { description: 'Archivo almacenado' },
          '413': { description: 'Tamaño excedido' },
          '415': { description: 'Formato no admitido' }
        }
      }
    },
    '/api/v1/teqruta/tramos': {
      get: { tags: ['TeqRuta'], summary: 'Catálogo de tramos interhospitalarios con coordenadas GPS', responses: { '200': { description: 'Tramos disponibles' } } }
    },
    '/api/v1/teqruta/tramos/{id}': {
      parameters: [{ in: 'path', name: 'id', required: true, schema: { type: 'string' } }],
      get: { tags: ['TeqRuta'], summary: 'Consultar un tramo', responses: { '200': { description: 'Tramo' }, '404': { description: 'No encontrado' } } }
    },
    '/api/v1/teqruta/conductores': {
      get: { tags: ['TeqRuta'], summary: 'Telemetría GPS en tiempo real de conductores de flota', responses: { '200': { description: 'Conductores activos' } } }
    },
    '/api/v1/teqruta/conductores/{id}/ubicacion': {
      parameters: [{ in: 'path', name: 'id', required: true, schema: { type: 'string' } }],
      patch: { tags: ['TeqRuta'], summary: 'Actualizar telemetría GPS de un conductor', responses: { '200': { description: 'Telemetría actualizada' } } }
    },
    '/api/v1/finanzas/resumen': {
      get: { tags: ['Finanzas y ERP'], summary: 'KPIs contables, IVA recuperable y ejecución presupuestaria por hospital', responses: { '200': { description: 'Resumen financiero' } } }
    },
    '/api/v1/finanzas/export': {
      get: { tags: ['Finanzas y ERP'], summary: 'Exportar rendiciones aprobadas/reembolsadas a CSV o JSON para ERP', responses: { '200': { description: 'Reporte ERP generado' } } }
    }
  }
};

export function renderSwaggerHtml(): string {
  return `<!DOCTYPE html>
<html lang="es">
<head>
  <meta charset="UTF-8" />
  <title>TEQMED SpA - TeqGastos API Docs</title>
  <link rel="stylesheet" href="https://unpkg.com/swagger-ui-dist@5/swagger-ui.css" />
  <style>body { margin: 0; background: #fafafa; }</style>
</head>
<body>
  <div id="swagger-ui"></div>
  <script src="https://unpkg.com/swagger-ui-dist@5/swagger-ui-bundle.js"></script>
  <script>
    window.onload = () => {
      window.ui = SwaggerUIBundle({
        url: '/api/v1/openapi.json',
        dom_id: '#swagger-ui',
        deepLinking: true,
        persistAuthorization: true
      });
    };
  </script>
</body>
</html>`;
}
