import { Request, Response } from 'express';
import { ResultSetHeader, RowDataPacket } from 'mysql2/promise';
import {
  pool,
  mapCategoriaRow,
  mapGastoRow,
  mapRendicionRow,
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

async function comprobanteDuplicado(rut: string, folio: string, excluirId: number) {
  if (!rut || !folio) return false;
  const [rows] = await pool.query<RowDataPacket[]>(
    'SELECT rut_proveedor FROM gastos WHERE id != ? AND UPPER(TRIM(nro_comprobante)) = ?',
    [excluirId, String(folio).trim().toUpperCase()]
  );
  return rows.some(row => normalizeRut(String(row.rut_proveedor)) === normalizeRut(rut));
}

export const getAllGastos = async (req: Request, res: Response): Promise<void> => {
  try {
    const user = req.user;
    const [gastoRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM gastos ORDER BY created_at DESC'
    );
    let gastos = gastoRows.map(mapGastoRow);

    if (user && user.rol === 'TECNICO') {
      const [rendRows] = await pool.query<RowDataPacket[]>(
        'SELECT id, tecnico_rut FROM rendiciones'
      );
      const ownRendicionIds = new Set(
        rendRows
          .filter((r) => normalizeRut(String(r.tecnico_rut)) === normalizeRut(user.rut))
          .map((r) => Number(r.id))
      );
      gastos = gastos.filter((g) => ownRendicionIds.has(g.rendicionId));
    }

    res.json({
      success: true,
      total: gastos.length,
      gastos
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const getGastoById = async (req: Request, res: Response): Promise<void> => {
  try {
    const id = parseInt(req.params.id, 10);
    const [rows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM gastos WHERE id = ? LIMIT 1',
      [id]
    );
    if (rows.length === 0) {
      res.status(404).json({ success: false, error: 'Gasto no encontrado' });
      return;
    }
    res.json({ success: true, gasto: mapGastoRow(rows[0]) });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const getGastosByRendicion = async (req: Request, res: Response): Promise<void> => {
  try {
    const rendicionId = parseInt(req.params.rendicionId, 10);
    const [rows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM gastos WHERE rendicion_id = ? ORDER BY created_at DESC',
      [rendicionId]
    );

    res.json({
      success: true,
      gastos: rows.map(mapGastoRow)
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

    if (idempotencyKey) {
      const [existingRows] = await pool.query<RowDataPacket[]>(
        'SELECT * FROM gastos WHERE idempotency_key = ? LIMIT 1',
        [idempotencyKey]
      );
      if (existingRows.length > 0) {
        res.status(200).json({
          success: true,
          mensaje: 'Gasto ya registrado (idempotente)',
          gasto: mapGastoRow(existingRows[0])
        });
        return;
      }
    }

    if (!categoriaId || !montoClp || !nombreProveedor || !fechaGasto || (!rendicionId && !rendicionIdempotencyKey)) {
      res.status(400).json({
        success: false,
        error: 'rendicionId, categoriaId, montoClp, nombreProveedor y fechaGasto son obligatorios'
      });
      return;
    }

    let rendRows: RowDataPacket[] = [];
    if (rendicionIdempotencyKey) {
      const [byKey] = await pool.query<RowDataPacket[]>(
        'SELECT * FROM rendiciones WHERE idempotency_key = ? LIMIT 1',
        [rendicionIdempotencyKey]
      );
      rendRows = byKey;
    }
    // El ID numérico del teléfono pertenece a Room. Nunca sustituye un UUID ausente en MySQL.
    if (!rendicionIdempotencyKey && rendicionId) {
      const [byId] = await pool.query<RowDataPacket[]>(
        'SELECT * FROM rendiciones WHERE id = ? LIMIT 1',
        [Number(rendicionId)]
      );
      rendRows = byId;
    }

    if (rendRows.length === 0) {
      res.status(404).json({ success: false, error: 'Rendición asociada no encontrada' });
      return;
    }

    const rendicion = mapRendicionRow(rendRows[0]);

    if (rendicion.estado !== 'BORRADOR' && rendicion.estado !== 'OBSERVADA' && !rendicionIdempotencyKey) {
      res.status(400).json({
        success: false,
        error: `No se pueden agregar gastos a una rendición en estado ${rendicion.estado}`
      });
      return;
    }

    if (!origenTeqRuta && await comprobanteDuplicado(rutProveedor, nroComprobante, 0)) {
      res.status(409).json({ success: false, error: 'Ya existe un comprobante con ese proveedor y folio' });
      return;
    }

    const [catRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM categorias_gasto WHERE id = ? LIMIT 1',
      [Number(categoriaId)]
    );
    const categoria = catRows.length > 0 ? mapCategoriaRow(catRows[0]) : null;
    if (!categoria) {
      res.status(400).json({ success: false, error: 'Categoría de gasto no válida' });
      return;
    }
    const resolvedCatId = categoria.id;
    const categoriaNombre = categoria.nombre;

    const numMontoClp = Number(montoClp);
    const numMontoOriginal = Number(montoOriginal) || numMontoClp;
    const numTasa = Number(tasaConversion) || 1.0;
    const { montoNetoClp, montoIvaClp } = calcularDesgloseIva(numMontoClp, Boolean(esFacturaAfecta));
    const now = Date.now();
    const finalKey = idempotencyKey || `gasto-${now}-${Math.floor(Math.random() * 100000)}`;
    const resolvedFolio = nroComprobante ? String(nroComprobante).trim() : `COMP-${now}`;
    const resolvedEstado = estado ? normalizeEstadoGasto(estado) : 'REGISTRADO';
    if (req.user?.rol === 'TECNICO' && resolvedEstado !== 'REGISTRADO') {
      res.status(403).json({ success: false, error: 'La revisión requiere jefatura o finanzas' });
      return;
    }
    const resolvedMoneda = normalizeTipoMoneda(tipoMoneda);
    const resolvedForma = normalizeFormaPago(formaPago);

    const [insertResult] = await pool.query<ResultSetHeader>(
      `INSERT INTO gastos
        (rendicion_id, categoria_id, categoria_nombre, fecha_gasto, rut_proveedor, nombre_proveedor,
         nro_comprobante, monto_clp, tipo_moneda, monto_original, tasa_conversion, forma_pago, estado,
         foto_comprobante_uri, foto_comprobante_url, justificacion_tope, observacion_supervisor,
         origen_teq_ruta, ubicacion_gps, es_factura_afecta, monto_neto_clp, monto_iva_clp,
         idempotency_key, created_at, last_modified)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
      [
        rendicion.id,
        resolvedCatId,
        categoriaNombre,
        fechaGasto,
        rutProveedor || '76.123.456-7',
        String(nombreProveedor).trim(),
        resolvedFolio,
        numMontoClp,
        resolvedMoneda,
        numMontoOriginal,
        numTasa,
        resolvedForma,
        resolvedEstado,
        fotoComprobanteUri || null,
        fotoComprobanteUrl || null,
        justificacionTope || null,
        observacionSupervisor || null,
        origenTeqRuta ? 1 : 0,
        ubicacionGps || null,
        esFacturaAfecta ? 1 : 0,
        montoNetoClp,
        montoIvaClp,
        finalKey,
        now,
        now
      ]
    );

    await pool.query('UPDATE rendiciones SET last_modified = ? WHERE id = ?', [now, rendicion.id]);

    const nuevoGasto: Gasto = {
      id: insertResult.insertId,
      rendicionId: rendicion.id,
      categoriaId: resolvedCatId,
      categoriaNombre,
      fechaGasto,
      rutProveedor: rutProveedor || '76.123.456-7',
      nombreProveedor: String(nombreProveedor).trim(),
      nroComprobante: resolvedFolio,
      montoClp: numMontoClp,
      tipoMoneda: resolvedMoneda,
      montoOriginal: numMontoOriginal,
      tasaConversion: numTasa,
      formaPago: resolvedForma,
      estado: resolvedEstado,
      fotoComprobanteUri,
      fotoComprobanteUrl,
      justificacionTope,
      observacionSupervisor,
      origenTeqRuta: Boolean(origenTeqRuta),
      ubicacionGps,
      esFacturaAfecta: Boolean(esFacturaAfecta),
      montoNetoClp,
      montoIvaClp,
      idempotencyKey: finalKey,
      createdAt: now,
      lastModified: now
    };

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

export const syncGastoOutbox = async (req: Request, res: Response): Promise<void> => {
  try {
    const idempotencyKey = req.body.idempotencyKey || req.header('Idempotency-Key')?.trim();
    if (!idempotencyKey) {
      res.status(400).json({ success: false, error: 'idempotencyKey es obligatorio para sincronización Outbox' });
      return;
    }

    const [existingRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM gastos WHERE idempotency_key = ? LIMIT 1',
      [idempotencyKey]
    );

    if (existingRows.length === 0) {
      await createGasto(req, res);
      return;
    }

    const existing = mapGastoRow(existingRows[0]);
    if (req.body.rendicionIdempotencyKey) {
      const [parents] = await pool.query<RowDataPacket[]>(
        'SELECT id FROM rendiciones WHERE id = ? AND idempotency_key = ?',
        [existing.rendicionId, req.body.rendicionIdempotencyKey]
      );
      if (!parents.length) {
        res.status(409).json({ success: false, error: 'El gasto ya pertenece a otra rendición' });
        return;
      }
    }
    const {
      categoriaId,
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

    if (req.user?.rol === 'TECNICO' && estado !== undefined && normalizeEstadoGasto(estado) !== existing.estado &&
        normalizeEstadoGasto(estado) !== 'REGISTRADO') {
      res.status(403).json({ success: false, error: 'La revisión requiere jefatura o finanzas' });
      return;
    }
    if (!(origenTeqRuta ?? existing.origenTeqRuta) &&
        await comprobanteDuplicado(rutProveedor ?? existing.rutProveedor, nroComprobante ?? existing.nroComprobante, existing.id)) {
      res.status(409).json({ success: false, error: 'Ya existe un comprobante con ese proveedor y folio' });
      return;
    }
    let newCatId = existing.categoriaId;
    let newCatNombre = existing.categoriaNombre;
    if (categoriaId !== undefined) {
      const [catRows] = await pool.query<RowDataPacket[]>(
        'SELECT * FROM categorias_gasto WHERE id = ? LIMIT 1',
        [Number(categoriaId)]
      );
      if (catRows.length > 0) {
        const cat = mapCategoriaRow(catRows[0]);
        newCatId = cat.id;
        newCatNombre = cat.nombre;
      } else {
        res.status(400).json({ success: false, error: 'Categoría de gasto no válida' });
        return;
      }
    }

    const newMontoClp = montoClp !== undefined ? Number(montoClp) : existing.montoClp;
    const newMontoOriginal = montoClp !== undefined
      ? (montoOriginal !== undefined ? Number(montoOriginal) : Number(montoClp))
      : existing.montoOriginal;
    const newEsFactura = esFacturaAfecta !== undefined ? Boolean(esFacturaAfecta) : existing.esFacturaAfecta;
    const { montoNetoClp, montoIvaClp } = calcularDesgloseIva(newMontoClp, newEsFactura);
    const now = Date.now();

    await pool.query(
      `UPDATE gastos
       SET categoria_id = ?, categoria_nombre = ?, fecha_gasto = ?, rut_proveedor = ?, nombre_proveedor = ?,
           nro_comprobante = ?, monto_clp = ?, tipo_moneda = ?, monto_original = ?, tasa_conversion = ?,
           forma_pago = ?, estado = ?, foto_comprobante_uri = ?, foto_comprobante_url = ?,
           justificacion_tope = ?, observacion_supervisor = ?, origen_teq_ruta = ?, ubicacion_gps = ?,
           es_factura_afecta = ?, monto_neto_clp = ?, monto_iva_clp = ?, last_modified = ?
       WHERE id = ?`,
      [
        newCatId,
        newCatNombre,
        fechaGasto !== undefined ? fechaGasto : existing.fechaGasto,
        rutProveedor !== undefined ? rutProveedor : existing.rutProveedor,
        nombreProveedor !== undefined ? nombreProveedor : existing.nombreProveedor,
        nroComprobante !== undefined ? nroComprobante : existing.nroComprobante,
        newMontoClp,
        tipoMoneda !== undefined ? normalizeTipoMoneda(tipoMoneda) : existing.tipoMoneda,
        newMontoOriginal,
        tasaConversion !== undefined ? (Number(tasaConversion) || 1.0) : existing.tasaConversion,
        formaPago !== undefined ? normalizeFormaPago(formaPago) : existing.formaPago,
        estado !== undefined ? normalizeEstadoGasto(estado) : existing.estado,
        fotoComprobanteUri !== undefined ? fotoComprobanteUri : (existing.fotoComprobanteUri || null),
        fotoComprobanteUrl !== undefined ? fotoComprobanteUrl : (existing.fotoComprobanteUrl || null),
        justificacionTope !== undefined ? justificacionTope : (existing.justificacionTope || null),
        observacionSupervisor !== undefined ? observacionSupervisor : (existing.observacionSupervisor || null),
        origenTeqRuta !== undefined ? (origenTeqRuta ? 1 : 0) : (existing.origenTeqRuta ? 1 : 0),
        ubicacionGps !== undefined ? ubicacionGps : (existing.ubicacionGps || null),
        newEsFactura ? 1 : 0,
        montoNetoClp,
        montoIvaClp,
        now,
        existing.id
      ]
    );

    const [updatedRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM gastos WHERE id = ? LIMIT 1',
      [existing.id]
    );

    res.json({
      success: true,
      mensaje: 'Gasto sincronizado (actualizado)',
      gasto: mapGastoRow(updatedRows[0])
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const updateGasto = async (req: Request, res: Response): Promise<void> => {
  try {
    const id = parseInt(req.params.id, 10);
    const [rows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM gastos WHERE id = ? LIMIT 1',
      [id]
    );

    if (rows.length === 0) {
      res.status(404).json({ success: false, error: 'Gasto no encontrado' });
      return;
    }

    const gasto = mapGastoRow(rows[0]);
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

    const candidateRut = rutProveedor !== undefined ? rutProveedor : gasto.rutProveedor;
    const candidateFolio = nroComprobante !== undefined ? nroComprobante : gasto.nroComprobante;
    if (!gasto.origenTeqRuta && await comprobanteDuplicado(candidateRut, candidateFolio, id)) {
      res.status(409).json({ success: false, error: 'Ya existe un comprobante con ese proveedor y folio' });
      return;
    }

    let newCatId = gasto.categoriaId;
    let newCatNombre = gasto.categoriaNombre;
    if (categoriaId !== undefined) {
      const [catRows] = await pool.query<RowDataPacket[]>(
        'SELECT * FROM categorias_gasto WHERE id = ? LIMIT 1',
        [Number(categoriaId)]
      );
      if (catRows.length > 0) {
        const cat = mapCategoriaRow(catRows[0]);
        newCatId = cat.id;
        newCatNombre = cat.nombre;
      } else {
        res.status(400).json({ success: false, error: 'Categoría de gasto no válida' });
        return;
      }
    }

    const newMontoClp = montoClp !== undefined ? Number(montoClp) : gasto.montoClp;
    const newMontoOriginal = montoClp !== undefined
      ? (montoOriginal !== undefined ? Number(montoOriginal) : Number(montoClp))
      : gasto.montoOriginal;
    const newEsFactura = esFacturaAfecta !== undefined ? Boolean(esFacturaAfecta) : gasto.esFacturaAfecta;
    const { montoNetoClp, montoIvaClp } = calcularDesgloseIva(newMontoClp, newEsFactura);
    const now = Date.now();

    await pool.query(
      `UPDATE gastos
       SET categoria_id = ?, categoria_nombre = ?, fecha_gasto = ?, rut_proveedor = ?, nombre_proveedor = ?,
           nro_comprobante = ?, monto_clp = ?, tipo_moneda = ?, monto_original = ?, tasa_conversion = ?,
           forma_pago = ?, foto_comprobante_uri = ?, foto_comprobante_url = ?, justificacion_tope = ?,
           ubicacion_gps = ?, es_factura_afecta = ?, monto_neto_clp = ?, monto_iva_clp = ?, last_modified = ?
       WHERE id = ?`,
      [
        newCatId,
        newCatNombre,
        fechaGasto !== undefined ? fechaGasto : gasto.fechaGasto,
        candidateRut,
        nombreProveedor !== undefined ? nombreProveedor : gasto.nombreProveedor,
        candidateFolio,
        newMontoClp,
        tipoMoneda !== undefined ? normalizeTipoMoneda(tipoMoneda) : gasto.tipoMoneda,
        newMontoOriginal,
        tasaConversion !== undefined ? (Number(tasaConversion) || 1.0) : gasto.tasaConversion,
        formaPago !== undefined ? normalizeFormaPago(formaPago) : gasto.formaPago,
        fotoComprobanteUri !== undefined ? fotoComprobanteUri : (gasto.fotoComprobanteUri || null),
        fotoComprobanteUrl !== undefined ? fotoComprobanteUrl : (gasto.fotoComprobanteUrl || null),
        justificacionTope !== undefined ? justificacionTope : (gasto.justificacionTope || null),
        ubicacionGps !== undefined ? ubicacionGps : (gasto.ubicacionGps || null),
        newEsFactura ? 1 : 0,
        montoNetoClp,
        montoIvaClp,
        now,
        id
      ]
    );

    const [updatedRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM gastos WHERE id = ? LIMIT 1',
      [id]
    );

    res.json({
      success: true,
      gasto: mapGastoRow(updatedRows[0])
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

    const [rows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM gastos WHERE id = ? LIMIT 1',
      [id]
    );
    if (rows.length === 0) {
      res.status(404).json({ success: false, error: 'Gasto no encontrado' });
      return;
    }

    const gasto = mapGastoRow(rows[0]);
    const estadoAnterior = gasto.estado;
    const newObs = observacionSupervisor !== undefined ? observacionSupervisor : (gasto.observacionSupervisor || null);
    const now = Date.now();

    await pool.query(
      'UPDATE gastos SET estado = ?, observacion_supervisor = ?, last_modified = ? WHERE id = ?',
      [upper, newObs, now, id]
    );

    await pool.query(
      `INSERT INTO auditoria (rendicion_id, usuario_nombre, usuario_rut, accion, detalle, fecha_hora, timestamp)
       VALUES (?, ?, ?, ?, ?, ?, ?)`,
      [
        gasto.rendicionId,
        user.nombre,
        user.rut,
        `GASTO_${upper}`,
        `Comprobante ${gasto.nroComprobante} (${gasto.categoriaNombre}) pasó de ${estadoAnterior} a ${upper}${observacionSupervisor ? ` - Obs: ${observacionSupervisor}` : ''}`,
        new Date().toISOString(),
        now
      ]
    );

    const [updatedRows] = await pool.query<RowDataPacket[]>(
      'SELECT * FROM gastos WHERE id = ? LIMIT 1',
      [id]
    );

    res.json({
      success: true,
      gasto: mapGastoRow(updatedRows[0])
    });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const deleteGasto = async (req: Request, res: Response): Promise<void> => {
  try {
    const id = parseInt(req.params.id, 10);
    const [result] = await pool.query<ResultSetHeader>('DELETE FROM gastos WHERE id = ?', [id]);

    if (result.affectedRows === 0) {
      res.status(404).json({ success: false, error: 'Gasto no encontrado' });
      return;
    }

    res.json({ success: true, message: 'Gasto eliminado con éxito' });
  } catch (err: any) {
    res.status(500).json({ success: false, error: err.message });
  }
};

export const deleteGastoByKey = async (req: Request, res: Response): Promise<void> => {
  try {
    const { idempotencyKey } = req.params;
    const [result] = await pool.query<ResultSetHeader>(
      'DELETE FROM gastos WHERE idempotency_key = ?',
      [idempotencyKey]
    );

    res.json({
      success: true,
      deleted: result.affectedRows > 0,
      message: result.affectedRows > 0 ? 'Gasto eliminado por idempotencyKey' : 'Gasto ya no existía (idempotente)'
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
