import fs from 'fs';
import path from 'path';
import bcrypt from 'bcryptjs';
import mysql, { Pool, RowDataPacket } from 'mysql2/promise';
import { config } from '../config/env';

export type UserRole = 'TECNICO' | 'SUPERVISOR' | 'FINANZAS';

export type EstadoRendicion =
  | 'BORRADOR'
  | 'ENVIADA'
  | 'OBSERVADA'
  | 'APROBADA_JEFATURA'
  | 'APROBADA_FINANZAS'
  | 'REEMBOLSADA'
  | 'RECHAZADA';

export type EstadoGasto =
  | 'REGISTRADO'
  | 'APROBADO'
  | 'OBSERVADO'
  | 'RECHAZADO';

export type FormaPago =
  | 'REEMBOLSO_PROPIO'
  | 'FONDO_POR_RENDIR'
  | 'TARJETA_CORPORATIVA';

export type TipoMoneda = 'CLP' | 'UF' | 'USD';

export const ESTADOS_RENDICION_VALIDOS: EstadoRendicion[] = [
  'BORRADOR',
  'ENVIADA',
  'OBSERVADA',
  'APROBADA_JEFATURA',
  'APROBADA_FINANZAS',
  'REEMBOLSADA',
  'RECHAZADA'
];

export const ESTADOS_GASTO_VALIDOS: EstadoGasto[] = [
  'REGISTRADO',
  'APROBADO',
  'OBSERVADO',
  'RECHAZADO'
];

export function normalizeRut(rut: string): string {
  return (rut || '').replace(/\./g, '').replace(/-/g, '').trim().toUpperCase();
}

export function normalizeFormaPago(raw?: string): FormaPago {
  const upper = (raw || '').trim().toUpperCase();
  if (upper === 'FONDO_POR_RENDIR') return 'FONDO_POR_RENDIR';
  if (upper === 'TARJETA_CORPORATIVA' || upper === 'TARJETA_EMPRESA') {
    return 'TARJETA_CORPORATIVA';
  }
  return 'REEMBOLSO_PROPIO';
}

export function normalizeEstadoGasto(raw?: string): EstadoGasto {
  const upper = (raw || '').trim().toUpperCase();
  if (upper === 'APROBADO') return 'APROBADO';
  if (upper === 'OBSERVADO') return 'OBSERVADO';
  if (upper === 'RECHAZADO') return 'RECHAZADO';
  return 'REGISTRADO';
}

export function normalizeEstadoRendicion(raw?: string): EstadoRendicion {
  const upper = (raw || '').trim().toUpperCase() as EstadoRendicion;
  if (ESTADOS_RENDICION_VALIDOS.includes(upper)) {
    return upper;
  }
  return 'BORRADOR';
}

export function normalizeTipoMoneda(raw?: string): TipoMoneda {
  const upper = (raw || '').trim().toUpperCase();
  if (upper === 'UF') return 'UF';
  if (upper === 'USD') return 'USD';
  return 'CLP';
}

export interface Usuario {
  id: number;
  rut: string;
  nombre: string;
  clave: string;
  rol: UserRole;
  email: string;
}

export interface CentroCosto {
  id: number;
  codigo: string;
  nombre: string;
  ciudad: string;
  presupuestoClp: number;
}

export interface CategoriaGasto {
  id: number;
  codigo: string;
  nombre: string;
  topeMaximoClp: number;
  requiereComprobante: boolean;
  icono: string;
}

export interface Gasto {
  id: number;
  rendicionId: number;
  categoriaId: number;
  categoriaNombre: string;
  fechaGasto: string;
  rutProveedor: string;
  nombreProveedor: string;
  nroComprobante: string;
  montoClp: number;
  tipoMoneda: TipoMoneda;
  montoOriginal: number;
  tasaConversion: number;
  formaPago: FormaPago;
  estado: EstadoGasto;
  fotoComprobanteUri?: string;
  fotoComprobanteUrl?: string;
  justificacionTope?: string;
  observacionSupervisor?: string;
  origenTeqRuta: boolean;
  ubicacionGps?: string;
  esFacturaAfecta: boolean;
  montoNetoClp: number;
  montoIvaClp: number;
  idempotencyKey: string;
  createdAt: number;
  lastModified: number;
}

export interface Rendicion {
  id: number;
  titulo: string;
  fechaInicio: string;
  fechaFin: string;
  tecnicoNombre: string;
  tecnicoRut: string;
  centroCostoId: number;
  centroCostoNombre: string;
  fondoInicial: number;
  estado: EstadoRendicion;
  firmaSupervisorBase64?: string;
  observacionJefatura?: string;
  idempotencyKey: string;
  createdAt: number;
  lastModified: number;
}

export interface Auditoria {
  id: number;
  rendicionId: number;
  usuarioNombre: string;
  usuarioRut: string;
  accion: string;
  detalle: string;
  fechaHora: string;
  timestamp: number;
}

export interface CoordenadaGps {
  lat: number;
  lng: number;
  etiqueta?: string;
}

export interface TrasladoTeqRuta {
  id: string;
  tramo: string;
  kilometros: number;
  peajesClp: number;
  combustibleClp: number;
  fecha: string;
  origenNombre: string;
  origenLat: number;
  origenLng: number;
  destinoNombre: string;
  destinoLat: number;
  destinoLng: number;
  puntosRuta: CoordenadaGps[];
  peajesDetalle: string[];
  tiempoEstimado: string;
}

export interface ConductorFlota {
  id: string;
  nombre: string;
  rut: string;
  vehiculo: string;
  patente: string;
  tramoId: string;
  estado: 'EN_RUTA' | 'EN_PEAJE' | 'EN_HOSPITAL' | 'DETENIDO';
  lat: number;
  lng: number;
  velocidadKmh: number;
  progreso: number;
  especialidad: string;
  ultimaActualizacion: number;
}

// Pool de conexiones MySQL / MariaDB (XAMPP)
export const pool: Pool = mysql.createPool({
  host: config.db.host,
  port: config.db.port,
  user: config.db.user,
  password: config.db.password,
  database: config.db.database,
  waitForConnections: true,
  connectionLimit: 10,
  queueLimit: 0,
  charset: 'utf8mb4'
});

// ============================================================================
// Mapeadores de filas SQL (snake_case) -> DTOs API (camelCase)
// ============================================================================

export function mapUsuarioRow(row: RowDataPacket): Usuario {
  return {
    id: Number(row.id),
    rut: String(row.rut),
    nombre: String(row.nombre),
    clave: String(row.clave),
    rol: row.rol as UserRole,
    email: String(row.email)
  };
}

export function mapCentroCostoRow(row: RowDataPacket): CentroCosto {
  return {
    id: Number(row.id),
    codigo: String(row.codigo),
    nombre: String(row.nombre),
    ciudad: String(row.ciudad),
    presupuestoClp: Number(row.presupuesto_clp)
  };
}

export function mapCategoriaRow(row: RowDataPacket): CategoriaGasto {
  return {
    id: Number(row.id),
    codigo: String(row.codigo),
    nombre: String(row.nombre),
    topeMaximoClp: Number(row.tope_maximo_clp),
    requiereComprobante: Boolean(row.requiere_comprobante),
    icono: String(row.icono || 'receipt')
  };
}

export function mapRendicionRow(row: RowDataPacket): Rendicion {
  return {
    id: Number(row.id),
    titulo: String(row.titulo),
    fechaInicio: String(row.fecha_inicio),
    fechaFin: String(row.fecha_fin),
    tecnicoNombre: String(row.tecnico_nombre),
    tecnicoRut: String(row.tecnico_rut),
    centroCostoId: Number(row.centro_costo_id),
    centroCostoNombre: String(row.centro_costo_nombre),
    fondoInicial: Number(row.fondo_inicial),
    estado: normalizeEstadoRendicion(row.estado),
    firmaSupervisorBase64: row.firma_supervisor_base64 ?? undefined,
    observacionJefatura: row.observacion_jefatura ?? undefined,
    idempotencyKey: String(row.idempotency_key),
    createdAt: Number(row.created_at),
    lastModified: Number(row.last_modified)
  };
}

export function mapGastoRow(row: RowDataPacket): Gasto {
  return {
    id: Number(row.id),
    rendicionId: Number(row.rendicion_id),
    categoriaId: Number(row.categoria_id),
    categoriaNombre: String(row.categoria_nombre),
    fechaGasto: String(row.fecha_gasto),
    rutProveedor: String(row.rut_proveedor),
    nombreProveedor: String(row.nombre_proveedor),
    nroComprobante: String(row.nro_comprobante),
    montoClp: Number(row.monto_clp),
    tipoMoneda: normalizeTipoMoneda(row.tipo_moneda),
    montoOriginal: Number(row.monto_original),
    tasaConversion: Number(row.tasa_conversion),
    formaPago: normalizeFormaPago(row.forma_pago),
    estado: normalizeEstadoGasto(row.estado),
    fotoComprobanteUri: row.foto_comprobante_uri ?? undefined,
    fotoComprobanteUrl: row.foto_comprobante_url ?? undefined,
    justificacionTope: row.justificacion_tope ?? undefined,
    observacionSupervisor: row.observacion_supervisor ?? undefined,
    origenTeqRuta: Boolean(row.origen_teq_ruta),
    ubicacionGps: row.ubicacion_gps ?? undefined,
    esFacturaAfecta: Boolean(row.es_factura_afecta),
    montoNetoClp: Number(row.monto_neto_clp),
    montoIvaClp: Number(row.monto_iva_clp),
    idempotencyKey: String(row.idempotency_key),
    createdAt: Number(row.created_at),
    lastModified: Number(row.last_modified)
  };
}

export function mapAuditoriaRow(row: RowDataPacket): Auditoria {
  return {
    id: Number(row.id),
    rendicionId: Number(row.rendicion_id),
    usuarioNombre: String(row.usuario_nombre),
    usuarioRut: String(row.usuario_rut),
    accion: String(row.accion),
    detalle: String(row.detalle),
    fechaHora: String(row.fecha_hora),
    timestamp: Number(row.timestamp)
  };
}

export function mapTramoRow(row: RowDataPacket): TrasladoTeqRuta {
  let puntosRuta: CoordenadaGps[] = [];
  let peajesDetalle: string[] = [];
  try {
    puntosRuta = typeof row.puntos_ruta === 'string' ? JSON.parse(row.puntos_ruta) : (row.puntos_ruta || []);
  } catch {
    puntosRuta = [];
  }
  try {
    peajesDetalle = typeof row.peajes_detalle === 'string' ? JSON.parse(row.peajes_detalle) : (row.peajes_detalle || []);
  } catch {
    peajesDetalle = [];
  }
  return {
    id: String(row.id),
    tramo: String(row.tramo),
    kilometros: Number(row.kilometros),
    peajesClp: Number(row.peajes_clp),
    combustibleClp: Number(row.combustible_clp),
    fecha: String(row.fecha),
    origenNombre: String(row.origen_nombre),
    origenLat: Number(row.origen_lat),
    origenLng: Number(row.origen_lng),
    destinoNombre: String(row.destino_nombre),
    destinoLat: Number(row.destino_lat),
    destinoLng: Number(row.destino_lng),
    puntosRuta,
    peajesDetalle,
    tiempoEstimado: String(row.tiempo_estimado)
  };
}

export function mapConductorRow(row: RowDataPacket): ConductorFlota {
  return {
    id: String(row.id),
    nombre: String(row.nombre),
    rut: String(row.rut),
    vehiculo: String(row.vehiculo),
    patente: String(row.patente),
    tramoId: String(row.tramo_id),
    estado: row.estado as ConductorFlota['estado'],
    lat: Number(row.lat),
    lng: Number(row.lng),
    velocidadKmh: Number(row.velocidad_kmh),
    progreso: Number(row.progreso),
    especialidad: String(row.especialidad),
    ultimaActualizacion: Number(row.ultima_actualizacion)
  };
}

// ============================================================================
// Inicialización de Esquema MySQL y Catálogos Base (SIN mockdata transaccional)
// ============================================================================

let initialized = false;

export async function initDatabase(): Promise<void> {
  if (initialized) return;

  // 1. Asegurar que exista la base de datos y las tablas ejecutando el script SQL
  const bootstrapConn = await mysql.createConnection({
    host: config.db.host,
    port: config.db.port,
    user: config.db.user,
    password: config.db.password,
    multipleStatements: true,
    charset: 'utf8mb4'
  });

  try {
    const schema = bootstrapConn.escapeId(config.db.database);
    const [existingTables] = await bootstrapConn.query<RowDataPacket[]>(
      `SELECT COUNT(*) AS total FROM information_schema.tables WHERE table_schema = ? AND table_name = 'centros_costo'`,
      [config.db.database]
    );
    const schemaExists = Number(existingTables[0]?.total || 0) > 0;

    const sqlPath = path.resolve(__dirname, '../../sql/teqgastos_mysql.sql');
    // El archivo también se usa desde phpMyAdmin. Al arrancar la API tanto
    // CREATE DATABASE como USE deben apuntar al mismo esquema que el pool.
    const fullSql = fs.readFileSync(sqlPath, 'utf-8')
      .replace(/`teqgastos_db`/g, () => schema);
    const sql = schemaExists ? fullSql.split('-- Catálogos Maestros')[0] : fullSql;
    await bootstrapConn.query(sql);
  } finally {
    await bootstrapConn.end();
  }

  // Semillas maestras solo si las tablas están completamente vacías
  const [ccCountRows] = await pool.query<RowDataPacket[]>('SELECT COUNT(*) AS total FROM centros_costo');
  if (Number(ccCountRows[0]?.total || 0) === 0) {
    await pool.query(
      `INSERT IGNORE INTO centros_costo (id, codigo, nombre, ciudad, presupuesto_clp) VALUES
        (1, 'CC-HRC-01', 'Hospital Regional Guillermo Grant Benavente', 'Concepción', 3500000),
        (2, 'CC-HLH-02', 'Hospital Las Higueras', 'Talcahuano', 2800000),
        (3, 'CC-CAS-03', 'Clínica Andes Salud Concepción', 'Concepción', 2400000),
        (4, 'CC-HCS-04', 'Hospital Clínico del Sur', 'Concepción', 2200000),
        (5, 'CC-HLA-05', 'Hospital Víctor Ríos Ruiz', 'Los Ángeles', 2900000),
        (6, 'CC-HRT-06', 'Hospital Dr. Hernán Henríquez Aravena', 'Temuco', 3100000)`
    );
  }

  const [catCountRows] = await pool.query<RowDataPacket[]>('SELECT COUNT(*) AS total FROM categorias_gasto');
  if (Number(catCountRows[0]?.total || 0) === 0) {
    await pool.query(
      `INSERT IGNORE INTO categorias_gasto (id, codigo, nombre, tope_maximo_clp, requiere_comprobante, icono) VALUES
        (1, 'COMB', 'Combustible', 60000, 1, 'local_gas_station'),
        (2, 'PEAJE', 'Peajes', 25000, 1, 'toll'),
        (3, 'ESTAC', 'Estacionamiento', 15000, 1, 'local_parking'),
        (4, 'ALIM', 'Alimentación', 22000, 1, 'restaurant'),
        (5, 'HOTEL', 'Alojamiento', 75000, 1, 'hotel'),
        (6, 'INSUMOS', 'Insumos Urgentes', 150000, 1, 'medical_services')`
    );
  }

  const [drvCountRows] = await pool.query<RowDataPacket[]>('SELECT COUNT(*) AS total FROM conductores_flota');
  if (Number(drvCountRows[0]?.total || 0) === 0) {
    const nowTs = Date.now();
    await pool.query(
      `INSERT IGNORE INTO conductores_flota (id, nombre, rut, vehiculo, patente, tramo_id, estado, lat, lng, velocidad_kmh, progreso, especialidad, ultima_actualizacion) VALUES
        ('DRV-01', 'Gerardo Galán', '17.482.913-K', 'Toyota Hilux 4x4', 'KZ-RT-42', 'TR-01', 'EN_RUTA', -36.8850, -72.8250, 92, 0.28, 'Pabellón Quirúrgico y Anestesia', ?),
        ('DRV-02', 'Carlos Mendoza', '15.420.913-7', 'Peugeot Partner Cargo', 'LP-XJ-18', 'TR-02', 'EN_RUTA', -37.9550, -72.4340, 88, 0.52, 'Imagenología y Ecógrafos', ?),
        ('DRV-03', 'Matías Rojas', '18.312.509-2', 'Nissan NP300 Navara', 'RT-GH-91', 'TR-04', 'EN_PEAJE', -36.7450, -72.7630, 76, 0.42, 'Monitores Multiparámetro UCI', ?)`,
      [nowTs, nowTs, nowTs]
    );
  }

  // 2. Semilla mínima e idempotente de cuentas corporativas base para login (sin rendiciones ni gastos mock)
  const [userRows] = await pool.query<RowDataPacket[]>('SELECT rut FROM usuarios');
  const existingRuts = new Set(userRows.map((r) => normalizeRut(String(r.rut))));

  const salt = bcrypt.genSaltSync(10);
  const hashDemo = bcrypt.hashSync('teqmed2026', salt);
  const hashLegacy = bcrypt.hashSync('123456', salt);

  const baseUsers = [
    { rut: '17.482.913-K', nombre: 'Gerardo Galán', clave: hashDemo, rol: 'TECNICO', email: 'gerardo.galan@teqmed.cl' },
    { rut: '12.839.210-4', nombre: 'Dra. Marcela Fuentes', clave: hashDemo, rol: 'SUPERVISOR', email: 'marcela.fuentes@teqmed.cl' },
    { rut: '14.209.811-3', nombre: 'Roberto Cabrera', clave: hashDemo, rol: 'FINANZAS', email: 'roberto.cabrera@teqmed.cl' },
    { rut: '15.420.913-7', nombre: 'Carlos Mendoza', clave: hashLegacy, rol: 'TECNICO', email: 'carlos.mendoza@teqmed.cl' }
  ];

  for (const u of baseUsers) {
    if (!existingRuts.has(normalizeRut(u.rut))) {
      await pool.query(
        'INSERT IGNORE INTO usuarios (rut, nombre, clave, rol, email) VALUES (?, ?, ?, ?, ?)',
        [u.rut, u.nombre, u.clave, u.rol, u.email]
      );
    }
  }

  // 3. Catálogo operacional de tramos TeqRuta (solo si está vacío)
  const [tramosCountRows] = await pool.query<RowDataPacket[]>('SELECT COUNT(*) AS total FROM tramos_teqruta');
  if (Number(tramosCountRows[0]?.total || 0) === 0) {
    const tramosSeed: TrasladoTeqRuta[] = [
      {
        id: 'TR-01',
        tramo: 'Concepción ➔ Hospital Los Ángeles',
        kilometros: 132.5,
        peajesClp: 4900.0,
        combustibleClp: 23800.0,
        fecha: '2026-11-24',
        origenNombre: 'Base TEQMED Concepción',
        origenLat: -36.8270,
        origenLng: -73.0503,
        destinoNombre: 'Hospital Dr. Víctor Ríos Ruiz (Los Ángeles)',
        destinoLat: -37.4697,
        destinoLng: -72.3537,
        puntosRuta: [
          { lat: -36.8850, lng: -72.8250, etiqueta: 'Peaje Chaimávida (Ruta 146)' },
          { lat: -37.0340, lng: -72.4040, etiqueta: 'Enlace Cabrero / Ruta 5 Sur' },
          { lat: -37.2150, lng: -72.3830, etiqueta: 'Salto del Laja' }
        ],
        peajesDetalle: ['Peaje Chaimávida', 'Peaje Cabrero'],
        tiempoEstimado: '1h 45m'
      },
      {
        id: 'TR-02',
        tramo: 'Los Ángeles ➔ Hospital Regional Temuco',
        kilometros: 168.0,
        peajesClp: 6200.0,
        combustibleClp: 31000.0,
        fecha: '2026-11-25',
        origenNombre: 'Hospital Los Ángeles',
        origenLat: -37.4697,
        origenLng: -72.3537,
        destinoNombre: 'Hospital Dr. Hernán Henríquez Aravena (Temuco)',
        destinoLat: -38.7397,
        destinoLng: -72.5901,
        puntosRuta: [
          { lat: -37.7170, lng: -72.2410, etiqueta: 'Mulchén / Peaje Las Maicas' },
          { lat: -37.9550, lng: -72.4340, etiqueta: 'Collipulli / Viaducto Malleco' },
          { lat: -38.2320, lng: -72.3330, etiqueta: 'Victoria / Peaje Púa' },
          { lat: -38.5310, lng: -72.4410, etiqueta: 'Lautaro' }
        ],
        peajesDetalle: ['Peaje Las Maicas', 'Peaje Púa'],
        tiempoEstimado: '2h 10m'
      },
      {
        id: 'TR-03',
        tramo: 'Temuco ➔ Hospital Las Higueras Talcahuano',
        kilometros: 285.0,
        peajesClp: 9500.0,
        combustibleClp: 48500.0,
        fecha: '2026-11-26',
        origenNombre: 'Hospital Regional Temuco',
        origenLat: -38.7397,
        origenLng: -72.5901,
        destinoNombre: 'Hospital Las Higueras (Talcahuano)',
        destinoLat: -36.7410,
        destinoLng: -73.1120,
        puntosRuta: [
          { lat: -37.9550, lng: -72.4340, etiqueta: 'Collipulli' },
          { lat: -37.0340, lng: -72.4040, etiqueta: 'Enlace Cabrero' },
          { lat: -36.8270, lng: -73.0503, etiqueta: 'Concepción' }
        ],
        peajesDetalle: ['Peaje Púa', 'Peaje Las Maicas', 'Peaje Agua Amarilla'],
        tiempoEstimado: '3h 15m'
      },
      {
        id: 'TR-04',
        tramo: 'Concepción ➔ Hospital Herminda Martín Chillán',
        kilometros: 98.0,
        peajesClp: 4700.0,
        combustibleClp: 18200.0,
        fecha: '2026-11-27',
        origenNombre: 'Base TEQMED Concepción',
        origenLat: -36.8270,
        origenLng: -73.0503,
        destinoNombre: 'Hospital Clínico Herminda Martín (Chillán)',
        destinoLat: -36.6066,
        destinoLng: -72.1034,
        puntosRuta: [
          { lat: -36.7450, lng: -72.7630, etiqueta: 'Autopista del Itata / Peaje Agua Amarilla' }
        ],
        peajesDetalle: ['Peaje Agua Amarilla'],
        tiempoEstimado: '1h 15m'
      }
    ];

    for (const t of tramosSeed) {
      await pool.query(
        `INSERT IGNORE INTO tramos_teqruta
          (id, tramo, kilometros, peajes_clp, combustible_clp, fecha, origen_nombre, origen_lat, origen_lng, destino_nombre, destino_lat, destino_lng, puntos_ruta, peajes_detalle, tiempo_estimado)
         VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
        [
          t.id, t.tramo, t.kilometros, t.peajesClp, t.combustibleClp, t.fecha,
          t.origenNombre, t.origenLat, t.origenLng, t.destinoNombre, t.destinoLat, t.destinoLng,
          JSON.stringify(t.puntosRuta), JSON.stringify(t.peajesDetalle), t.tiempoEstimado
        ]
      );
    }
  }

  initialized = true;
}
