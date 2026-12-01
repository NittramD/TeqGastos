import fs from 'fs';
import path from 'path';
import bcrypt from 'bcryptjs';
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
  // REEMBOLSO_PROPIO, REEMBOLSO, EFECTIVO o default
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

export interface DatabaseSchema {
  usuarios: Usuario[];
  centrosCosto: CentroCosto[];
  categoriasGasto: CategoriaGasto[];
  rendiciones: Rendicion[];
  gastos: Gasto[];
  auditoria: Auditoria[];
  tramosTeqRuta: TrasladoTeqRuta[];
  conductoresFlota: ConductorFlota[];
  refreshTokens: { token: string; rut: string; expiresAt: number }[];
}

class JsonDatabase {
  private filePath: string;
  private data: DatabaseSchema;

  constructor(filePath: string) {
    this.filePath = filePath;
    const dir = path.dirname(this.filePath);
    if (!fs.existsSync(dir)) {
      fs.mkdirSync(dir, { recursive: true });
    }

    if (fs.existsSync(this.filePath)) {
      try {
        const raw = fs.readFileSync(this.filePath, 'utf-8');
        this.data = JSON.parse(raw);
        this.ensureSchemaIntegrity();
      } catch (_e) {
        const bakPath = `${this.filePath}.bak`;
        if (fs.existsSync(bakPath)) {
          try {
            console.warn('Recuperando base de datos desde respaldo atómico .bak...');
            this.data = JSON.parse(fs.readFileSync(bakPath, 'utf-8'));
            this.ensureSchemaIntegrity();
            this.save();
            return;
          } catch (_bakErr) {
            // Fallback a semilla
          }
        }
        console.warn('Error leyendo base de datos existente, reinicializando semilla...');
        this.data = this.getSeedData();
        this.save();
      }
    } else {
      this.data = this.getSeedData();
      this.save();
    }
  }

  private ensureSchemaIntegrity(): void {
    const seed = this.getSeedData();
    let changed = false;

    if (!Array.isArray(this.data.conductoresFlota) || this.data.conductoresFlota.length === 0) {
      this.data.conductoresFlota = seed.conductoresFlota;
      changed = true;
    }

    if (!Array.isArray(this.data.tramosTeqRuta) || this.data.tramosTeqRuta.length === 0) {
      this.data.tramosTeqRuta = seed.tramosTeqRuta;
      changed = true;
    }

    // Asegurar que existan las cuentas oficiales de cada rol unificadas con la app Android
    for (const seedUser of seed.usuarios) {
      const exists = this.data.usuarios.some(
        (u) => normalizeRut(u.rut) === normalizeRut(seedUser.rut)
      );
      if (!exists) {
        this.data.usuarios.push(seedUser);
        changed = true;
      }
    }

    // Normalizar categorías para incluir icono y requiereComprobante
    for (const cat of this.data.categoriasGasto) {
      const seedCat = seed.categoriasGasto.find((s) => s.id === cat.id);
      if (cat.requiereComprobante === undefined) {
        cat.requiereComprobante = seedCat?.requiereComprobante ?? true;
        changed = true;
      }
      if (!cat.icono) {
        cat.icono = seedCat?.icono ?? 'receipt';
        changed = true;
      }
    }

    // Normalizar rendiciones existentes
    for (const rend of this.data.rendiciones) {
      const normEstado = normalizeEstadoRendicion(rend.estado);
      if (rend.estado !== normEstado) {
        rend.estado = normEstado;
        changed = true;
      }
      if (!rend.lastModified) {
        rend.lastModified = rend.createdAt || Date.now();
        changed = true;
      }
    }

    // Normalizar gastos existentes a los enums unificados con Android (core:model)
    for (const gasto of this.data.gastos) {
      const normForma = normalizeFormaPago(gasto.formaPago);
      if (gasto.formaPago !== normForma) {
        gasto.formaPago = normForma;
        changed = true;
      }
      const normEstado = normalizeEstadoGasto(gasto.estado);
      if (gasto.estado !== normEstado) {
        gasto.estado = normEstado;
        changed = true;
      }
      const normMoneda = normalizeTipoMoneda(gasto.tipoMoneda);
      if (gasto.tipoMoneda !== normMoneda) {
        gasto.tipoMoneda = normMoneda;
        changed = true;
      }
      if (gasto.origenTeqRuta === undefined) {
        gasto.origenTeqRuta = false;
        changed = true;
      }
      if (!gasto.lastModified) {
        gasto.lastModified = gasto.createdAt || Date.now();
        changed = true;
      }
    }

    if (changed) {
      this.save();
    }
  }

  private getSeedData(): DatabaseSchema {
    const salt = bcrypt.genSaltSync(10);
    const hashClaveLegacy = bcrypt.hashSync('123456', salt);
    const hashClaveDemo = bcrypt.hashSync('teqmed2026', salt);

    return {
      usuarios: [
        {
          id: 1,
          rut: '17.482.913-K',
          nombre: 'Gerardo Galán',
          clave: hashClaveDemo,
          rol: 'TECNICO',
          email: 'gerardo.galan@teqmed.cl'
        },
        {
          id: 2,
          rut: '12.839.210-4',
          nombre: 'Dra. Marcela Fuentes',
          clave: hashClaveDemo,
          rol: 'SUPERVISOR',
          email: 'marcela.fuentes@teqmed.cl'
        },
        {
          id: 3,
          rut: '14.209.811-3',
          nombre: 'Roberto Cabrera',
          clave: hashClaveDemo,
          rol: 'FINANZAS',
          email: 'roberto.cabrera@teqmed.cl'
        },
        {
          id: 4,
          rut: '15.420.913-7',
          nombre: 'Carlos Mendoza',
          clave: hashClaveLegacy,
          rol: 'TECNICO',
          email: 'carlos.mendoza@teqmed.cl'
        }
      ],
      centrosCosto: [
        { id: 1, codigo: 'CC-HRC-01', nombre: 'Hospital Regional Guillermo Grant Benavente', ciudad: 'Concepción', presupuestoClp: 3500000 },
        { id: 2, codigo: 'CC-HLH-02', nombre: 'Hospital Las Higueras', ciudad: 'Talcahuano', presupuestoClp: 2800000 },
        { id: 3, codigo: 'CC-CAS-03', nombre: 'Clínica Andes Salud Concepción', ciudad: 'Concepción', presupuestoClp: 2400000 },
        { id: 4, codigo: 'CC-HCS-04', nombre: 'Hospital Clínico del Sur', ciudad: 'Concepción', presupuestoClp: 2200000 },
        { id: 5, codigo: 'CC-HLA-05', nombre: 'Hospital Víctor Ríos Ruiz', ciudad: 'Los Ángeles', presupuestoClp: 2900000 },
        { id: 6, codigo: 'CC-HRT-06', nombre: 'Hospital Dr. Hernán Henríquez Aravena', ciudad: 'Temuco', presupuestoClp: 3100000 }
      ],
      categoriasGasto: [
        { id: 1, codigo: 'COMB', nombre: 'Combustible', topeMaximoClp: 60000, requiereComprobante: true, icono: 'local_gas_station' },
        { id: 2, codigo: 'PEAJE', nombre: 'Peajes', topeMaximoClp: 25000, requiereComprobante: true, icono: 'toll' },
        { id: 3, codigo: 'ESTAC', nombre: 'Estacionamiento', topeMaximoClp: 15000, requiereComprobante: true, icono: 'local_parking' },
        { id: 4, codigo: 'ALIM', nombre: 'Alimentación', topeMaximoClp: 22000, requiereComprobante: true, icono: 'restaurant' },
        { id: 5, codigo: 'HOTEL', nombre: 'Alojamiento', topeMaximoClp: 75000, requiereComprobante: true, icono: 'hotel' },
        { id: 6, codigo: 'INSUMOS', nombre: 'Insumos Urgentes', topeMaximoClp: 150000, requiereComprobante: true, icono: 'medical_services' }
      ],
      rendiciones: [
        {
          id: 1,
          titulo: 'Mantención Ventiladores Mecánicos Hospital Las Higueras',
          fechaInicio: '2026-11-15',
          fechaFin: '2026-11-17',
          tecnicoNombre: 'Gerardo Galán',
          tecnicoRut: '17.482.913-K',
          centroCostoId: 2,
          centroCostoNombre: 'Hospital Las Higueras',
          fondoInicial: 80000,
          estado: 'ENVIADA',
          idempotencyKey: '7c89f5c4-2a6d-4951-872e-0a56113b2901',
          createdAt: Date.now() - 86400000 * 2,
          lastModified: Date.now() - 3600000
        },
        {
          id: 2,
          titulo: 'Calibración Máquinas de Anestesia Hospital Temuco',
          fechaInicio: '2026-11-10',
          fechaFin: '2026-11-12',
          tecnicoNombre: 'Carlos Mendoza',
          tecnicoRut: '15.420.913-7',
          centroCostoId: 6,
          centroCostoNombre: 'Hospital Dr. Hernán Henríquez Aravena',
          fondoInicial: 120000,
          estado: 'APROBADA_JEFATURA',
          idempotencyKey: '3a41b89e-55c3-4f9e-9d0b-789012345678',
          createdAt: Date.now() - 86400000 * 5,
          lastModified: Date.now() - 86400000 * 2
        }
      ],
      gastos: [
        {
          id: 1,
          rendicionId: 1,
          categoriaId: 1,
          categoriaNombre: 'Combustible',
          fechaGasto: '2026-11-15',
          rutProveedor: '99.520.000-7',
          nombreProveedor: 'Compañía de Petróleos de Chile Copec S.A.',
          nroComprobante: 'BOL-98214',
          montoClp: 28500,
          tipoMoneda: 'CLP',
          montoOriginal: 28500,
          tasaConversion: 1.0,
          formaPago: 'FONDO_POR_RENDIR',
          estado: 'REGISTRADO',
          origenTeqRuta: false,
          esFacturaAfecta: true,
          montoNetoClp: 23950,
          montoIvaClp: 4550,
          ubicacionGps: '-36.7410,-73.1120',
          idempotencyKey: 'gasto-uuid-001',
          createdAt: Date.now() - 86400000 * 2,
          lastModified: Date.now() - 86400000 * 2
        },
        {
          id: 2,
          rendicionId: 1,
          categoriaId: 2,
          categoriaNombre: 'Peajes',
          fechaGasto: '2026-11-15',
          rutProveedor: '96.852.140-5',
          nombreProveedor: 'Sociedad Concesionaria Autopistas del Itata S.A.',
          nroComprobante: 'TAG-55410',
          montoClp: 4900,
          tipoMoneda: 'CLP',
          montoOriginal: 4900,
          tasaConversion: 1.0,
          formaPago: 'FONDO_POR_RENDIR',
          estado: 'REGISTRADO',
          origenTeqRuta: true,
          esFacturaAfecta: false,
          montoNetoClp: 4900,
          montoIvaClp: 0,
          ubicacionGps: '-36.7450,-72.7630',
          idempotencyKey: 'gasto-uuid-002',
          createdAt: Date.now() - 86400000 * 2,
          lastModified: Date.now() - 86400000 * 2
        },
        {
          id: 3,
          rendicionId: 1,
          categoriaId: 4,
          categoriaNombre: 'Alimentación',
          fechaGasto: '2026-11-16',
          rutProveedor: '77.123.456-0',
          nombreProveedor: 'Restaurant y Servicios Gastronómicos El Puerto Ltda.',
          nroComprobante: 'BOL-12904',
          montoClp: 12309,
          tipoMoneda: 'CLP',
          montoOriginal: 12309,
          tasaConversion: 1.0,
          formaPago: 'REEMBOLSO_PROPIO',
          estado: 'REGISTRADO',
          origenTeqRuta: false,
          esFacturaAfecta: false,
          montoNetoClp: 12309,
          montoIvaClp: 0,
          idempotencyKey: 'gasto-uuid-003',
          createdAt: Date.now() - 86400000,
          lastModified: Date.now() - 86400000
        }
      ],
      auditoria: [
        {
          id: 1,
          rendicionId: 1,
          usuarioNombre: 'Gerardo Galán',
          usuarioRut: '17.482.913-K',
          accion: 'CREACION',
          detalle: 'Rendición creada con fondo asignado de $80.000 CLP.',
          fechaHora: '15/11/2026 08:30',
          timestamp: Date.now() - 86400000 * 2
        },
        {
          id: 2,
          rendicionId: 1,
          usuarioNombre: 'Gerardo Galán',
          usuarioRut: '17.482.913-K',
          accion: 'ENVIO',
          detalle: 'Enviados 3 comprobantes por un total rendido de $45.709 CLP a supervisión.',
          fechaHora: '17/11/2026 11:45',
          timestamp: Date.now() - 3600000
        }
      ],
      tramosTeqRuta: [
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
      ],
      conductoresFlota: [
        {
          id: 'DRV-01',
          nombre: 'Gerardo Galán',
          rut: '17.482.913-K',
          vehiculo: 'Toyota Hilux 4x4',
          patente: 'KZ-RT-42',
          tramoId: 'TR-01',
          estado: 'EN_RUTA',
          lat: -36.8850,
          lng: -72.8250,
          velocidadKmh: 92,
          progreso: 0.28,
          especialidad: 'Pabellón Quirúrgico y Anestesia',
          ultimaActualizacion: Date.now()
        },
        {
          id: 'DRV-02',
          nombre: 'Carlos Mendoza',
          rut: '15.420.913-7',
          vehiculo: 'Peugeot Partner Cargo',
          patente: 'LP-XJ-18',
          tramoId: 'TR-02',
          estado: 'EN_RUTA',
          lat: -37.9550,
          lng: -72.4340,
          velocidadKmh: 88,
          progreso: 0.52,
          especialidad: 'Imagenología y Ecógrafos',
          ultimaActualizacion: Date.now()
        },
        {
          id: 'DRV-03',
          nombre: 'Matías Rojas',
          rut: '18.312.509-2',
          vehiculo: 'Nissan NP300 Navara',
          patente: 'RT-GH-91',
          tramoId: 'TR-04',
          estado: 'EN_PEAJE',
          lat: -36.7450,
          lng: -72.7630,
          velocidadKmh: 76,
          progreso: 0.42,
          especialidad: 'Monitores Multiparámetro UCI',
          ultimaActualizacion: Date.now()
        }
      ],
      refreshTokens: []
    };
  }

  public save(): void {
    try {
      const payload = JSON.stringify(this.data, null, 2);
      const tmpPath = `${this.filePath}.tmp`;
      const bakPath = `${this.filePath}.bak`;

      if (fs.existsSync(this.filePath)) {
        fs.copyFileSync(this.filePath, bakPath);
      }
      fs.writeFileSync(tmpPath, payload, 'utf-8');
      fs.renameSync(tmpPath, this.filePath);
    } catch (e) {
      console.error('Error guardando atómicamente en archivo JSON:', e);
    }
  }

  public getData(): DatabaseSchema {
    return this.data;
  }
}

export const db = new JsonDatabase(config.dataFile);
