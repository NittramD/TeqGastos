import { Request, Response } from 'express';
import {
  db,
  Gasto,
  ESTADOS_GASTO_VALIDOS,
  EstadoGasto,
  normalizeEstadoGasto,
  normalizeFormaPago,
  normalizeRut,
  normalizeTipoMoneda
} from '../db/database';

function calcularDesgloseIva(montoClp: number, esFacturaAfecta: boolean) {
  if (esFacturaAfecta) {
    const montoNetoClp = Math.round(montoClp / 1.19);
    const montoIvaClp = montoClp - montoNetoClp;
    return { montoNetoClp, montoIvaClp };
  }
  return { montoNetoClp: montoClp, montoIvaClp: 0 };
}

export const getAllGastos = async (req: Request, res: Response): Promise<void> => {
  try {
    const data = db.getData();
    const user = req.user;
    let gastos = [...data.gastos];

    if (user && user.rol === 'TECNICO') {
      const ownRendicionIds = new Set(
        data.rendiciones
          .filter((r) => normalizeRut(r.tecnicoRut) === normalizeRut(user.rut))
          .map((r) => r.id)
      );
      gastos = gastos.filter((g) => ownRendicionIds.has(g.rendicionId));
    }

    res.json({
      success: true,
      gastos: gastos.sort((a, b) => b.createdAt - a.createdAt)
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const getGastoById = async (req: Request, res: Response): Promise<void> => {
  try {
    const id = parseInt(req.params.id, 10);
    const gasto = db.getData().gastos.find((g) => g.id === id);
    if (!gasto) {
      res.status(404).json({ success: false, error: 'Gasto no encontrado' });
      return;
    }
    res.json({ success: true, gasto });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const getGastosByRendicion = async (req: Request, res: Response): Promise<void> => {
  try {
    const rendicionId = parseInt(req.params.rendicionId, 10);
    const data = db.getData();
    const gastos = data.gastos
      .filter((g) => g.rendicionId === rendicionId)
      .sort((a, b) => b.createdAt - a.createdAt);

    res.json({
      success: true,
      gastos
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const createGasto = async (req: Request, res: Response): Promise<void> => {
  try {
    const {
      rendicionId,
      rendicionIdempotencyKey,
      categoriaId,
      categoriaNombre: bodyCatNombre,
      fechaGasto,
      rutProveedor,
      nombreProveedor,
      nroComprobante,
      montoClp,
      tipoMoneda = 'CLP',
      montoOriginal,
      tasaConversion = 1.0,
      formaPago = 'REEMBOLSO_PROPIO',
      estado,
      fotoComprobanteUri,
      fotoComprobanteUrl,
      justificacionTope,
      observacionSupervisor,
      origenTeqRuta = false,
      ubicacionGps,
      esFacturaAfecta = false,
      idempotencyKey: bodyKey
    } = req.body;

    const idempotencyKey = bodyKey || req.header('Idempotency-Key')?.trim();
    const data = db.getData();

    // 1. Idempotencia
    if (idempotencyKey) {
      const existing = data.gastos.find((g) => g.idempotencyKey === idempotencyKey);
      if (existing) {
        res.status(200).json({
          success: true,
          mensaje: 'Gasto ya registrado (idempotente)',
          gasto: existing
        });
        return;
      }
    }

    // Resolver rendición por idempotencyKey (prioritario para Outbox) o por ID numérico
    const rendicion = rendicionIdempotencyKey
      ? data.rendiciones.find((r) => r.idempotencyKey === rendicionIdempotencyKey) ||
        data.rendiciones.find((r) => r.id === Number(rendicionId))
      : data.rendiciones.find((r) => r.id === Number(rendicionId));

    if (!categoriaId || !montoClp || !nombreProveedor || !fechaGasto || (!rendicionId && !rendicionIdempotencyKey)) {
      res.status(400).json({
        success: false,
        error: 'rendicionId, categoriaId, montoClp, nombreProveedor y fechaGasto son obligatorios'
      });
      return;
    }

    if (!rendicion) {
      res.status(404).json({ success: false, error: 'Rendición asociada no encontrada' });
      return;
    }

    if (rendicion.estado !== 'BORRADOR' && rendicion.estado !== 'OBSERVADA' && !rendicionIdempotencyKey) {
      res.status(400).json({
        success: false,
        error: `No se pueden agregar gastos a una rendición en estado ${rendicion.estado}`
      });
      return;
    }

    // 2. Control antifraude de duplicidad: mismo RUT proveedor + folio comprobante (excepto estimaciones TeqRuta)
    if (rutProveedor && nroComprobante && !origenTeqRuta) {
      const cleanProvRut = normalizeRut(rutProveedor);
      const cleanFolio = String(nroComprobante).trim().toUpperCase();
      const duplicado = data.gastos.find(
        (g) =>
          normalizeRut(g.rutProveedor) === cleanProvRut &&
          g.nroComprobante.trim().toUpperCase() === cleanFolio
      );
      if (duplicado) {
        res.status(409).json({
          success: false,
          error: `Comprobante duplicado: ya existe el folio ${nroComprobante} para el proveedor ${rutProveedor} (Gasto #${duplicado.id})`
        });
        return;
      }
    }

    const categoria = data.categoriasGasto.find((c) => c.id === Number(categoriaId));
    const categoriaNombre = categoria ? categoria.nombre : (bodyCatNombre || 'General');

    const numMontoClp = Number(montoClp);
    const numMontoOriginal = Number(montoOriginal) || numMontoClp;
    const numTasa = Number(tasaConversion) || 1.0;
    const { montoNetoClp, montoIvaClp } = calcularDesgloseIva(numMontoClp, Boolean(esFacturaAfecta));

    const nextId = data.gastos.length > 0
      ? Math.max(...data.gastos.map((g) => g.id)) + 1
      : 1;

    const now = Date.now();

    const nuevoGasto: Gasto = {
      id: nextId,
      rendicionId: rendicion.id,
      categoriaId: Number(categoriaId),
      categoriaNombre,
      fechaGasto,
      rutProveedor: rutProveedor || '76.123.456-7',
      nombreProveedor: String(nombreProveedor).trim(),
      nroComprobante: nroComprobante ? String(nroComprobante).trim() : `COMP-${nextId}`,
      montoClp: numMontoClp,
      tipoMoneda: normalizeTipoMoneda(tipoMoneda),
      montoOriginal: numMontoOriginal,
      tasaConversion: numTasa,
      formaPago: normalizeFormaPago(formaPago),
      estado: estado ? normalizeEstadoGasto(estado) : 'REGISTRADO',
      fotoComprobanteUri,
      fotoComprobanteUrl,
      justificacionTope,
      observacionSupervisor,
      origenTeqRuta: Boolean(origenTeqRuta),
      ubicacionGps,
      esFacturaAfecta: Boolean(esFacturaAfecta),
      montoNetoClp,
      montoIvaClp,
      idempotencyKey: idempotencyKey || `gasto-${now}-${nextId}`,
      createdAt: now,
      lastModified: now
    };

    data.gastos.push(nuevoGasto);
    rendicion.lastModified = now;

    db.save();

    res.status(201).json({
      success: true,
      gasto: nuevoGasto,
      topeAlerta: categoria && numMontoClp > categoria.topeMaximoClp
        ? `Alerta: El monto ($${numMontoClp.toLocaleString('es-CL')}) supera el tope de la categoría ($${categoria.topeMaximoClp.toLocaleString('es-CL')})`
        : null
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

/**
 * Endpoint Outbox Upsert por idempotencyKey para sincronizar gastos creados o editados offline.
 */
export const syncGastoOutbox = async (req: Request, res: Response): Promise<void> => {
  try {
    const idempotencyKey = req.body.idempotencyKey || req.header('Idempotency-Key')?.trim();
    if (!idempotencyKey) {
      res.status(400).json({ success: false, error: 'idempotencyKey es obligatorio para sincronización Outbox' });
      return;
    }

    const data = db.getData();
    const existing = data.gastos.find((g) => g.idempotencyKey === idempotencyKey);

    if (!existing) {
      await createGasto(req, res);
      return;
    }

    const {
      categoriaId,
      categoriaNombre,
      fechaGasto,
      rutProveedor,
      nombreProveedor,
      nroComprobante,
      montoClp,
      tipoMoneda,
      montoOriginal,
      tasaConversion,
      formaPago,
      estado,
      fotoComprobanteUri,
      fotoComprobanteUrl,
      justificacionTope,
      observacionSupervisor,
      origenTeqRuta,
      ubicacionGps,
      esFacturaAfecta
    } = req.body;

    if (categoriaId !== undefined) {
      const cat = data.categoriasGasto.find((c) => c.id === Number(categoriaId));
      existing.categoriaId = cat ? cat.id : Number(categoriaId);
      existing.categoriaNombre = cat ? cat.nombre : (categoriaNombre || existing.categoriaNombre);
    }
    if (fechaGasto !== undefined) existing.fechaGasto = fechaGasto;
    if (rutProveedor !== undefined) existing.rutProveedor = rutProveedor;
    if (nombreProveedor !== undefined) existing.nombreProveedor = nombreProveedor;
    if (nroComprobante !== undefined) existing.nroComprobante = nroComprobante;
    if (tipoMoneda !== undefined) existing.tipoMoneda = normalizeTipoMoneda(tipoMoneda);
    if (tasaConversion !== undefined) existing.tasaConversion = Number(tasaConversion) || 1.0;
    if (formaPago !== undefined) existing.formaPago = normalizeFormaPago(formaPago);
    if (estado !== undefined) existing.estado = normalizeEstadoGasto(estado);
    if (fotoComprobanteUri !== undefined) existing.fotoComprobanteUri = fotoComprobanteUri;
    if (fotoComprobanteUrl !== undefined) existing.fotoComprobanteUrl = fotoComprobanteUrl;
    if (justificacionTope !== undefined) existing.justificacionTope = justificacionTope;
    if (observacionSupervisor !== undefined) existing.observacionSupervisor = observacionSupervisor;
    if (origenTeqRuta !== undefined) existing.origenTeqRuta = Boolean(origenTeqRuta);
    if (ubicacionGps !== undefined) existing.ubicacionGps = ubicacionGps;
    if (esFacturaAfecta !== undefined) existing.esFacturaAfecta = Boolean(esFacturaAfecta);

    if (montoClp !== undefined) {
      existing.montoClp = Number(montoClp);
      existing.montoOriginal = montoOriginal !== undefined ? Number(montoOriginal) : Number(montoClp);
    }

    const { montoNetoClp, montoIvaClp } = calcularDesgloseIva(existing.montoClp, existing.esFacturaAfecta);
    existing.montoNetoClp = montoNetoClp;
    existing.montoIvaClp = montoIvaClp;
    existing.lastModified = Date.now();

    db.save();

    res.json({
      success: true,
      mensaje: 'Gasto sincronizado (actualizado)',
      gasto: existing
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const updateGasto = async (req: Request, res: Response): Promise<void> => {
  try {
    const id = parseInt(req.params.id, 10);
    const data = db.getData();
    const gasto = data.gastos.find((g) => g.id === id);

    if (!gasto) {
      res.status(404).json({ success: false, error: 'Gasto no encontrado' });
      return;
    }

    const {
      categoriaId,
      fechaGasto,
      rutProveedor,
      nombreProveedor,
      nroComprobante,
      montoClp,
      montoOriginal,
      tipoMoneda,
      tasaConversion,
      formaPago,
      esFacturaAfecta,
      justificacionTope,
      fotoComprobanteUri,
      fotoComprobanteUrl,
      ubicacionGps
    } = req.body;

    // Validar duplicidad si cambian RUT o folio
    const candidateRut = rutProveedor !== undefined ? rutProveedor : gasto.rutProveedor;
    const candidateFolio = nroComprobante !== undefined ? nroComprobante : gasto.nroComprobante;
    if (candidateRut && candidateFolio) {
      const duplicado = data.gastos.find(
        (g) =>
          g.id !== id &&
          normalizeRut(g.rutProveedor) === normalizeRut(candidateRut) &&
          g.nroComprobante.trim().toUpperCase() === String(candidateFolio).trim().toUpperCase()
      );
      if (duplicado) {
        res.status(409).json({
          success: false,
          error: `Comprobante duplicado con Gasto #${duplicado.id}`
        });
        return;
      }
    }

    if (categoriaId !== undefined) {
      const cat = data.categoriasGasto.find((c) => c.id === Number(categoriaId));
      if (cat) {
        gasto.categoriaId = cat.id;
        gasto.categoriaNombre = cat.nombre;
      }
    }

    if (fechaGasto !== undefined) gasto.fechaGasto = fechaGasto;
    if (rutProveedor !== undefined) gasto.rutProveedor = rutProveedor;
    if (nombreProveedor !== undefined) gasto.nombreProveedor = nombreProveedor;
    if (nroComprobante !== undefined) gasto.nroComprobante = nroComprobante;
    if (formaPago !== undefined) gasto.formaPago = normalizeFormaPago(formaPago);
    if (tipoMoneda !== undefined) gasto.tipoMoneda = normalizeTipoMoneda(tipoMoneda);
    if (tasaConversion !== undefined) gasto.tasaConversion = Number(tasaConversion) || 1.0;
    if (justificacionTope !== undefined) gasto.justificacionTope = justificacionTope;
    if (fotoComprobanteUri !== undefined) gasto.fotoComprobanteUri = fotoComprobanteUri;
    if (fotoComprobanteUrl !== undefined) gasto.fotoComprobanteUrl = fotoComprobanteUrl;
    if (ubicacionGps !== undefined) gasto.ubicacionGps = ubicacionGps;
    if (esFacturaAfecta !== undefined) gasto.esFacturaAfecta = Boolean(esFacturaAfecta);

    if (montoClp !== undefined) {
      gasto.montoClp = Number(montoClp);
      gasto.montoOriginal = montoOriginal !== undefined ? Number(montoOriginal) : Number(montoClp);
    }

    const { montoNetoClp, montoIvaClp } = calcularDesgloseIva(gasto.montoClp, gasto.esFacturaAfecta);
    gasto.montoNetoClp = montoNetoClp;
    gasto.montoIvaClp = montoIvaClp;
    gasto.lastModified = Date.now();

    db.save();

    res.json({
      success: true,
      gasto
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const updateEstadoGasto = async (req: Request, res: Response): Promise<void> => {
  try {
    const id = parseInt(req.params.id, 10);
    const { nuevoEstado, observacionSupervisor } = req.body;
    const user = req.user!;

    if (user.rol !== 'SUPERVISOR' && user.rol !== 'FINANZAS') {
      res.status(403).json({
        success: false,
        error: 'Solo jefatura o finanzas puede revisar el estado de un gasto'
      });
      return;
    }

    const upper = String(nuevoEstado || '').trim().toUpperCase() as EstadoGasto;
    if (!ESTADOS_GASTO_VALIDOS.includes(upper)) {
      res.status(400).json({
        success: false,
        error: `Estado de gasto inválido. Opciones: ${ESTADOS_GASTO_VALIDOS.join(', ')}`
      });
      return;
    }

    const data = db.getData();
    const gasto = data.gastos.find((g) => g.id === id);
    if (!gasto) {
      res.status(404).json({ success: false, error: 'Gasto no encontrado' });
      return;
    }

    const estadoAnterior = gasto.estado;
    gasto.estado = upper;
    if (observacionSupervisor !== undefined) {
      gasto.observacionSupervisor = observacionSupervisor;
    }
    gasto.lastModified = Date.now();

    const nextAuditId = data.auditoria.length > 0
      ? Math.max(...data.auditoria.map((a) => a.id)) + 1
      : 1;

    data.auditoria.push({
      id: nextAuditId,
      rendicionId: gasto.rendicionId,
      usuarioNombre: user.nombre,
      usuarioRut: user.rut,
      accion: `GASTO_${upper}`,
      detalle: `Comprobante ${gasto.nroComprobante} (${gasto.categoriaNombre}) pasó de ${estadoAnterior} a ${upper}${observacionSupervisor ? ` - Obs: ${observacionSupervisor}` : ''}`,
      fechaHora: new Date().toISOString(),
      timestamp: Date.now()
    });

    db.save();

    res.json({
      success: true,
      gasto
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const deleteGasto = async (req: Request, res: Response): Promise<void> => {
  try {
    const id = parseInt(req.params.id, 10);
    const data = db.getData();
    const index = data.gastos.findIndex((g) => g.id === id);

    if (index === -1) {
      res.status(404).json({ success: false, error: 'Gasto no encontrado' });
      return;
    }

    data.gastos.splice(index, 1);
    db.save();

    res.json({ success: true, message: 'Gasto eliminado con éxito' });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const deleteGastoByKey = async (req: Request, res: Response): Promise<void> => {
  try {
    const { idempotencyKey } = req.params;
    const data = db.getData();
    const index = data.gastos.findIndex((g) => g.idempotencyKey === idempotencyKey);

    if (index !== -1) {
      data.gastos.splice(index, 1);
      db.save();
    }

    // Idempotente: retorna 200 tanto si lo eliminó como si ya no existía
    res.json({
      success: true,
      deleted: index !== -1,
      message: index !== -1 ? 'Gasto eliminado por idempotencyKey' : 'Gasto ya no existía (idempotente)'
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const uploadComprobante = async (req: Request, res: Response): Promise<void> => {
  try {
    if (!req.file) {
      res.status(400).json({ success: false, error: 'No se subió ningún archivo' });
      return;
    }

    const host = req.get('host') || 'localhost:3000';
    const protocol = req.protocol;
    const fileUrl = `${protocol}://${host}/uploads/${req.file.filename}`;

    res.status(201).json({
      success: true,
      filename: req.file.filename,
      originalName: req.file.originalname,
      size: req.file.size,
      mimeType: req.file.mimetype,
      url: fileUrl
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};
