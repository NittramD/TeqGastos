# TEQMED SpA - TeqGastos Backend REST API (v1.1.0)

Servidor API REST desarrollado en **Node.js + Express + TypeScript** para el sistema corporativo de rendición de gastos biomédicos **TeqGastos** (TEQMED SpA, Macrozona Sur - Chile). Totalmente integrado con el motor Offline-First (Room + Patrón Outbox + Retrofit) de la aplicación Android.

---

## Características Principales

1. **Autenticación JWT y RBAC Corporativo**:
   - Emisión de Access Tokens (`2h`) y rotación atómica de Refresh Tokens (`7d`) compatibles con `AuthApiService.kt` y `TokenAuthenticator.kt`.
   - Cifrado de credenciales con **bcrypt** y control de acceso por rol (`TECNICO`, `SUPERVISOR`, `FINANZAS`).

2. **Sincronización Offline-First (Patrón Outbox con UUID)**:
   - Endpoints idempotentes `PUT /api/v1/rendiciones/sync`, `PUT /api/v1/gastos/sync` y `DELETE /api/v1/gastos/key/:idempotencyKey`.
   - Resolución automática de llaves foráneas entre SQLite local y servidor mediante `rendicionIdempotencyKey`.

3. **Validación Tributaria y Control Antifraude**:
   - Desglose automático en servidor de **IVA 19%** (`Neto = round(Monto / 1.19)`) para facturas afectas.
   - Bloqueo antifraude (`HTTP 409 Conflict`) de comprobantes duplicados por `rutProveedor + nroComprobante`.
   - Revisión granular de gastos individuales por Jefatura (`PATCH /api/v1/gastos/:id/estado`) y bitácora inmutable de auditoría.

4. **Módulo de Finanzas, Exportación ERP y Documentación OpenAPI 3.0**:
   - KPIs presupuestarios por hospital (`GET /api/v1/finanzas/resumen`) y exportación directa en CSV/JSON (`GET /api/v1/finanzas/export?formato=csv`).
   - Visor interactivo **Swagger UI** disponible en `http://localhost:3000/api/v1/docs`.

---

## Credenciales Oficiales Unificadas con Android (`DemoAccountsCatalog`)

Contraseña corporativa demo: `teqmed2026`

| Nombre | RUT | Rol | Correo |
| :--- | :--- | :--- | :--- |
| **Gerardo Galán** | `17.482.913-K` | `TECNICO` | `gerardo.galan@teqmed.cl` |
| **Dra. Marcela Fuentes** | `12.839.210-4` | `SUPERVISOR` | `marcela.fuentes@teqmed.cl` |
| **Roberto Cabrera** | `14.209.811-3` | `FINANZAS` | `roberto.cabrera@teqmed.cl` |

---

## Ejecución y Pruebas

```bash
cd backend
npm install
npm run build
node test-endpoints.js   # Ejecuta las 17 pruebas de integración E2E
npm run dev              # Inicia el servidor en http://0.0.0.0:3000
```

- **Local / Swagger UI**: `http://localhost:3000/api/v1/docs`
- **Android Emulator Bridge**: `http://10.0.2.2:3000/` (configurado por defecto en `RetrofitClient.kt` y editable en tiempo real desde la pantalla **Configuración** de la app).
