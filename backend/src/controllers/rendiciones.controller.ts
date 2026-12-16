import { Request, Response } from 'express';
import { ResultSetHeader, RowDataPacket } from 'mysql2/promise';
import {
  pool,
  mapAuditoriaRow,
  mapCentroCostoRow,
  mapGastoRow,
  mapRendicionRow,
  Rendicion,
  Gasto,
  ESTADOS_RENDICION_VALIDOS,
  EstadoRendicion,
  normalizeEstadoRendicion,
  normalizeFormaPago,
  normalizeRut
} from '../db/database';

function puedeResolver(rol: string, estado: EstadoRendicion): boolean {
  switch (estado) {
    case 'BORRADOR':
    case 'ENVIADA': return rol === 'TECNICO' || rol === 'SUPERVISOR';
    case 'OBSERVADA':
    case 'APROBADA_JEFATURA': return rol === 'SUPERVISOR';
    case 'APROBADA_FINANZAS':
    case 'REEMBOLSADA': return rol === 'FINANZAS';
    case 'RECHAZADA': return rol === 'SUPERVISOR' || rol === 'FINANZAS';
  }
}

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
    const [rendRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM rendiciones ORDER BY created_at DESC'
    );
    const [gastoRows] = await pool.query<RowDataPacket[]>('SELECT * FROM gastos');

    const user = req.user;
    let list = rendRows.map(mapRendicionRow);
    const allGastos = gastoRows.map(mapGastoRow);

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
      const { gastos: _gastos, ...summary } = buildRendicionSummaries(rendicion, allGastos);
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
    const [rows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM rendiciones WHERE id = ? LIMIT 1',
      [id]
    );

    if (rows.length === 0) {
      res.status(404).json({ success: false, error: 'Rendición no encontrada' });
      return;
    }

    const rendicion = mapRendicionRow(rows[0]);

    const [gastoRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM gastos WHERE rendicion_id = ? ORDER BY created_at DESC',
      [id]
    );
    const [auditRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM auditoria WHERE rendicion_id = ? ORDER BY timestamp DESC',
      [id]
    );

    const summary = buildRendicionSummaries(rendicion, gastoRows.map(mapGastoRow));

    res.json({
      success: true,
      rendicion: {
        ...rendicion,
        ...summary,
        auditoria: auditRows.map(mapAuditoriaRow)
      }
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const getRendicionByKey = async (req: Request, res: Response): Promise<void> => {
  try {
    const { idempotencyKey } = req.params;
    const [rows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM rendiciones WHERE idempotency_key = ? LIMIT 1',
      [idempotencyKey]
    );

    if (rows.length === 0) {
      res.status(404).json({ success: false, error: 'Rendición no encontrada para idempotencyKey' });
      return;
    }

    const rendicion = mapRendicionRow(rows[0]);
    const [gastoRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM gastos WHERE rendicion_id = ? ORDER BY created_at DESC',
      [rendicion.id]
    );
    const [auditRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM auditoria WHERE rendicion_id = ? ORDER BY timestamp DESC',
      [rendicion.id]
    );

    const summary = buildRendicionSummaries(rendicion, gastoRows.map(mapGastoRow));

    res.json({
      success: true,
      rendicion: {
        ...rendicion,
        ...summary,
        auditoria: auditRows.map(mapAuditoriaRow)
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

    if (idempotencyKey) {
      const [existingRows] = await pool.query<RowDataPacket[]>(
        'SELECT * FROM rendiciones WHERE idempotency_key = ? LIMIT 1',
        [idempotencyKey]
      );
      if (existingRows.length > 0) {
        res.status(200).json({
          success: true,
          mensaje: 'Rendición ya registrada (idempotente)',
          rendicion: mapRendicionRow(existingRows[0])
        });
        return;
      }
    }

    const [ccRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM centros_costo WHERE id = ? LIMIT 1',
      [Number(centroCostoId)]
    );
    const centro = ccRows.length > 0 ? mapCentroCostoRow(ccRows[0]) : null;
    if (!centro) {
      res.status(400).json({ success: false, error: 'Centro de costo no válido' });
      return;
    }

    const user = req.user!;
    const now = Date.now();
    const estadoInicial: EstadoRendicion = estado ? normalizeEstadoRendicion(estado) : 'BORRADOR';
    if (!puedeResolver(user.rol, estadoInicial)) {
      res.status(403).json({ success: false, error: "El rol no puede asignar este estado" });
      return;
    }
    const finalKey = idempotencyKey || `rend-${now}-${Math.floor(Math.random() * 100000)}`;
    const resolvedFondo = Number(fondoInicial) || 0;

    const [insertResult] = await pool.query<ResultSetHeader>(
      `INSERT INTO rendiciones
        (titulo, fecha_inicio, fecha_fin, tecnico_nombre, tecnico_rut, centro_costo_id, centro_costo_nombre, fondo_inicial, estado, idempotency_key, created_at, last_modified)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
      [
        String(titulo).trim(),
        fechaInicio,
        fechaFin,
        user.rol === 'TECNICO' ? user.nombre : (tecnicoNombre || user.nombre),
        user.rol === 'TECNICO' ? user.rut : (tecnicoRut || user.rut),
        centro.id,
        centro.nombre,
        resolvedFondo,
        estadoInicial,
        finalKey,
        now,
        now
      ]
    );

    const newId = insertResult.insertId;

    await pool.query(
      `INSERT INTO auditoria (rendicion_id, usuario_nombre, usuario_rut, accion, detalle, fecha_hora, timestamp)
       VALUES (?, ?, ?, ?, ?, ?, ?)`,
      [
        newId,
        user.nombre,
        user.rut,
        'CREACION',
        `Rendición creada en estado ${estadoInicial} con fondo asignado $${resolvedFondo}`,
        new Date().toISOString(),
        now
      ]
    );

    const nuevaRendicion: Rendicion = {
      id: newId,
      titulo: String(titulo).trim(),
      fechaInicio,
      fechaFin,
      tecnicoNombre: user.rol === 'TECNICO' ? user.nombre : (tecnicoNombre || user.nombre),
      tecnicoRut: user.rol === 'TECNICO' ? user.rut : (tecnicoRut || user.rut),
      centroCostoId: centro.id,
      centroCostoNombre: centro.nombre,
      fondoInicial: resolvedFondo,
      estado: estadoInicial,
      idempotencyKey: finalKey,
      createdAt: now,
      lastModified: now
    };

    res.status(201).json({
      success: true,
      rendicion: nuevaRendicion
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const syncRendicionOutbox = async (req: Request, res: Response): Promise<void> => {
  try {
    const {
      titulo,
      fechaInicio,
      fechaFin,
      centroCostoId,
      fondoInicial,
      estado,
      firmaSupervisorBase64,
      observacionJefatura,
      idempotencyKey: bodyKey
    } = req.body;

    const idempotencyKey = bodyKey || req.header('Idempotency-Key')?.trim();
    if (!idempotencyKey) {
      res.status(400).json({ success: false, error: 'idempotencyKey es obligatorio para sincronización Outbox' });
      return;
    }

    const [existingRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM rendiciones WHERE idempotency_key = ? LIMIT 1',
      [idempotencyKey]
    );

    if (existingRows.length === 0) {
      await createRendicion(req, res);
      return;
    }

    const existing = mapRendicionRow(existingRows[0]);
    const user = req.user!;
    const now = Date.now();
    const prevEstado = existing.estado;

    const newTitulo = titulo ? String(titulo).trim() : existing.titulo;
    const newFechaInicio = fechaInicio || existing.fechaInicio;
    const newFechaFin = fechaFin || existing.fechaFin;
    if (newFechaFin < newFechaInicio) {
      res.status(400).json({ success: false, error: 'La fecha final no puede ser anterior al inicio' });
      return;
    }
    let newCentroId = existing.centroCostoId;
    let newCentroNombre = existing.centroCostoNombre;

    if (centroCostoId !== undefined) {
      const [ccRows] = await pool.query<RowDataPacket[]>(
        'SELECT * FROM centros_costo WHERE id = ? LIMIT 1',
        [Number(centroCostoId)]
      );
      if (ccRows.length > 0) {
        const cc = mapCentroCostoRow(ccRows[0]);
        newCentroId = cc.id;
        newCentroNombre = cc.nombre;
      } else {
        res.status(400).json({ success: false, error: 'Centro de costo no válido' });
        return;
      }
    }

    const newFondo = fondoInicial !== undefined ? (Number(fondoInicial) || 0) : existing.fondoInicial;
    const newFirma = (user.rol === 'SUPERVISOR' && firmaSupervisorBase64) || existing.firmaSupervisorBase64 || null;
    const newObs = observacionJefatura !== undefined ? observacionJefatura : (existing.observacionJefatura || null);
    const newEstado = estado ? normalizeEstadoRendicion(estado) : existing.estado;
    if (newEstado !== prevEstado && !puedeResolver(user.rol, newEstado)) {
      res.status(403).json({ success: false, error: "El rol no puede asignar este estado" });
      return;
    }

    await pool.query(
      `UPDATE rendiciones
       SET titulo = ?, fecha_inicio = ?, fecha_fin = ?, centro_costo_id = ?, centro_costo_nombre = ?,
           fondo_inicial = ?, estado = ?, firma_supervisor_base64 = ?, observacion_jefatura = ?, last_modified = ?
       WHERE id = ?`,
      [
        newTitulo, newFechaInicio, newFechaFin, newCentroId, newCentroNombre,
        newFondo, newEstado, newFirma, newObs, now, existing.id
      ]
    );

    if (newEstado !== prevEstado) {
      await pool.query(
        `INSERT INTO auditoria (rendicion_id, usuario_nombre, usuario_rut, accion, detalle, fecha_hora, timestamp)
         VALUES (?, ?, ?, ?, ?, ?, ?)`,
        [
          existing.id,
          user.nombre,
          user.rut,
          `SYNC_ESTADO_${newEstado}`,
          `Sincronización Outbox: estado actualizado de ${prevEstado} a ${newEstado}`,
          new Date().toISOString(),
          now
        ]
      );
    }

    const [updatedRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM rendiciones WHERE id = ? LIMIT 1',
      [existing.id]
    );

    res.json({
      success: true,
      mensaje: 'Rendición sincronizada (actualizada)',
      rendicion: mapRendicionRow(updatedRows[0])
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const updateRendicion = async (req: Request, res: Response): Promise<void> => {
  try {
    const id = parseInt(req.params.id, 10);
    const [rows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM rendiciones WHERE id = ? LIMIT 1',
      [id]
    );

    if (rows.length === 0) {
      res.status(404).json({ success: false, error: 'Rendición no encontrada' });
      return;
    }

    const rendicion = mapRendicionRow(rows[0]);

    if (rendicion.estado !== 'BORRADOR' && rendicion.estado !== 'OBSERVADA') {
      res.status(400).json({
        success: false,
        error: `No se puede editar la cabecera en estado ${rendicion.estado}`
      });
      return;
    }

    const { titulo, fechaInicio, fechaFin, centroCostoId, fondoInicial } = req.body;
    const newTitulo = titulo !== undefined ? String(titulo).trim() : rendicion.titulo;
    const newFechaInicio = fechaInicio !== undefined ? fechaInicio : rendicion.fechaInicio;
    const newFechaFin = fechaFin !== undefined ? fechaFin : rendicion.fechaFin;
    if (newFechaFin < newFechaInicio) {
      res.status(400).json({ success: false, error: 'La fecha final no puede ser anterior al inicio' });
      return;
    }
    const newFondo = fondoInicial !== undefined ? (Number(fondoInicial) || 0) : rendicion.fondoInicial;
    let newCentroId = rendicion.centroCostoId;
    let newCentroNombre = rendicion.centroCostoNombre;

    if (centroCostoId !== undefined) {
      const [ccRows] = await pool.query<RowDataPacket[]>(
        'SELECT * FROM centros_costo WHERE id = ? LIMIT 1',
        [Number(centroCostoId)]
      );
      if (ccRows.length > 0) {
        const cc = mapCentroCostoRow(ccRows[0]);
        newCentroId = cc.id;
        newCentroNombre = cc.nombre;
      } else {
        res.status(400).json({ success: false, error: 'Centro de costo no válido' });
        return;
      }
    }

    const now = Date.now();
    await pool.query(
      `UPDATE rendiciones
       SET titulo = ?, fecha_inicio = ?, fecha_fin = ?, centro_costo_id = ?, centro_costo_nombre = ?, fondo_inicial = ?, last_modified = ?
       WHERE id = ?`,
      [newTitulo, newFechaInicio, newFechaFin, newCentroId, newCentroNombre, newFondo, now, id]
    );

    const [updatedRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM rendiciones WHERE id = ? LIMIT 1',
      [id]
    );

    res.json({
      success: true,
      rendicion: mapRendicionRow(updatedRows[0])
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

    const [rows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM rendiciones WHERE id = ? LIMIT 1',
      [id]
    );

    if (rows.length === 0) {
      res.status(404).json({ success: false, error: 'Rendición no encontrada' });
      return;
    }

    const rendicion = mapRendicionRow(rows[0]);
    const user = req.user!;
    const estadoAnterior = rendicion.estado;
    if (nuevoEstado !== estadoAnterior && !puedeResolver(user.rol, nuevoEstado)) {
      res.status(403).json({ success: false, error: 'El rol no puede asignar este estado' });
      return;
    }
    const newFirma = user.rol === 'SUPERVISOR' && nuevoEstado === 'APROBADA_JEFATURA' && firmaSupervisorBase64
      ? firmaSupervisorBase64 : (rendicion.firmaSupervisorBase64 || null);

    const newObs = observacion ? observacion : (rendicion.observacionJefatura || null);
    const now = Date.now();

    await pool.query(
      `UPDATE rendiciones
       SET estado = ?, firma_supervisor_base64 = ?, observacion_jefatura = ?, last_modified = ?
       WHERE id = ?`,
      [nuevoEstado, newFirma, newObs, now, id]
    );

    await pool.query(
      `INSERT INTO auditoria (rendicion_id, usuario_nombre, usuario_rut, accion, detalle, fecha_hora, timestamp)
       VALUES (?, ?, ?, ?, ?, ?, ?)`,
      [
        id,
        user.nombre,
        user.rut,
        `CAMBIO_ESTADO_${nuevoEstado}`,
        `Estado cambió de ${estadoAnterior} a ${nuevoEstado}${observacion ? ` - Obs: ${observacion}` : ''}`,
        new Date().toISOString(),
        now
      ]
    );

    const [updatedRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM rendiciones WHERE id = ? LIMIT 1',
      [id]
    );

    res.json({
      success: true,
      mensaje: `Rendición actualizada a ${nuevoEstado}`,
      rendicion: mapRendicionRow(updatedRows[0])
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const getAuditoriaByRendicion = async (req: Request, res: Response): Promise<void> => {
  try {
    const id = parseInt(req.params.id, 10);
    const [rendRows] = await pool.query<RowDataPacket[]>(
      'SELECT id FROM rendiciones WHERE id = ? LIMIT 1',
      [id]
    );
    if (rendRows.length === 0) {
      res.status(404).json({ success: false, error: 'Rendición no encontrada' });
      return;
    }

    const [auditRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM auditoria WHERE rendicion_id = ? ORDER BY timestamp DESC',
      [id]
    );

    res.json({
      success: true,
      auditoria: auditRows.map(mapAuditoriaRow)
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const deleteRendicion = async (req: Request, res: Response): Promise<void> => {
  try {
    const id = parseInt(req.params.id, 10);
    const [rows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM rendiciones WHERE id = ? LIMIT 1',
      [id]
    );

    if (rows.length === 0) {
      res.status(404).json({ success: false, error: 'Rendición no encontrada' });
      return;
    }

    const rendicion = mapRendicionRow(rows[0]);
    if (rendicion.estado !== 'BORRADOR') {
      res.status(400).json({
        success: false,
        error: 'Solo se pueden eliminar rendiciones en estado BORRADOR'
      });
      return;
    }

    await pool.query('DELETE FROM rendiciones WHERE id = ?', [id]);

    res.json({ success: true, message: 'Rendición eliminada con éxito' });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};
