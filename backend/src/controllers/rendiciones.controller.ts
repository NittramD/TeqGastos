import { Request, Response } from 'express';
import {
  db,
  Rendicion,
  Auditoria,
  Gasto,
  ESTADOS_RENDICION_VALIDOS,
  EstadoRendicion,
  normalizeEstadoRendicion,
  normalizeFormaPago,
  normalizeRut
} from '../db/database';

export function buildRendicionSummaries(rendicion: Rendicion, allGastos: Gasto[]) {
  const gastos = allGastos.filter((g) => g.rendicionId === rendicion.id);
  const totalRendido = gastos.reduce((sum, g) => sum + g.montoClp, 0);
  const montoReembolso = gastos
    .filter((g) => normalizeFormaPago(g.formaPago) === 'REEMBOLSO_PROPIO')
    .reduce((sum, g) => sum + g.montoClp, 0);
  const montoTarjetaCorp = gastos
    .filter((g) => normalizeFormaPago(g.formaPago) === 'TARJETA_CORPORATIVA')
    .reduce((sum, g) => sum + g.montoClp, 0);
  const montoFondoRendir = gastos
    .filter((g) => normalizeFormaPago(g.formaPago) === 'FONDO_POR_RENDIR')
    .reduce((sum, g) => sum + g.montoClp, 0);
  const saldoFondo = rendicion.fondoInicial - montoFondoRendir;
  const cantidadGastosObservados = gastos.filter((g) => g.estado === 'OBSERVADO').length;

  return {
    gastos,
    cantidadGastos: gastos.length,
    totalRendido,
    montoReembolso,
    montoTarjetaCorp,
    montoFondoRendir,
    saldoFondo,
    cantidadGastosObservados,
    tieneObservaciones: cantidadGastosObservados > 0
  };
}

export const getRendiciones = async (req: Request, res: Response): Promise<void> => {
  try {
    const data = db.getData();
    const user = req.user;
    let list = [...data.rendiciones].sort((a, b) => b.createdAt - a.createdAt);

    // Si el usuario es técnico, solo ve sus propias rendiciones
    if (user && user.rol === 'TECNICO') {
      list = list.filter((r) => normalizeRut(r.tecnicoRut) === normalizeRut(user.rut));
    } else if (typeof req.query.tecnicoRut === 'string' && req.query.tecnicoRut.trim() !== '') {
      const targetRut = normalizeRut(req.query.tecnicoRut);
      list = list.filter((r) => normalizeRut(r.tecnicoRut) === targetRut);
    }

    if (typeof req.query.estado === 'string' && req.query.estado.trim() !== '') {
      const estadosFiltro = req.query.estado.split(',').map((s) => s.trim().toUpperCase());
      list = list.filter((r) => estadosFiltro.includes(r.estado));
    }

    const totalCount = list.length;
    const page = Math.max(1, parseInt(String(req.query.page || '1'), 10) || 1);
    const limit = req.query.limit ? Math.max(1, parseInt(String(req.query.limit), 10) || 50) : null;
    if (limit) {
      const offset = (page - 1) * limit;
      list = list.slice(offset, offset + limit);
    }

    const enriched = list.map((rendicion) => {
      const { gastos: _gastos, ...summary } = buildRendicionSummaries(rendicion, data.gastos);
      return {
        ...rendicion,
        ...summary
      };
    });

    res.json({
      success: true,
      total: totalCount,
      page,
      rendiciones: enriched
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const getRendicionById = async (req: Request, res: Response): Promise<void> => {
  try {
    const id = parseInt(req.params.id, 10);
    const data = db.getData();
    const rendicion = data.rendiciones.find((r) => r.id === id);

    if (!rendicion) {
      res.status(404).json({ success: false, error: 'Rendición no encontrada' });
      return;
    }

    if (req.user && req.user.rol === 'TECNICO' && normalizeRut(rendicion.tecnicoRut) !== normalizeRut(req.user.rut)) {
      res.status(403).json({ success: false, error: 'No tienes acceso a esta rendición' });
      return;
    }

    const summary = buildRendicionSummaries(rendicion, data.gastos);
    const auditoria = data.auditoria
      .filter((a) => a.rendicionId === id)
      .sort((a, b) => b.timestamp - a.timestamp);

    res.json({
      success: true,
      rendicion: {
        ...rendicion,
        ...summary,
        auditoria
      }
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const getRendicionByKey = async (req: Request, res: Response): Promise<void> => {
  try {
    const { idempotencyKey } = req.params;
    const data = db.getData();
    const rendicion = data.rendiciones.find((r) => r.idempotencyKey === idempotencyKey);

    if (!rendicion) {
      res.status(404).json({ success: false, error: 'Rendición no encontrada para idempotencyKey' });
      return;
    }

    const summary = buildRendicionSummaries(rendicion, data.gastos);
    const auditoria = data.auditoria
      .filter((a) => a.rendicionId === rendicion.id)
      .sort((a, b) => b.timestamp - a.timestamp);

    res.json({
      success: true,
      rendicion: {
        ...rendicion,
        ...summary,
        auditoria
      }
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const createRendicion = async (req: Request, res: Response): Promise<void> => {
  try {
    const {
      titulo,
      fechaInicio,
      fechaFin,
      centroCostoId,
      centroCostoNombre,
      fondoInicial,
      estado,
      tecnicoNombre,
      tecnicoRut,
      idempotencyKey: bodyKey
    } = req.body;

    const headerKey = req.header('Idempotency-Key')?.trim();
    const idempotencyKey = bodyKey || headerKey;

    if (!titulo || !fechaInicio || !fechaFin || !centroCostoId) {
      res.status(400).json({
        success: false,
        error: 'titulo, fechaInicio, fechaFin y centroCostoId son requeridos'
      });
      return;
    }

    const data = db.getData();

    // Idempotencia: si ya existe una con la misma clave, devolverla
    if (idempotencyKey) {
      const existing = data.rendiciones.find((r) => r.idempotencyKey === idempotencyKey);
      if (existing) {
        res.status(200).json({
          success: true,
          mensaje: 'Rendición ya registrada (idempotente)',
          rendicion: existing
        });
        return;
      }
    }

    const centro = data.centrosCosto.find((c) => c.id === Number(centroCostoId));
    const resolvedCentroId = centro ? centro.id : Number(centroCostoId);
    const resolvedCentroNombre = centro ? centro.nombre : (centroCostoNombre || 'Hospital Asociado TEQMED');

    if (!centro && !centroCostoNombre) {
      res.status(400).json({ success: false, error: 'Centro de costo no válido' });
      return;
    }

    const nextId = data.rendiciones.length > 0
      ? Math.max(...data.rendiciones.map((r) => r.id)) + 1
      : 1;

    const user = req.user!;
    const now = Date.now();
    const estadoInicial: EstadoRendicion = estado ? normalizeEstadoRendicion(estado) : 'BORRADOR';

    const nuevaRendicion: Rendicion = {
      id: nextId,
      titulo: String(titulo).trim(),
      fechaInicio,
      fechaFin,
      tecnicoNombre: tecnicoNombre || user.nombre,
      tecnicoRut: tecnicoRut || user.rut,
      centroCostoId: resolvedCentroId,
      centroCostoNombre: resolvedCentroNombre,
      fondoInicial: Number(fondoInicial) || 0,
      estado: estadoInicial,
      idempotencyKey: idempotencyKey || `rend-${now}-${nextId}`,
      createdAt: now,
      lastModified: now
    };

    data.rendiciones.push(nuevaRendicion);

    const nextAuditId = data.auditoria.length > 0
      ? Math.max(...data.auditoria.map((a) => a.id)) + 1
      : 1;

    const auditoria: Auditoria = {
      id: nextAuditId,
      rendicionId: nextId,
      usuarioNombre: user.nombre,
      usuarioRut: user.rut,
      accion: 'CREACION',
      detalle: `Rendición creada en estado ${estadoInicial} con fondo asignado $${nuevaRendicion.fondoInicial}`,
      fechaHora: new Date().toISOString(),
      timestamp: now
    };
    data.auditoria.push(auditoria);

    db.save();

    res.status(201).json({
      success: true,
      rendicion: nuevaRendicion
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

/**
 * Endpoint Outbox Upsert por idempotencyKey:
 * Permite sincronizar inserciones y actualizaciones offline de forma atómica e idempotente.
 */
export const syncRendicionOutbox = async (req: Request, res: Response): Promise<void> => {
  try {
    const {
      titulo,
      fechaInicio,
      fechaFin,
      centroCostoId,
      centroCostoNombre,
      fondoInicial,
      estado,
      tecnicoNombre,
      tecnicoRut,
      firmaSupervisorBase64,
      observacionJefatura,
      idempotencyKey: bodyKey
    } = req.body;

    const idempotencyKey = bodyKey || req.header('Idempotency-Key')?.trim();
    if (!idempotencyKey) {
      res.status(400).json({ success: false, error: 'idempotencyKey es obligatorio para sincronización Outbox' });
      return;
    }

    const data = db.getData();
    const user = req.user!;
    const now = Date.now();
    const existing = data.rendiciones.find((r) => r.idempotencyKey === idempotencyKey);

    if (existing) {
      const prevEstado = existing.estado;
      if (titulo) existing.titulo = String(titulo).trim();
      if (fechaInicio) existing.fechaInicio = fechaInicio;
      if (fechaFin) existing.fechaFin = fechaFin;
      if (centroCostoId !== undefined) {
        const centro = data.centrosCosto.find((c) => c.id === Number(centroCostoId));
        existing.centroCostoId = centro ? centro.id : Number(centroCostoId);
        existing.centroCostoNombre = centro ? centro.nombre : (centroCostoNombre || existing.centroCostoNombre);
      }
      if (fondoInicial !== undefined) existing.fondoInicial = Number(fondoInicial) || 0;
      if (firmaSupervisorBase64) existing.firmaSupervisorBase64 = firmaSupervisorBase64;
      if (observacionJefatura !== undefined) existing.observacionJefatura = observacionJefatura;

      if (estado) {
        const normEstado = normalizeEstadoRendicion(estado);
        if (normEstado !== prevEstado) {
          existing.estado = normEstado;
          const nextAuditId = data.auditoria.length > 0
            ? Math.max(...data.auditoria.map((a) => a.id)) + 1
            : 1;
          data.auditoria.push({
            id: nextAuditId,
            rendicionId: existing.id,
            usuarioNombre: user.nombre,
            usuarioRut: user.rut,
            accion: `SYNC_ESTADO_${normEstado}`,
            detalle: `Sincronización Outbox: estado actualizado de ${prevEstado} a ${normEstado}`,
            fechaHora: new Date().toISOString(),
            timestamp: now
          });
        }
      }

      existing.lastModified = now;
      db.save();

      res.json({
        success: true,
        mensaje: 'Rendición sincronizada (actualizada)',
        rendicion: existing
      });
      return;
    }

    // Si no existe, delegar en creación
    await createRendicion(req, res);
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const updateRendicion = async (req: Request, res: Response): Promise<void> => {
  try {
    const id = parseInt(req.params.id, 10);
    const data = db.getData();
    const rendicion = data.rendiciones.find((r) => r.id === id);

    if (!rendicion) {
      res.status(404).json({ success: false, error: 'Rendición no encontrada' });
      return;
    }

    if (rendicion.estado !== 'BORRADOR' && rendicion.estado !== 'OBSERVADA') {
      res.status(400).json({
        success: false,
        error: `No se puede editar la cabecera en estado ${rendicion.estado}`
      });
      return;
    }

    const { titulo, fechaInicio, fechaFin, centroCostoId, fondoInicial } = req.body;
    if (titulo !== undefined) rendicion.titulo = String(titulo).trim();
    if (fechaInicio !== undefined) rendicion.fechaInicio = fechaInicio;
    if (fechaFin !== undefined) rendicion.fechaFin = fechaFin;
    if (fondoInicial !== undefined) rendicion.fondoInicial = Number(fondoInicial) || 0;
    if (centroCostoId !== undefined) {
      const centro = data.centrosCosto.find((c) => c.id === Number(centroCostoId));
      if (centro) {
        rendicion.centroCostoId = centro.id;
        rendicion.centroCostoNombre = centro.nombre;
      }
    }
    rendicion.lastModified = Date.now();
    db.save();

    res.json({
      success: true,
      rendicion
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const updateEstado = async (req: Request, res: Response): Promise<void> => {
  try {
    const id = parseInt(req.params.id, 10);
    const { nuevoEstado, firmaSupervisorBase64, observacion } = req.body;

    if (!ESTADOS_RENDICION_VALIDOS.includes(nuevoEstado)) {
      res.status(400).json({
        success: false,
        error: `Estado inválido. Opciones: ${ESTADOS_RENDICION_VALIDOS.join(', ')}`
      });
      return;
    }

    const data = db.getData();
    const rendicion = data.rendiciones.find((r) => r.id === id);

    if (!rendicion) {
      res.status(404).json({ success: false, error: 'Rendición no encontrada' });
      return;
    }

    const user = req.user!;
    const estadoAnterior = rendicion.estado;

    // Reglas RBAC de transición de estado
    if (nuevoEstado === 'ENVIADA') {
      if (user.rol !== 'TECNICO' && user.rol !== 'SUPERVISOR') {
        res.status(403).json({ success: false, error: 'Solo el técnico o supervisor puede enviar a revisión' });
        return;
      }
    } else if (
      nuevoEstado === 'APROBADA_JEFATURA' ||
      (nuevoEstado === 'OBSERVADA' && user.rol === 'SUPERVISOR') ||
      (nuevoEstado === 'RECHAZADA' && user.rol === 'SUPERVISOR')
    ) {
      if (user.rol !== 'SUPERVISOR') {
        res.status(403).json({ success: false, error: 'Solo la jefatura/supervisor puede resolver en esta etapa' });
        return;
      }
      if (nuevoEstado === 'APROBADA_JEFATURA' && firmaSupervisorBase64) {
        rendicion.firmaSupervisorBase64 = firmaSupervisorBase64;
      }
    } else if (nuevoEstado === 'APROBADA_FINANZAS' || nuevoEstado === 'REEMBOLSADA') {
      if (user.rol !== 'FINANZAS') {
        res.status(403).json({ success: false, error: 'Solo finanzas puede aprobar contablemente o reembolsar' });
        return;
      }
    } else if (nuevoEstado === 'RECHAZADA' && user.rol !== 'SUPERVISOR' && user.rol !== 'FINANZAS') {
      res.status(403).json({ success: false, error: 'Solo jefatura o finanzas puede rechazar una rendición' });
      return;
    }

    rendicion.estado = nuevoEstado as EstadoRendicion;
    if (observacion) {
      rendicion.observacionJefatura = observacion;
    }
    rendicion.lastModified = Date.now();

    const nextAuditId = data.auditoria.length > 0
      ? Math.max(...data.auditoria.map((a) => a.id)) + 1
      : 1;

    data.auditoria.push({
      id: nextAuditId,
      rendicionId: id,
      usuarioNombre: user.nombre,
      usuarioRut: user.rut,
      accion: `CAMBIO_ESTADO_${nuevoEstado}`,
      detalle: `Estado cambió de ${estadoAnterior} a ${nuevoEstado}${observacion ? ` - Obs: ${observacion}` : ''}`,
      fechaHora: new Date().toISOString(),
      timestamp: Date.now()
    });

    db.save();

    res.json({
      success: true,
      mensaje: `Rendición actualizada a ${nuevoEstado}`,
      rendicion
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const getAuditoriaByRendicion = async (req: Request, res: Response): Promise<void> => {
  try {
    const id = parseInt(req.params.id, 10);
    const data = db.getData();
    const rendicion = data.rendiciones.find((r) => r.id === id);
    if (!rendicion) {
      res.status(404).json({ success: false, error: 'Rendición no encontrada' });
      return;
    }

    const auditoria = data.auditoria
      .filter((a) => a.rendicionId === id)
      .sort((a, b) => b.timestamp - a.timestamp);

    res.json({
      success: true,
      auditoria
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const deleteRendicion = async (req: Request, res: Response): Promise<void> => {
  try {
    const id = parseInt(req.params.id, 10);
    const data = db.getData();
    const index = data.rendiciones.findIndex((r) => r.id === id);

    if (index === -1) {
      res.status(404).json({ success: false, error: 'Rendición no encontrada' });
      return;
    }

    const rendicion = data.rendiciones[index];
    if (rendicion.estado !== 'BORRADOR') {
      res.status(400).json({
        success: false,
        error: 'Solo se pueden eliminar rendiciones en estado BORRADOR'
      });
      return;
    }

    data.gastos = data.gastos.filter((g) => g.rendicionId !== id);
    data.auditoria = data.auditoria.filter((a) => a.rendicionId !== id);
    data.rendiciones.splice(index, 1);

    db.save();

    res.json({ success: true, message: 'Rendición eliminada con éxito' });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};
