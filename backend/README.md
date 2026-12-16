# TEQMED SpA - TeqGastos Backend REST API (v1.2.0)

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
npm ci
npm test                 # Compila y ejecuta la suite REST en una base temporal
npm run dev              # Inicia el servidor en http://0.0.0.0:3000
```

- **Local / Swagger UI**: `http://localhost:3000/api/v1/docs`
- **Android Emulator Bridge**: `http://10.0.2.2:3000/` (configurado por defecto en `RetrofitClient.kt` y editable en tiempo real desde la pantalla **Configuración** de la app).

### Pruebas con MySQL o MariaDB

Usa una instancia local de pruebas. Configura la conexión mediante `DB_HOST`, `DB_PORT`, `DB_USER` y `DB_PASSWORD`. La cuenta de pruebas necesita permisos para crear y eliminar su esquema temporal. `npm test` reserva un nombre único, inicia Express en un puerto libre de la interfaz local y usa una carpeta temporal para los comprobantes. Al terminar elimina únicamente el esquema que creó y sus comprobantes.

La suite cubre sesiones, catálogos, rutas, rendiciones, gastos, adjuntos, comprobantes repetidos, aprobación, reembolso, exportación y borrado. Se comprueban tanto los códigos HTTP como los datos devueltos.

### Sincronización desde Android

1. Para esta prueba utiliza una base desechable en `DB_NAME`, un directorio temporal en `UPLOAD_DIR` y `NODE_ENV=test`. Usa `API_HOST=127.0.0.1` y `PORT=3098` para separar la prueba de la aplicación habitual. Compila con `npm run build` e inicia la API con `npm start`.
2. Desde la raíz del proyecto, con un emulador activo, ejecuta `.\gradlew.bat -PteqRestTest=true :app:connectedDebugAndroidTest`. La variante de pruebas tiene un identificador de aplicación distinto. La prueba de red solo se ejecuta en esa variante y verifica el entorno del servidor antes de crear registros.
3. La prueba reproduce falta de conexión, lectura fallida del comprobante, reintento, rechazo por folio duplicado, recuperación desde MySQL y eliminación. Los registros de prueba se identifican con un UUID. Descarta el directorio de archivos y la base de pruebas al terminar.

El emulador llega al equipo mediante `10.0.2.2`. Un teléfono conectado por USB puede usar `adb reverse tcp:3000 tcp:3000` y `http://127.0.0.1:3000/` en Configuración. Para quitar el reenvío usa `adb reverse --remove tcp:3000`.
